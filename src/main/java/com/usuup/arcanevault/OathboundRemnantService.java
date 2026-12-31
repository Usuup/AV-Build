package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.ChatFormatting;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BiomeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.usuup.arcanevault.mixin.MobGoalSelectorAccessor;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.timeline.Timelines;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class OathboundRemnantService {
    public static final int BASE_SPAWN_CHANCE_PERCENT = 10;
    public static final int SPAWN_PITY_INCREMENT_PERCENT = 10;
    public static final int MAX_SPAWN_CHANCE_PERCENT = 100;
    public static final long DAMAGED_HEIRLOOM_COOLDOWN_MILLIS = 86_400_000L;
    private static final int NIGHT_START_TICK = 13_000, NIGHT_END_TICK = 23_000;
    private static final int BOSS_PARRY_WINDOW_TICKS = 9;
    static final int BOSS_LUNGE_COOLDOWN_TICKS = 60;
    private static final double MIN_SPAWN_RADIUS = 50.0D, MAX_SPAWN_RADIUS = 50.0D;
    private static final int SPAWN_POSITION_ATTEMPTS = 32;
    private static final double WEAPON_SWITCH_DISTANCE = 7.5D;
    private static final int CROSSBOW_SHOT_INTERVAL_TICKS = 40;
    static final long RETURN_HOME_DELAY_TICKS = 1000L;
    private static final int TERRITORY_RADIUS = 20;
    private static final int TERRITORY_PARTICLE_INTERVAL_TICKS = 10;
    private static final int TERRITORY_PARTICLE_POINTS = 120;
    private static final String REMNANT_TAG = "arcanevault:oathbound_remnant";
    private static final Map<UUID, Long> NEXT_SHOT_TICK = new HashMap<>();
    private static final Map<UUID, BossCombatState> BOSS_COMBAT = new HashMap<>();
    private static final Map<UUID, BossWeaponLoadout> BOSS_WEAPONS = new HashMap<>();
    private static final Map<UUID, Double> BOSS_BASE_SPEED = new HashMap<>();
    private static final Map<UUID, ServerBossEvent> BOSS_BARS = new HashMap<>();

    private OathboundRemnantService() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, buildContext, selection) ->
                registerCommands(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(OathboundRemnantService::tickServer);
                ServerLivingEntityEvents.AFTER_DEATH.register(OathboundRemnantService::onEntityDeath);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof Husk husk && isRemnant(husk) && !blocked && damageTaken > 0.0F) {
                onBossDamaged(husk, husk.level().getGameTime(), source.getEntity() instanceof LivingEntity living ? living : null);
            }
        });
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("summon")
                        .then(Commands.literal("remnant")
                                .executes(context -> summonFromExecutor(context.getSource()))
                                .then(Commands.argument("pos", Vec3Argument.vec3())
                                        .executes(OathboundRemnantService::summonAtCoordinates)))));
    }

    private static int summonFromExecutor(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!(player.level() instanceof ServerLevel level)) return 0;
        return summonAt(source, level, player.position());
    }

    private static int summonAtCoordinates(CommandContext<CommandSourceStack> context) {
        Vec3 position = Vec3Argument.getVec3(context, "pos");
        return summonAt(context.getSource(), context.getSource().getLevel(), position);
    }

    private static int summonAt(CommandSourceStack source, ServerLevel level, Vec3 position) {
        if (level != level.getServer().overworld()) {
            source.sendFailure(Component.literal("The Oathbound Remnant can only be summoned in the Overworld."));
            return 0;
        }
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(level.getServer());
        UUID active = data.getActiveBossUuid();
        if (active != null) {
            Entity existing = level.getEntity(active);
            if (shouldKeepActiveBossLock(existing != null, existing != null && existing.isAlive())) {
                source.sendFailure(Component.literal("The Oathbound Remnant is already registered (it may be in an unloaded chunk)."));
                return 0;
            }
            data.clearActiveBoss(active);
            data.clearBossOrigin();
        }

        BlockPos spawnBlock = BlockPos.containing(position);
        Husk husk = spawnRemnantAt(level, spawnBlock, data);
        if (husk == null) {
            source.sendFailure(Component.literal("Could not summon The Oathbound Remnant at that position."));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("Summoned The Oathbound Remnant at "
                + formatCoordinates(husk.blockPosition()) + "."), true);
        return 1;
    }

    public static boolean isRemnant(Entity entity) {
        if (!(entity instanceof Husk husk) || !(husk.level() instanceof ServerLevel level)) return false;
        UUID activeBoss = OathboundRemnantSavedData.get(level.getServer()).getActiveBossUuid();
        return husk.getUUID().equals(activeBoss);
    }

    public static boolean hasOathstrikeIII(ItemStack stack) {
        return OathstrikeEnchantment.getLevel(stack) >= 3;
    }

    public static boolean hasOathstrikeII(ItemStack stack) {
        return OathstrikeEnchantment.getLevel(stack) >= 2;
    }

    public static long getNextDropAvailableMillis(long nowMillis) {
        return Math.max(0L, nowMillis) + DAMAGED_HEIRLOOM_COOLDOWN_MILLIS;
    }

    public static int getNextSpawnChance(int current, boolean spawned) {
        if (spawned) return BASE_SPAWN_CHANCE_PERCENT;
        return Math.min(MAX_SPAWN_CHANCE_PERCENT,
                Math.max(BASE_SPAWN_CHANCE_PERCENT, current) + SPAWN_PITY_INCREMENT_PERCENT);
    }

    public static boolean isFullMoonDay(long day) {
        return day >= 0L && Math.floorMod(day, 8L) == 0L;
    }

    public static boolean isNightTime(long dayTime) {
        long time = Math.floorMod(dayTime, 24_000L);
        return time >= NIGHT_START_TICK && time <= NIGHT_END_TICK;
    }

    public static boolean isNightSpawnAllowed(long dayTime) {
        return isNightTime(dayTime);
    }

    static boolean isDarkSpawnLocation(int blockLightLevel) {
        return blockLightLevel == 0;
    }

    private static long getOverworldTimeOfDay(ServerLevel level) {
        return level.registryAccess().get(Timelines.OVERWORLD_DAY)
                .map(timeline -> timeline.value().getCurrentTicks(level.clockManager()))
                .orElse(Math.floorMod(level.getGameTime(), 24_000L));
    }

    static void prepareRemnant(Husk husk, ServerLevel level) {
        double vanillaSpeed = husk.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        BOSS_BASE_SPEED.put(husk.getUUID(), vanillaSpeed);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(90.0D);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(getRemnantMovementSpeed(vanillaSpeed));
        husk.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40.0D);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.45D);
        husk.setHealth(90.0F);
        husk.addTag(REMNANT_TAG);
        husk.setCustomName(Component.literal("The Oathbound Remnant"));
        husk.setCustomNameVisible(true);
        husk.setPersistenceRequired();
        husk.setCanPickUpLoot(false);
        husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, true, false, false));
        maintainRemnantGlow(husk);

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        addEnchantment(level, sword, OathstrikeEnchantment.KEY, 2);
        addEnchantment(level, sword, vanillaEnchantment("sharpness"), 2);
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        addEnchantment(level, crossbow, OathvolleyEnchantment.KEY, 1);
        addEnchantment(level, crossbow, vanillaEnchantment("flame"), 1);
        
        addEnchantment(level, crossbow, vanillaEnchantment("quick_charge"), 2);
        BOSS_WEAPONS.put(husk.getUUID(), new BossWeaponLoadout(sword.copy(), crossbow.copy()));
        husk.setItemSlot(EquipmentSlot.MAINHAND, sword);
        husk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
        husk.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        husk.setDropChance(EquipmentSlot.OFFHAND, 0.0F);

        equipArmor(level, husk, EquipmentSlot.HEAD, Items.IRON_HELMET);
        equipArmor(level, husk, EquipmentSlot.CHEST, Items.IRON_CHESTPLATE);
        equipArmor(level, husk, EquipmentSlot.LEGS, Items.IRON_LEGGINGS);
        equipArmor(level, husk, EquipmentSlot.FEET, Items.IRON_BOOTS);
    }

    public static double getRemnantMovementSpeed(double vanillaHuskSpeed) {
        return Math.max(0.0D, vanillaHuskSpeed);
    }

    static boolean isBossParryWindowActive(Husk husk, long now) {
        BossCombatState state = BOSS_COMBAT.get(husk.getUUID());
        return state != null && now >= state.parryWindowStart && now <= state.parryWindowEnd;
    }

    private static void armBossParry(BossCombatState state, long now) {
        state.parryWindowStart = now;
        state.parryWindowEnd = now + BOSS_PARRY_WINDOW_TICKS;
    }

    private static void onBossDamaged(Husk husk, long now, LivingEntity attacker) {
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), ignored -> new BossCombatState());
        if (isValidRemnantTarget(husk, attacker)) {
            state.hurtByTargetUuid = attacker.getUUID();
            state.aggroTargetUuid = attacker.getUUID().toString();
            state.aggro = true;
            state.lostTargetSince = 0L;
            husk.setTarget(attacker);
        }
        armBossParry(state, now);
        state.nextReactiveParryTick = now + 60L;
    }

    private static void initializeBossCombatState(Husk husk, long now) {
        BossCombatState state = new BossCombatState();
        state.nextParryTick = now + 60L;
        state.nextReactiveParryTick = now + 60L;
        state.nextMeleeAttackTick = now + 20L;
        state.nextTalentTick = now + 60L;
        state.nextRangedAttackTick = now + 30L;
        state.nextRoamTick = now + 20L;
        state.lastX = husk.getX(); state.lastY = husk.getY(); state.lastZ = husk.getZ();
        BOSS_COMBAT.put(husk.getUUID(), state);
    }

    private static void tickBossCombatState(Husk husk, long now) {
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), ignored -> new BossCombatState());
        if (now >= state.nextParryTick) {
            state.parryWindowStart = now;
            state.parryWindowEnd = now + OathstrikeService.PARRY_WINDOW_TICKS;
            state.nextParryTick = now + 100L;
        }
    }

    private static void equipArmor(ServerLevel level, Husk husk, EquipmentSlot slot, Item item) {
        ItemStack armor = new ItemStack(item);
        addEnchantment(level, armor, vanillaEnchantment("protection"), 5);
        addEnchantment(level, armor, vanillaEnchantment("unbreaking"), 5);
        husk.setItemSlot(slot, armor);
        husk.setDropChance(slot, 0.0F);
    }

    private static ResourceKey<Enchantment> vanillaEnchantment(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static void addEnchantment(ServerLevel level, ItemStack stack,
                                       ResourceKey<Enchantment> key, int enchantmentLevel) {
        Holder<Enchantment> holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        mutable.set(holder, enchantmentLevel);
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }

    private static Husk spawnRemnantAt(ServerLevel level, BlockPos pos, OathboundRemnantSavedData data) {
        if (!isNightSpawnAllowed(getOverworldTimeOfDay(level))
                || !isDarkSpawnLocation(level.getBrightness(LightLayer.BLOCK, pos))) return null;
        Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.EVENT);
        if (husk == null) return null;
        husk.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        husk.setYRot(level.getRandom().nextFloat() * 360.0F);
        prepareRemnant(husk, level);
        setTerritoryOrigin(husk, pos);
        initializeBossCombatState(husk, level.getGameTime());
        if (!level.addFreshEntity(husk)) {
            BOSS_COMBAT.remove(husk.getUUID());
            BOSS_WEAPONS.remove(husk.getUUID());
            BOSS_BASE_SPEED.remove(husk.getUUID());
            return null;
        }
        data.setActiveBoss(husk.getUUID());
        announceSpawn(level.getServer(), husk);
        return husk;
    }

    private static void announceSpawn(MinecraftServer server, Husk husk) {
        BlockPos pos = husk.blockPosition();
        String coordinates = formatCoordinates(pos);
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("The Oathbound Remnant has fallen to this world at ")
                        .withStyle(ChatFormatting.RED)
                        .append(Component.literal(coordinates).withStyle(ChatFormatting.AQUA, ChatFormatting.BOLD)), false);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.connection.send(new ClientboundSoundPacket(Holder.direct(SoundEvents.WITHER_SPAWN), SoundSource.HOSTILE,
                    player.getX(), player.getY(), player.getZ(), 2.0F, 0.75F, husk.level().getRandom().nextLong()));
        }
    }

    private static String formatCoordinates(BlockPos pos) {
        return "[" + pos.getX() + ", " + pos.getY() + ", " + pos.getZ() + "]";
    }

    private static void tickServer(MinecraftServer server) {
        ServerLevel level = server.overworld();
        tickLiquidWalker(level);
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(server);
        UUID active = data.getActiveBossUuid();

        if (active != null) {
            Entity entity = level.getEntity(active);
            if (entity instanceof Husk husk && husk.isAlive() && isRemnant(husk)) {
                tickRemnant(husk, level);
                persistBossCombatState(husk);
                return;
            }
            data.clearActiveBoss(active);
            data.clearBossOrigin();
            NEXT_SHOT_TICK.remove(active);
            BOSS_COMBAT.remove(active);
            BOSS_WEAPONS.remove(active);
            BOSS_BASE_SPEED.remove(active);
        }

        long day = getOverworldDayCount(level);
        long timeOfDay = getOverworldTimeOfDay(level);
        if (!isNightSpawnAllowed(timeOfDay) || data.getLastNightAttemptDay() == day) return;
        List<ServerPlayer> players = server.getPlayerList().getPlayers().stream()
                .filter(p -> p.isAlive() && p.level() == level).toList();
        if (players.isEmpty()) return;

        ServerPlayer anchor = players.get(level.getRandom().nextInt(players.size()));
        boolean spawned = false;
        if (level.getRandom().nextInt(100) < data.getSpawnChancePercent()) {
            BlockPos pos = findSurfaceLandPosition(level, anchor);
            if (pos != null) spawned = spawnRemnantAt(level, pos, data) != null;
        }
        data.recordNightAttempt(day, spawned);
    }

    private static BlockPos findSurfaceLandPosition(ServerLevel level, ServerPlayer anchor) {
        for (int i = 0; i < SPAWN_POSITION_ATTEMPTS; i++) {
            double angle = level.getRandom().nextDouble() * Math.PI * 2.0D;
            double radius = MIN_SPAWN_RADIUS + level.getRandom().nextDouble() * (MAX_SPAWN_RADIUS - MIN_SPAWN_RADIUS);
            int x = anchor.blockPosition().getX() + (int) Math.round(Math.cos(angle) * radius);
            int z = anchor.blockPosition().getZ() + (int) Math.round(Math.sin(angle) * radius);
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
            BlockPos pos = new BlockPos(x, y, z);
            if (y <= level.getMinY() || y + 2 >= level.getMaxY()) continue;
            if (level.getBiome(pos).is(BiomeTags.IS_OCEAN)) continue;
            if (!level.getFluidState(pos).isEmpty() || !level.getBlockState(pos).isAir()
                    || !level.getBlockState(pos.above()).isAir() || level.getBlockState(pos.below()).isAir()
                    || !level.getFluidState(pos.below()).isEmpty()) continue;
            if (!isDarkSpawnLocation(level.getBrightness(LightLayer.BLOCK, pos))) continue;
            return pos;
        }
        return null;
    }

    private static void tickRemnant(Husk husk, ServerLevel level) {
        long now = level.getGameTime();
        restoreBossCombatState(husk, now);
        tickBossCombatState(husk, now);
        maintainRemnantGlow(husk);
        OathstrikeService.tickWhirlwindAnimations(husk);
        OathstrikeService.tickBossLunge(husk, level, now);
        OathvolleyService.tickBossRapidFire(husk, level, now);
        if (OathstrikeService.hasBossLungeDash(husk)) return;
        updateBossBar(husk);
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), ignored -> new BossCombatState());

        LivingEntity target = husk.getTarget();
        if (!isValidRemnantTarget(husk, target)
                || (target instanceof ServerPlayer player && (!player.isAlive() || player.getAbilities().instabuild || player.isSpectator()))) {
            target = null;
            husk.setTarget(null);
        }
        if (target == null) {
            target = level.getEntitiesOfClass(ServerPlayer.class, husk.getBoundingBox().inflate(34.0D),
                    player -> player.isAlive() && !player.getAbilities().instabuild && !player.isSpectator()
                            && player.distanceToSqr(husk) <= 34.0D * 34.0D)
                    .stream().min(java.util.Comparator.comparingDouble(husk::distanceTo)).orElse(null);
            if (target == null && state.hurtByTargetUuid != null) {
                Entity attacker = level.getEntity(state.hurtByTargetUuid);
                if (attacker instanceof LivingEntity living && isValidRemnantTarget(husk, living)) target = living;
                else state.hurtByTargetUuid = null;
            }
            if (target != null) {
                husk.setTarget(target);
                state.aggro = true;
                state.aggroTargetUuid = target.getUUID().toString();
                state.lostTargetSince = 0L;
            }
        }

        if (target == null) {
            state.aggro = false;
            state.aggroTargetUuid = "";
            husk.getNavigation().stop();
            selectWeaponForDistance(husk, 0.0D, false);
            husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.065D);
            roamAroundHome(husk, level, state, now);
            if (husk.distanceToSqr(getTerritoryOrigin(husk).getX() + 0.5D,
                    getTerritoryOrigin(husk).getY(), getTerritoryOrigin(husk).getZ() + 0.5D) <= 24.0D * 24.0D) {
                emitSpawnPillarRing(husk, level, now);
            }
            return;
        }

        state.aggro = true;
        state.aggroTargetUuid = target.getUUID().toString();
        state.lostTargetSince = 0L;
        husk.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double distance = husk.distanceTo(target);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.065D);

        if (distance <= WEAPON_SWITCH_DISTANCE) {
            selectWeaponForDistance(husk, distance, false);
            if (distance > 1.8D && (now >= state.nextNavigationUpdateTick || husk.getNavigation().isDone())) {
                husk.getNavigation().moveTo(target, 0.065D);
                state.nextNavigationUpdateTick = now + 8L;
            }
            if (distance <= 2.5D && now >= state.nextMeleeAttackTick) {
                husk.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                if (isValidRemnantTarget(husk, target)) husk.doHurtTarget(level, target);
                state.nextMeleeAttackTick = now + 18L + husk.getRandom().nextInt(5);
            }
            if (now >= state.nextTalentTick) {
                BossMeleeTalent talent = chooseBossMeleeTalent(husk.getRandom().nextBoolean(), distance);
                if (talent == BossMeleeTalent.WHIRLWIND) {
                    OathstrikeService.executeBossWhirlwind(husk, level);
                } else if (talent == BossMeleeTalent.LUNGE) {
                    OathstrikeService.executeBossLunge(husk, target, level);
                }
                state.nextTalentTick = now + 60L;
            }
            return;
        }

        selectWeaponForDistance(husk, distance, true);
        if (now >= state.nextNavigationUpdateTick || husk.getNavigation().isDone()) {
            husk.getNavigation().moveTo(target, 0.065D);
            state.nextNavigationUpdateTick = now + 8L;
        }
        if (now >= state.nextRangedAttackTick && husk.hasLineOfSight(target)
                && !OathvolleyService.isBossRapidFireActive(husk)) {
            boolean rapid = husk.getRandom().nextBoolean();
            if (!rapid || !OathvolleyService.startBossLightRapidFire(husk, target, level, husk.getMainHandItem())) {
                OathvolleyService.fireBossSingleShot(husk, target, level, husk.getMainHandItem());
            }
            state.nextRangedAttackTick = now + CROSSBOW_SHOT_INTERVAL_TICKS;
        }
    }

    static void maintainRemnantGlow(Husk husk) {
        husk.setGlowingTag(true);
        if (!husk.hasEffect(MobEffects.GLOWING)) {
            husk.addEffect(new MobEffectInstance(MobEffects.GLOWING, -1, 0, false, false, false));
        }
    }

    private static void roamAroundHome(Husk husk, ServerLevel level, BossCombatState state, long now) {
        if (now < state.nextRoamTick && !husk.getNavigation().isDone()) return;
        BlockPos home = getTerritoryOrigin(husk);
        double angle = husk.getRandom().nextDouble() * Math.PI * 2.0D;
        double radius = getRoamRadius(husk.getRandom().nextDouble());
        int x = home.getX() + (int)Math.round(Math.cos(angle) * radius);
        int z = home.getZ() + (int)Math.round(Math.sin(angle) * radius);
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        husk.getNavigation().moveTo(x + 0.5D, y, z + 0.5D, 0.065D);
        state.nextRoamTick = now + 60L + husk.getRandom().nextInt(41);
    }

    enum BossMeleeTalent { WHIRLWIND, LUNGE, NONE }

    static BossMeleeTalent chooseBossMeleeTalent(boolean whirlwindRoll, double distance) {
        if (whirlwindRoll) return BossMeleeTalent.WHIRLWIND;
        return Double.isFinite(distance) && distance >= 6.0D && distance <= 14.0D
                ? BossMeleeTalent.LUNGE : BossMeleeTalent.NONE;
    }

    static double getRoamRadius(double randomValue) {
        return 8.0D + Math.max(0.0D, Math.min(1.0D, randomValue)) * 4.0D;
    }

    static double getNaturalSpawnRadiusMin() { return MIN_SPAWN_RADIUS; }
    static double getNaturalSpawnRadiusMax() { return MAX_SPAWN_RADIUS; }
    static double getWeaponSwitchDistance() { return WEAPON_SWITCH_DISTANCE; }
    static int getCrossbowShotIntervalTicks() { return CROSSBOW_SHOT_INTERVAL_TICKS; }

    static int getSpawnPillarLayerCount() { return 9; }
    static int getSpawnPillarPointCount() { return 120; }
    static double getSpawnPillarTopY() { return 12.0D; }

    private static void emitSpawnPillarRing(Husk husk, ServerLevel level, long now) {
        if (now % TERRITORY_PARTICLE_INTERVAL_TICKS != 0L) return;
        BlockPos home = getTerritoryOrigin(husk);
        double centerX = home.getX() + 0.5D, centerZ = home.getZ() + 0.5D;
        List<ServerPlayer> viewers = level.getServer().getPlayerList().getPlayers().stream()
                .filter(player -> player.level() == level && player.distanceToSqr(husk) <= 64.0D * 64.0D).toList();
        for (ServerPlayer viewer : viewers) {
            for (int layer = 0; layer < getSpawnPillarLayerCount(); layer++) {
                double y = layer == getSpawnPillarLayerCount() - 1 ? home.getY() + getSpawnPillarTopY() : home.getY() + 0.3D + layer * 1.5D;
                for (int i = 0; i < getSpawnPillarPointCount(); i++) {
                    double angle = Math.PI * 2.0D * i / getSpawnPillarPointCount();
                    double x = centerX + Math.cos(angle) * TERRITORY_RADIUS;
                    double z = centerZ + Math.sin(angle) * TERRITORY_RADIUS;
                    level.sendParticles(viewer, net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                            true, true, x, y, z, 1, 0.0D, 0.06D, 0.0D, 0.0D);
                }
            }
        }
    }

    static ItemStack getInternalBackupWeapon(Husk husk) {
        BossWeaponLoadout loadout = husk == null ? null : BOSS_WEAPONS.get(husk.getUUID());
        return loadout == null ? ItemStack.EMPTY : loadout.crossbow().copy();
    }

    private static void equipSwordForLunge(Husk husk) {
        selectWeaponForDistance(husk, 0.0D, false);
    }

    private static void updateBossBar(Husk husk) {
        ServerBossEvent bar = BOSS_BARS.computeIfAbsent(husk.getUUID(), id -> new ServerBossEvent(husk.getUUID(), Component.literal("The Oathbound Remnant"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS));
        bar.setProgress(Math.max(0.0F, Math.min(1.0F, husk.getHealth() / husk.getMaxHealth())));
        bar.setColor(BossEvent.BossBarColor.RED);
        bar.setName(Component.literal("The Oathbound Remnant"));
        for (ServerPlayer player : husk.level().getServer().getPlayerList().getPlayers()) {
            if (player.level() == husk.level() && player.distanceToSqr(husk) <= 36.0D * 36.0D) { if (!bar.getPlayers().contains(player)) bar.addPlayer(player); }
            else if (bar.getPlayers().contains(player)) bar.removePlayer(player);
        }
    }
    private static void removeBossBar(Husk husk) { ServerBossEvent bar=BOSS_BARS.remove(husk.getUUID()); if(bar!=null)bar.removeAllPlayers(); }
    private static void returnToSpawn(Husk husk, ServerLevel level, long now) {
        BlockPos origin=getTerritoryOrigin(husk); double x=origin.getX()+0.5D,z=origin.getZ()+0.5D;
        double distance=Math.sqrt(husk.distanceToSqr(x,origin.getY(),z)); BossCombatState state=BOSS_COMBAT.computeIfAbsent(husk.getUUID(),id->new BossCombatState());
        double moved=Math.sqrt(husk.distanceToSqr(state.lastX,state.lastY,state.lastZ)); if(moved<0.04D&&distance>2.0D)state.stuckTicks++;else state.stuckTicks=0;
        state.lastX=husk.getX();state.lastY=husk.getY();state.lastZ=husk.getZ();
        if(distance>28.0D||state.stuckTicks>120){husk.getNavigation().stop();husk.setPos(x,origin.getY(),z);husk.setDeltaMovement(Vec3.ZERO);state.stuckTicks=0;}
        else if(distance>1.8D)husk.getNavigation().moveTo(x,origin.getY(),z,1.0D);else husk.getNavigation().stop();
        updateBossBar(husk);
    }

    private static void enforceTerritory(Husk husk, ServerLevel level, long now) {
        emitSpawnPillarRing(husk, level, now);
    }

    public static boolean isWithinTerritoryRadius(double horizontalDistance) {
        return Double.isFinite(horizontalDistance) && horizontalDistance <= TERRITORY_RADIUS;
    }

    static boolean shouldKeepActiveBossLock(boolean entityLoaded, boolean entityAlive) {
        return !entityLoaded || entityAlive;
    }

    private static void setTerritoryOrigin(Husk husk, BlockPos pos) {
        OathboundRemnantSavedData.get(husk.level().getServer()).setBossOrigin(pos);
    }

    private static BlockPos getTerritoryOrigin(Husk husk) {
        return OathboundRemnantSavedData.get(husk.level().getServer()).getBossOrigin();
    }

    static void selectWeaponForDistance(Husk husk, double distance) {
        selectWeaponForDistance(husk, distance, distance > WEAPON_SWITCH_DISTANCE);
    }

    private static void selectWeaponForDistance(Husk husk, double distance, boolean ranged) {
        BossWeaponLoadout loadout = BOSS_WEAPONS.get(husk.getUUID());
        if (loadout == null) return;
        ItemStack selected = ranged ? loadout.crossbow() : loadout.sword();
        if (husk.getMainHandItem().is(selected.getItem())) {
            if (ranged) {
                ItemStack charged = husk.getMainHandItem().copy();
                charged.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStackTemplate(Items.ARROW)));
                husk.setItemSlot(EquipmentSlot.MAINHAND, charged);
            }
            if (!husk.getOffhandItem().isEmpty()) husk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            return;
        }
        ItemStack equipped = selected.copy();
        if (ranged) equipped.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStackTemplate(Items.ARROW)));
        husk.setItemSlot(EquipmentSlot.MAINHAND, equipped);
        husk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    private static void fireCrossbowVolley(Husk husk, LivingEntity target, ServerLevel level) {
        if (target instanceof ServerPlayer player) OathvolleyService.fireBossVolley(husk, player, level, husk.getMainHandItem());
    }

    static boolean hasReturnTimerElapsed(long now, long lostTargetSince) {
        return lostTargetSince > 0L && now - lostTargetSince >= RETURN_HOME_DELAY_TICKS;
    }

    static void awardRemnantVictory(ServerPlayer killer, ServerLevel level, UUID bossId) {
        if (killer == null || level == null || bossId == null
                || !OathboundRemnantSavedData.get(level.getServer()).claimVictoryReward(bossId)) return;
        KarshaSavedData.get(level.getServer()).addBalance(killer.getUUID(), 50L);
        OathboundService.deliverRewardItems(level.getServer(), killer.getUUID(), killer, List.of(
                new ItemStack(Items.DIAMOND, 10),
                new ItemStack(Items.GOLD_BLOCK, 5),
                new ItemStack(Items.TOTEM_OF_UNDYING, 2)
        ));
        killer.sendSystemMessage(Component.literal("The Oathbound Remnant reward: 10 Diamonds, 5 Gold Blocks, 2 Totems, and +50 Karsha.")
                .withStyle(ChatFormatting.GOLD));
    }

    static void awardRemnantVictoryForGameTest(ServerPlayer killer, UUID bossId) {
        if (killer != null) awardRemnantVictory(killer, (ServerLevel) killer.level(), bossId);
    }

    static void awardSinglePhaseDeathReward(ServerPlayer killer, ServerLevel level, Vec3 bossPosition) {
        if (level == null || bossPosition == null) return;
        if (killer != null) killer.giveExperienceLevels(20);
        else net.minecraft.world.entity.ExperienceOrb.award(level, bossPosition, 550);
    }

    static boolean isValidRemnantTarget(Husk husk, LivingEntity target) {
        return husk != null && target != null && target != husk && !target.getUUID().equals(husk.getUUID()) && target.isAlive();
    }


    private static long getNextShotTick(Husk husk) {
        return NEXT_SHOT_TICK.getOrDefault(husk.getUUID(), 0L);
    }

    private static void setNextShotTick(Husk husk, long nextTick) {
        NEXT_SHOT_TICK.put(husk.getUUID(), nextTick);
    }

    private static long getOverworldDayCount(ServerLevel level) {
        return level.registryAccess().get(Timelines.OVERWORLD_DAY)
                .map(timeline -> timeline.value().getPeriodCount(level.clockManager()))
                .orElse((int) (level.getGameTime() / 24_000L));
    }

    static void tickLiquidWalker(ServerLevel level) {
        if (level != level.getServer().overworld()) return;
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(level.getServer());
        Husk boss = null;
        UUID active = data.getActiveBossUuid();
        if (active != null) {
            Entity entity = level.getEntity(active);
            if (entity instanceof Husk husk && husk.isAlive() && isRemnant(husk)) boss = husk;
        }

        Set<BlockPos> footprint = new HashSet<>();
        if (boss != null) {
            BlockPos center = boss.blockPosition();
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    for (int dy = -1; dy <= 0; dy++) {
                        BlockPos pos = center.offset(dx, dy, dz);
                        footprint.add(pos);
                        if (!level.hasChunkAt(pos)) continue;
                        var state = level.getBlockState(pos);
                        if (!state.is(Blocks.WATER) && !state.is(Blocks.LAVA)) continue;
                        boolean lava = state.is(Blocks.LAVA);
                        int fluidLevel = state.getValue(LiquidBlock.LEVEL);
                        data.trackTemporaryFluid(pos, lava, fluidLevel);
                        level.setBlock(pos, Blocks.BASALT.defaultBlockState(), 3);
                    }
                }
            }
        }
        restoreTemporaryBasalt(level, data, footprint, boss == null);
    }

    private static void restoreTemporaryBasalt(ServerLevel level, OathboundRemnantSavedData data,
                                               Set<BlockPos> footprint, boolean restoreAll) {
        for (OathboundRemnantSavedData.TemporaryFluidBlock entry : data.getTemporaryFluidBlocks()) {
            BlockPos pos = entry.pos();
            if (!restoreAll && footprint.contains(pos)) continue;
            if (!level.hasChunkAt(pos)) continue;
            if (level.getBlockState(pos).is(Blocks.BASALT)) {
                var fluid = (entry.lava() ? Blocks.LAVA : Blocks.WATER).defaultBlockState()
                        .setValue(LiquidBlock.LEVEL, entry.fluidLevel());
                level.setBlock(pos, fluid, 3);
            }
            data.removeTemporaryFluid(pos);
        }
    }

    private static void onEntityDeath(Entity entity, DamageSource source) {
        if (!(entity instanceof Husk husk) || !isRemnant(husk)
                || !(husk.level() instanceof ServerLevel level)) return;
        restoreBossCombatState(husk, level.getGameTime());
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(level.getServer());
        restoreTemporaryBasalt(level, data, Set.of(), true);
        ServerPlayer killer = source.getEntity() instanceof ServerPlayer player ? player : null;
        if (killer != null) {
            killer.giveExperienceLevels(20);
            level.playSound(null, killer.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
            awardRemnantVictory(killer, level, husk.getUUID());
        } else {
            net.minecraft.world.entity.ExperienceOrb.award(level, husk.position(), 550);
        }
        data.clearActiveBoss(husk.getUUID());
        data.clearBossOrigin();
        removeBossBar(husk);
        OathvolleyService.clearBoss(husk);
        BOSS_BASE_SPEED.remove(husk.getUUID());
        NEXT_SHOT_TICK.remove(husk.getUUID());
        BOSS_COMBAT.remove(husk.getUUID());
        data.removeBossAiState(husk.getUUID());
        BOSS_WEAPONS.remove(husk.getUUID());
        OathstrikeService.clearBossLungeState(husk);
        if (!data.claimDamagedHeirloomDrop(System.currentTimeMillis())) return;
        ItemEntity drop = new ItemEntity(level, husk.getX(), husk.getY() + 0.25D, husk.getZ(),
                DamagedHeirloomItem.createStack());
        drop.setDefaultPickUpDelay();
        level.addFreshEntity(drop);
    }

    private record BossWeaponLoadout(ItemStack sword, ItemStack crossbow) {}

    private static void restoreBossCombatState(Husk husk, long now) {
        if (BOSS_COMBAT.containsKey(husk.getUUID())) return;
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(husk.level().getServer());
        OathboundRemnantSavedData.BossAiState saved = data.getBossAiState(husk.getUUID());
        BossCombatState state = new BossCombatState();
        if (saved != null && saved.stateData().startsWith("v2,")) {
            String[] v = saved.stateData().split(",", -1);
            try {
                int i = 1;
                int hx = Integer.parseInt(v[i++]), hy = Integer.parseInt(v[i++]), hz = Integer.parseInt(v[i++]);
                state.lostTargetSince = Long.parseLong(v[i++]);
                state.nextParryTick = Long.parseLong(v[i++]);
                state.nextReactiveParryTick = Long.parseLong(v[i++]);
                state.parryWindowStart = Long.parseLong(v[i++]);
                state.parryWindowEnd = Long.parseLong(v[i++]);
                state.nextMeleeAttackTick = Long.parseLong(v[i++]);
                state.nextTalentTick = Long.parseLong(v[i++]);
                state.nextRangedAttackTick = Long.parseLong(v[i++]);
                state.nextRoamTick = Long.parseLong(v[i++]);
                String hurt = v[i++], target = v[i++];
                state.aggro = Boolean.parseBoolean(v[i]);
                if (!hurt.isBlank()) { UUID id = UUID.fromString(hurt); if (!id.equals(husk.getUUID())) state.hurtByTargetUuid = id; }
                state.aggroTargetUuid = target;
                data.setBossOrigin(new BlockPos(hx, hy, hz));
                if (state.aggro && !target.isBlank()) {
                    Entity entity = husk.level().getEntity(UUID.fromString(target));
                    if (entity instanceof LivingEntity living && isValidRemnantTarget(husk, living)) husk.setTarget(living);
                    else { state.aggro = false; state.aggroTargetUuid = ""; }
                }
            } catch (RuntimeException ignored) {
                state.nextParryTick = now + 60L;
                state.nextReactiveParryTick = now + 60L;
                state.nextMeleeAttackTick = now + 20L;
                state.nextTalentTick = now + 60L;
                state.nextRangedAttackTick = now + 30L;
                state.nextRoamTick = now + 20L;
            }
        } else {
            state.nextParryTick = now + 60L;
            state.nextReactiveParryTick = now + 60L;
            state.nextMeleeAttackTick = now + 20L;
            state.nextTalentTick = now + 60L;
            state.nextRangedAttackTick = now + 30L;
            state.nextRoamTick = now + 20L;
        }
        BOSS_COMBAT.put(husk.getUUID(), state);
    }

    private static void persistBossCombatState(Husk husk) {
        BossCombatState state = BOSS_COMBAT.get(husk.getUUID());
        if (state == null) return;
        BlockPos home = getTerritoryOrigin(husk);
        String encoded = String.join(",",
                "v2", Integer.toString(home.getX()), Integer.toString(home.getY()), Integer.toString(home.getZ()),
                Long.toString(state.lostTargetSince), Long.toString(state.nextParryTick),
                Long.toString(state.nextReactiveParryTick), Long.toString(state.parryWindowStart),
                Long.toString(state.parryWindowEnd), Long.toString(state.nextMeleeAttackTick),
                Long.toString(state.nextTalentTick), Long.toString(state.nextRangedAttackTick),
                Long.toString(state.nextRoamTick),
                state.hurtByTargetUuid == null ? "" : state.hurtByTargetUuid.toString(),
                state.aggroTargetUuid == null ? "" : state.aggroTargetUuid,
                Boolean.toString(state.aggro));
        OathboundRemnantSavedData.get(husk.level().getServer()).putBossAiState(
                new OathboundRemnantSavedData.BossAiState(husk.getUUID().toString(), encoded));
    }

    private static final class BossCombatState {
        private UUID hurtByTargetUuid;
        private String aggroTargetUuid = "";
        private boolean aggro;
        private long nextParryTick;
        private long nextReactiveParryTick;
        private long parryWindowStart = Long.MAX_VALUE;
        private long parryWindowEnd = Long.MIN_VALUE;
        private int stuckTicks;
        private long lostTargetSince;
        private long nextMeleeAttackTick;
        private long nextTalentTick;
        private long nextRangedAttackTick;
        private long nextRoamTick;
        private long nextNavigationUpdateTick;
        private double lastX,lastY,lastZ;
    }
}
