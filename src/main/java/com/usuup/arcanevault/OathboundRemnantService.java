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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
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
    public static final long DAMAGED_HEIRLOOM_COOLDOWN_MILLIS = 604_800_000L;
    private static final int FULL_MOON_PERIOD_DAYS = 8;
    private static final int BOSS_PARRY_WINDOW_TICKS = 9;
    private static final double MIN_SPAWN_RADIUS = 12.0D, MAX_SPAWN_RADIUS = 24.0D;
    private static final int SPAWN_POSITION_ATTEMPTS = 32;
    private static final double WEAPON_SWITCH_DISTANCE = 7.5D;
    private static final int CROSSBOW_SHOT_INTERVAL_TICKS = 40;
    static final long RETURN_HOME_DELAY_TICKS = 1000L;
    private static final int TERRITORY_RADIUS = 20;
    private static final int TERRITORY_PARTICLE_INTERVAL_TICKS = 20;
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

    public static long getNextDropAvailableMillis(long nowMillis) {
        return Math.max(0L, nowMillis) + DAMAGED_HEIRLOOM_COOLDOWN_MILLIS;
    }

    public static int getNextSpawnChance(int current, boolean spawned) {
        if (spawned) return BASE_SPAWN_CHANCE_PERCENT;
        return Math.min(MAX_SPAWN_CHANCE_PERCENT,
                Math.max(BASE_SPAWN_CHANCE_PERCENT, current) + SPAWN_PITY_INCREMENT_PERCENT);
    }

    public static boolean isFullMoonDay(long day) {
        return day >= 0L && Math.floorMod(day, FULL_MOON_PERIOD_DAYS) == 0L;
    }

    static void prepareRemnant(Husk husk, ServerLevel level) {
        double vanillaSpeed = husk.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        BOSS_BASE_SPEED.put(husk.getUUID(), vanillaSpeed);
        husk.getAttribute(Attributes.MAX_HEALTH).setBaseValue(150.0D);
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(getRemnantMovementSpeed(vanillaSpeed));
        husk.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(40.0D);
        husk.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.45D);
        husk.setHealth(150.0F);
        husk.addTag(REMNANT_TAG);
        husk.setCustomName(Component.literal("The Oathbound Remnant"));
        husk.setCustomNameVisible(true);
        husk.setPersistenceRequired();
        MobGoalSelectorAccessor goals = (MobGoalSelectorAccessor) husk;
        goals.arcanevault$getGoalSelector().removeAllGoals(goal -> true);
        goals.arcanevault$getTargetSelector().removeAllGoals(goal -> true);
        husk.setCanPickUpLoot(false);
        husk.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, true, false, false));

        ItemStack sword = new ItemStack(Items.IRON_SWORD);
        addEnchantment(level, sword, OathstrikeEnchantment.KEY, 5);
        addEnchantment(level, sword, vanillaEnchantment("sharpness"), 5);
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        addEnchantment(level, crossbow, OathvolleyEnchantment.KEY, 3);
        addEnchantment(level, crossbow, vanillaEnchantment("flame"), 1);
        addEnchantment(level, crossbow, vanillaEnchantment("piercing"), 2);
        addEnchantment(level, crossbow, vanillaEnchantment("quick_charge"), 5);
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
        return 0.065D;
    }

    public static double getBossChaseSpeedModifier() { return 1.20D; }

    public static boolean isBossChaseLungeRange(double distance) {
        return Double.isFinite(distance) && distance >= 8.0D && distance <= 22.0D;
    }

    public static boolean isBossGapCloseRange(double surfaceGap) {
        return Double.isFinite(surfaceGap) && surfaceGap >= 4.5D && surfaceGap <= 14.0D;
    }

    public static boolean shouldBossEvade(boolean lowHealth, boolean recentCloseHits, double surfaceGap) {
        return (lowHealth || recentCloseHits) && Double.isFinite(surfaceGap)
                && surfaceGap > 1.5D && surfaceGap <= 7.5D;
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
        boolean playerIsClose = husk.level().getEntitiesOfClass(ServerPlayer.class, husk.getBoundingBox().inflate(4.5D),
                player -> player.isAlive() && husk.distanceTo(player) <= 4.5D).size() > 0;
        if (playerIsClose) {
            state.recentCloseHits = now - state.lastHitTick <= 40L ? state.recentCloseHits + 1 : 1;
            state.lastHitTick = now;
        } else {
            state.recentCloseHits = 0;
            state.lastHitTick = Long.MIN_VALUE;
        }
        if (attacker instanceof net.minecraft.world.entity.Mob mob && isValidRemnantTarget(husk, mob)) {
            state.hurtByTargetUuid = mob.getUUID(); state.aggroTargetUuid = mob.getUUID().toString();
            state.aggro = true; state.lostTargetSince = 0L; husk.setTarget(mob);
        }
        armBossParry(state, now);
        state.nextReactiveParryTick = now + 35L;
        if (!state.phaseTwo && husk.getHealth() < husk.getMaxHealth() * 0.35F) {
            state.phaseTwo = true;
            husk.setHealth(Math.min(husk.getMaxHealth(), husk.getHealth() + 65.0F));
            updateBossBar(husk);
        }
    }

    private static void initializeBossCombatState(Husk husk, long now) {
        BossCombatState state = new BossCombatState();
        state.nextParryTick = now + 50L + husk.getRandom().nextInt(41);
        state.nextReactiveParryTick = now + 25L + husk.getRandom().nextInt(26);
        state.nextLungeDecisionTick = now + 20L + husk.getRandom().nextInt(41);
        state.lastX = husk.getX(); state.lastY = husk.getY(); state.lastZ = husk.getZ();
        BOSS_COMBAT.put(husk.getUUID(), state);
    }

    private static void tickBossCombatState(Husk husk, long now) {
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), ignored -> {
            BossCombatState created = new BossCombatState();
            created.nextParryTick = now + 50L + husk.getRandom().nextInt(41);
            created.nextReactiveParryTick = now + 25L + husk.getRandom().nextInt(26);
            created.nextLungeDecisionTick = now + 20L + husk.getRandom().nextInt(41);
            return created;
        });
        if (now >= state.nextParryTick) {
            state.parryWindowStart = now;
            state.parryWindowEnd = now + OathstrikeService.PARRY_WINDOW_TICKS;
            state.nextParryTick = now + 60L + husk.getRandom().nextInt(41);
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
            if (entity == null) {
                long activeDay = getOverworldDayCount(level);
                if (isFullMoonDay(activeDay)) data.markFullMoonProcessedWithoutPity(activeDay);
                return;
            }
            if (entity instanceof Husk husk && husk.isAlive() && isRemnant(husk)) {
                tickRemnant(husk, level);
                persistBossCombatState(husk);
                long activeDay = getOverworldDayCount(level);
                if (isFullMoonDay(activeDay)) data.markFullMoonProcessedWithoutPity(activeDay);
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
        if (!isFullMoonDay(day) || data.getLastFullMoonDay() == day) return;
        List<ServerPlayer> players = server.getPlayerList().getPlayers().stream()
                .filter(p -> p.isAlive() && p.level() == level).toList();
        if (players.isEmpty()) return;

        ServerPlayer anchor = players.get(level.getRandom().nextInt(players.size()));
        boolean spawned = false;
        if (level.getRandom().nextInt(100) < data.getSpawnChancePercent()) {
            BlockPos pos = findSurfaceLandPosition(level, anchor);
            if (pos != null) spawned = spawnRemnantAt(level, pos, data) != null;
        }
        data.recordFullMoonAttempt(day, spawned);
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
            return pos;
        }
        return null;
    }

    private static void tickRemnant(Husk husk, ServerLevel level) {
        long now = level.getGameTime();
        restoreBossCombatState(husk, now);
        tickBossCombatState(husk, now);
        OathstrikeService.tickWhirlwindAnimations(husk);
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), ignored -> new BossCombatState());
        if (state.staggerUntilTick > 0L && now >= state.staggerUntilTick) {
            state.staggerUntilTick = 0L;
            double baseSpeed = BOSS_BASE_SPEED.getOrDefault(husk.getUUID(), 0.23D);
            husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(getRemnantMovementSpeed(baseSpeed));
        }
        if (isBossStaggered(husk, now)) {
            husk.getNavigation().stop();
            husk.setTarget(null);
            husk.setDeltaMovement(Vec3.ZERO);
            husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.0D);
            updateBossBar(husk);
            return;
        }
        updateBossBar(husk);
        OathstrikeService.tickLungeFallTracking(husk, now);
        OathstrikeService.tickBossLunge(husk, level, now);
        OathvolleyService.tickBossRapidFire(husk, level, now);
        if (OathstrikeService.hasBossLungeDash(husk)) return;
        LivingEntity target = husk.getTarget() instanceof LivingEntity current && isValidRemnantTarget(husk, current)
                && ((current instanceof ServerPlayer player && !player.getAbilities().instabuild && !player.isSpectator()) || isHurtByTarget(husk, current)) ? current : null;
        if (target == null) {
            if (husk.getTarget() != null) husk.setTarget(null);
            state.aggro = false; state.aggroTargetUuid = "";
            if (state.hurtByTargetUuid != null) {
                Entity attacker = level.getEntity(state.hurtByTargetUuid);
                if (!(attacker instanceof LivingEntity living) || !living.isAlive()) state.hurtByTargetUuid = null;
            }
            target = level.getEntitiesOfClass(ServerPlayer.class, husk.getBoundingBox().inflate(34.0D),
                    player -> player.isAlive() && !player.getAbilities().instabuild && !player.isSpectator()
                            && player.distanceToSqr(husk) <= 34.0D * 34.0D)
                    .stream().min(java.util.Comparator.comparingDouble(husk::distanceTo)).orElse(null);
            if (target == null && state.hurtByTargetUuid != null) {
                Entity attacker = level.getEntity(state.hurtByTargetUuid);
                if (attacker instanceof LivingEntity living && isValidRemnantTarget(husk, living)) target = living;
            }
            if (target != null) {
                husk.setTarget(target); state.aggro = true; state.aggroTargetUuid = target.getUUID().toString(); state.lostTargetSince = 0L;
            } else {
                BossCombatState idle = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), id -> new BossCombatState());
                if (idle.lostTargetSince == 0L) idle.lostTargetSince = now;
                if (hasReturnTimerElapsed(now, idle.lostTargetSince)) { idle.aggro = false; idle.aggroTargetUuid = ""; returnToSpawn(husk, level, now); }
                else husk.getNavigation().stop();
                return;
            }
        }

        double distance = Math.sqrt(husk.distanceToSqr(target));
        husk.getLookControl().setLookAt(target, 30.0F, 30.0F);
        double baseSpeed = BOSS_BASE_SPEED.getOrDefault(husk.getUUID(), 0.23D);
        double surfaceGap = target.distanceTo(husk) - (target.getBbWidth() + husk.getBbWidth()) * 0.5D;
        if (surfaceGap <= 4.5D && now >= state.nextReactiveParryTick) {
            armBossParry(state, now);
            state.nextReactiveParryTick = now + 60L;
        }

        boolean retaliating = isHurtByTarget(husk, target);
        boolean rangedMode = distance > WEAPON_SWITCH_DISTANCE && !retaliating;
        if (retaliating) equipSwordForLunge(husk);
        boolean aggressiveChase = distance > 3.8D;
        husk.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(getRemnantMovementSpeed(baseSpeed)
                * (aggressiveChase ? getBossChaseSpeedModifier() : 1.0D));
        if (rangedMode) {
            // Keep the Crossbow equipped while relentlessly closing the gap.
            if (now >= state.nextNavigationUpdateTick || husk.getNavigation().isDone()) {
                husk.getNavigation().moveTo(target, getBossChaseSpeedModifier());
                state.nextNavigationUpdateTick = now + 10L;
            }
        } else {
            Vec3 toward = new Vec3(target.getX() - husk.getX(), 0.0D, target.getZ() - husk.getZ());
            if (toward.lengthSqr() < 1.0E-6D) toward = new Vec3(1.0D, 0.0D, 0.0D);
            toward = toward.normalize();
            double strafeSign = (now / 30L % 2L == 0L) ? 1.0D : -1.0D;
            Vec3 strafe = new Vec3(-toward.z, 0.0D, toward.x).scale(strafeSign * 1.8D);
            if (now >= state.nextNavigationUpdateTick || husk.getNavigation().isDone()) {
                husk.getNavigation().moveTo(target.getX() + strafe.x, target.getY(), target.getZ() + strafe.z, getBossChaseSpeedModifier());
                state.nextNavigationUpdateTick = now + 10L;
            }
        }
        boolean lowHealth = husk.getHealth() <= husk.getMaxHealth() * 0.40F;
        boolean pressured = state.recentCloseHits >= 2 && now - state.lastHitTick <= 40L;
        if (now >= state.nextLungeDecisionTick && husk.hasLineOfSight(target)) {
            state.nextLungeDecisionTick = now + 40L;
            if (isBossChaseLungeRange(distance)) {
                equipSwordForLunge(husk);
                Vec3 chaseDirection = new Vec3(target.getX() - husk.getX(), 0.0D, target.getZ() - husk.getZ());
                if (OathstrikeService.executeBossLunge(husk, target, level, chaseDirection, false)) return;
            }
            if (OathboundRemnantService.shouldBossEvade(lowHealth, pressured, surfaceGap)
                    && husk.getRandom().nextFloat() < 0.70F) {
                equipSwordForLunge(husk);
                husk.getNavigation().stop();
                Vec3 away = new Vec3(husk.getX() - target.getX(), 0.0D, husk.getZ() - target.getZ());
                if (away.lengthSqr() < 1.0E-6D) away = new Vec3(1.0D, 0.0D, 0.0D);
                away = away.normalize();
                double side = husk.getRandom().nextBoolean() ? 0.35D : -0.35D;
                Vec3 evasive = away.add(-away.z * side, 0.0D, away.x * side).normalize();
                if (OathstrikeService.executeBossLunge(husk, target, level, evasive, true)) {
                    state.preferCrossbowUntilTick = now + 60L;
                    state.recentCloseHits = 0;
                    return;
                }
            }
            boolean lowHealthPlayerLunge = target instanceof ServerPlayer player
                    && shouldBossAggressiveLunge(player.getHealth(), player.getMaxHealth(), distance, husk.getRandom().nextFloat());
            boolean ordinaryGapLunge = !(target instanceof ServerPlayer)
                    && isBossGapCloseRange(surfaceGap) && husk.getRandom().nextFloat() < 0.55F;
            if (lowHealthPlayerLunge || ordinaryGapLunge) {
                equipSwordForLunge(husk);
                Vec3 toward = new Vec3(target.getX() - husk.getX(), 0.0D, target.getZ() - husk.getZ());
                if (OathstrikeService.executeBossLunge(husk, target, level, toward, false)) return;
            }
        }

        boolean preferRanged = distance > WEAPON_SWITCH_DISTANCE || now < state.preferCrossbowUntilTick;
        selectWeaponForDistance(husk, distance, preferRanged);
        if (distance <= WEAPON_SWITCH_DISTANCE) {
            if (distance <= 3.8D && now >= state.nextMeleeAttackTick) {
                husk.swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT);
                husk.doHurtTarget(level, target);
                state.nextMeleeAttackTick = now + 10L + husk.getRandom().nextInt(3);
            }
            if (distance <= 4.2D && now >= state.nextWhirlwindTick) {
                OathstrikeService.executeBossWhirlwind(husk, level);
                state.nextWhirlwindTick = now + 100L;
            }
            return;
        }
        if (!husk.hasLineOfSight(target) || now < getNextShotTick(husk)) return;
        fireCrossbowVolley(husk, target, level);
        setNextShotTick(husk, now + CROSSBOW_SHOT_INTERVAL_TICKS);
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
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), id -> new BossCombatState());
        bar.setProgress(Math.max(0.0F, Math.min(1.0F, husk.getHealth() / husk.getMaxHealth())));
        boolean exposed = isWeakPointActive(husk, husk.level().getGameTime());
        bar.setColor(exposed ? BossEvent.BossBarColor.YELLOW : (state.phaseTwo ? BossEvent.BossBarColor.PURPLE : BossEvent.BossBarColor.RED));
        bar.setName(Component.literal(exposed ? "The Oathbound Remnant — WEAK POINT" : "The Oathbound Remnant"));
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
        BlockPos origin = getTerritoryOrigin(husk);
        double centerX = origin.getX() + 0.5D;
        double centerZ = origin.getZ() + 0.5D;
        double dx = husk.getX() - centerX;
        double dz = husk.getZ() - centerZ;
        double distance = Math.sqrt(dx * dx + dz * dz);

        if (distance > 17.5D) {
            husk.getNavigation().moveTo(centerX, origin.getY(), centerZ, 1.0D);
        }
        if (!isWithinTerritoryRadius(distance)) {
            double scale = (TERRITORY_RADIUS - 0.25D) / distance;
            husk.setPos(centerX + dx * scale, husk.getY(), centerZ + dz * scale);
            Vec3 motion = husk.getDeltaMovement();
            husk.setDeltaMovement(0.0D, motion.y, 0.0D);
        }

        if (now % TERRITORY_PARTICLE_INTERVAL_TICKS == 0L) {
            double y = origin.getY() + 0.08D;
            for (int i = 0; i < TERRITORY_PARTICLE_POINTS; i++) {
                double angle = Math.PI * 2.0D * i / TERRITORY_PARTICLE_POINTS;
                double x = centerX + Math.cos(angle) * TERRITORY_RADIUS;
                double z = centerZ + Math.sin(angle) * TERRITORY_RADIUS;
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                        x, y, z, 1, 0.0D, 0.015D, 0.0D, 0.0D);
            }
        }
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
            if (!husk.getOffhandItem().isEmpty()) husk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
            return;
        }
        husk.setItemSlot(EquipmentSlot.MAINHAND, selected.copy());
        husk.setItemSlot(EquipmentSlot.OFFHAND, ItemStack.EMPTY);
    }

    private static void fireCrossbowVolley(Husk husk, LivingEntity target, ServerLevel level) {
        if (target instanceof ServerPlayer player) OathvolleyService.fireBossVolley(husk, player, level, husk.getMainHandItem());
    }

    static boolean hasReturnTimerElapsed(long now, long lostTargetSince) {
        return lostTargetSince > 0L && now - lostTargetSince >= RETURN_HOME_DELAY_TICKS;
    }

    static void awardPhaseTwoDeathReward(ServerPlayer killer, ServerLevel level, Vec3 bossPosition, boolean phaseTwo) {
        if (!phaseTwo || level == null || bossPosition == null) return;
        if (killer != null) {
            killer.giveExperienceLevels(20);
            level.playSound(null, killer.blockPosition(), SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1.0F, 1.0F);
        } else {
            net.minecraft.world.entity.ExperienceOrb.award(level, bossPosition, 550);
        }
    }

    static boolean shouldBossAggressiveLunge(float health, float maxHealth, double distance, float roll) {
        return maxHealth > 0.0F && health > 0.0F && health <= maxHealth * 0.40F
                && Double.isFinite(distance) && distance >= 7.0D && distance <= 20.0D
                && Float.isFinite(roll) && roll >= 0.0F && roll < 0.85F;
    }

    static void rememberHurtByTarget(Husk husk, LivingEntity attacker) {
        if (husk == null || !(attacker instanceof net.minecraft.world.entity.Mob mob) || !isValidRemnantTarget(husk, mob)) return;
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), ignored -> new BossCombatState());
        state.hurtByTargetUuid = mob.getUUID(); state.aggroTargetUuid = mob.getUUID().toString();
        state.aggro = true; state.lostTargetSince = 0L; husk.setTarget(mob);
    }

    static void openWeakPoint(Husk husk, long now) {
        if (husk == null || !isRemnant(husk)) return;
        BossCombatState state = BOSS_COMBAT.computeIfAbsent(husk.getUUID(), ignored -> new BossCombatState());
        state.weakPointUntilTick = now + getWeakPointDurationTicks();
        state.staggerUntilTick = now + getBossStaggerTicks();
        husk.getNavigation().stop();
        husk.setTarget(null);
        husk.setDeltaMovement(Vec3.ZERO);
    }

    static float applyWeakPointDamage(Husk husk, DamageSource source, float damage) {
        boolean playerDamage = source != null && source.getEntity() instanceof ServerPlayer;
        return applyWeakPointDamageMultiplier(isWeakPointActive(husk, husk == null ? 0L : husk.level().getGameTime()), playerDamage, damage);
    }

    static boolean isWeakPointActive(Husk husk, long now) {
        BossCombatState state = husk == null ? null : BOSS_COMBAT.get(husk.getUUID());
        return state != null && now < state.weakPointUntilTick;
    }

    static boolean isBossStaggered(Husk husk, long now) {
        BossCombatState state = husk == null ? null : BOSS_COMBAT.get(husk.getUUID());
        return state != null && now < state.staggerUntilTick;
    }

    static int getWeakPointDurationTicks() { return 70; }
    static int getBossStaggerTicks() { return 40; }
    static float getWeakPointDamageMultiplier() { return 1.5F; }
    static float applyWeakPointDamageMultiplier(boolean exposed, boolean playerDamage, float damage) {
        return exposed && playerDamage && damage > 0.0F ? damage * getWeakPointDamageMultiplier() : damage;
    }

    static boolean isValidRemnantTarget(Husk husk, LivingEntity target) {
        return husk != null && target != null && target != husk && !target.getUUID().equals(husk.getUUID()) && target.isAlive();
    }

    static boolean isHurtByTarget(Husk husk, LivingEntity target) {
        if (!isValidRemnantTarget(husk, target)) return false;
        BossCombatState state = BOSS_COMBAT.get(husk.getUUID());
        return state != null && target.getUUID().equals(state.hurtByTargetUuid);
    }

    static float getHurtByDamageMultiplier(Husk husk, LivingEntity target) {
        return isHurtByTarget(husk, target) ? 2.0F : 1.0F;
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
        BossCombatState finalState = BOSS_COMBAT.get(husk.getUUID());
        awardPhaseTwoDeathReward(source.getEntity() instanceof ServerPlayer killer ? killer : null,
                level, husk.position(), finalState != null && finalState.phaseTwo);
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
        if (saved != null) {
            String[] v = saved.stateData().split(",", -1);
            try {
                int i=0; int hx=Integer.parseInt(v[i++]), hy=Integer.parseInt(v[i++]), hz=Integer.parseInt(v[i++]);
                state.lostTargetSince=Long.parseLong(v[i++]); state.nextParryTick=Long.parseLong(v[i++]);
                state.nextReactiveParryTick=Long.parseLong(v[i++]); state.parryWindowStart=Long.parseLong(v[i++]);
                state.parryWindowEnd=Long.parseLong(v[i++]); state.nextLungeDecisionTick=Long.parseLong(v[i++]);
                state.lastHitTick=Long.parseLong(v[i++]); state.preferCrossbowUntilTick=Long.parseLong(v[i++]);
                state.recentCloseHits=Integer.parseInt(v[i++]); state.phaseTwo=Boolean.parseBoolean(v[i++]);
                state.nextWhirlwindTick=Long.parseLong(v[i++]); state.stuckTicks=Integer.parseInt(v[i++]);
                String hurt=v[i++], aggroTarget=v[i++]; state.aggro=Boolean.parseBoolean(v[i++]);
                NEXT_SHOT_TICK.put(husk.getUUID(),Long.parseLong(v[i++]));
                int savedCharges = v.length > i ? Integer.parseInt(v[i++]) : 3;
                long savedLastLungeUse = v.length > i ? Long.parseLong(v[i++]) : Long.MIN_VALUE;
                long savedNextLungeRecharge = v.length > i ? Long.parseLong(v[i++]) : 0L;
                state.nextMeleeAttackTick = v.length > i ? Long.parseLong(v[i++]) : now;
                state.weakPointUntilTick = v.length > i ? Long.parseLong(v[i++]) : 0L;
                state.staggerUntilTick = v.length > i ? Long.parseLong(v[i]) : 0L;
                OathstrikeService.restoreBossLungeCharges(husk, new OathstrikeService.BossLungeChargeSnapshot(savedCharges, savedLastLungeUse, savedNextLungeRecharge));
                if (!hurt.isBlank()) { UUID restoredHurt=UUID.fromString(hurt); state.hurtByTargetUuid=restoredHurt.equals(husk.getUUID())?null:restoredHurt; }
                state.aggroTargetUuid=aggroTarget; data.setBossOrigin(new BlockPos(hx,hy,hz));
                if (state.aggro && !aggroTarget.isBlank()) {
                    Entity target=husk.level().getEntity(UUID.fromString(aggroTarget));
                    if (target instanceof LivingEntity living && isValidRemnantTarget(husk, living)) husk.setTarget(living);else { state.aggro=false;state.aggroTargetUuid=""; }
                }
            } catch (RuntimeException ignored) { state.lostTargetSince=now; state.nextParryTick=now+50L; state.nextReactiveParryTick=now+35L; state.nextLungeDecisionTick=now+20L; }
        } else { state.nextParryTick=now+50L; state.nextReactiveParryTick=now+35L; state.nextLungeDecisionTick=now+20L; }
        BOSS_COMBAT.put(husk.getUUID(),state);
    }

    private static void persistBossCombatState(Husk husk) {
        BossCombatState state=BOSS_COMBAT.get(husk.getUUID()); if(state==null)return;
        BlockPos home=getTerritoryOrigin(husk);
        String encoded=String.join(",",Integer.toString(home.getX()),Integer.toString(home.getY()),Integer.toString(home.getZ()),
                Long.toString(state.lostTargetSince),Long.toString(state.nextParryTick),Long.toString(state.nextReactiveParryTick),
                Long.toString(state.parryWindowStart),Long.toString(state.parryWindowEnd),Long.toString(state.nextLungeDecisionTick),
                Long.toString(state.lastHitTick),Long.toString(state.preferCrossbowUntilTick),Integer.toString(state.recentCloseHits),
                Boolean.toString(state.phaseTwo),Long.toString(state.nextWhirlwindTick),Integer.toString(state.stuckTicks),
                state.hurtByTargetUuid==null?"":state.hurtByTargetUuid.toString(),state.aggroTargetUuid==null?"":state.aggroTargetUuid,
                Boolean.toString(state.aggro),Long.toString(getNextShotTick(husk)));
        OathstrikeService.BossLungeChargeSnapshot lunge = OathstrikeService.snapshotBossLungeCharges(husk, husk.level().getGameTime());
        encoded += "," + lunge.charges() + "," + lunge.lastUseTick() + "," + lunge.nextRechargeTick() + "," + state.nextMeleeAttackTick + "," + state.weakPointUntilTick + "," + state.staggerUntilTick;
        OathboundRemnantSavedData.get(husk.level().getServer()).putBossAiState(new OathboundRemnantSavedData.BossAiState(husk.getUUID().toString(),encoded));
    }

    private static final class BossCombatState {
        private UUID hurtByTargetUuid;
        private String aggroTargetUuid = "";
        private boolean aggro;
        private long nextParryTick;
        private long nextReactiveParryTick;
        private long parryWindowStart = Long.MAX_VALUE;
        private long parryWindowEnd = Long.MIN_VALUE;
        private long nextLungeDecisionTick;
        private long lastHitTick = Long.MIN_VALUE;
        private long preferCrossbowUntilTick;
        private int recentCloseHits;
        private boolean phaseTwo;
        private long nextWhirlwindTick;
        private int stuckTicks;
        private long lostTargetSince;
        private long nextMeleeAttackTick;
        private long weakPointUntilTick;
        private long staggerUntilTick;
        private long nextNavigationUpdateTick;
        private double lastX,lastY,lastZ;
    }
}
