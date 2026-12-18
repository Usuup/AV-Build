package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.InteractionResult;

import java.util.*;

/**
 * Server-authoritative Stage 3 encounter controller. The boss uses a vanilla
 * Skeleton host with a fully custom tick-driven combat state so no client entity
 * registration or Stage 2 combat modifications are required.
 */
public final class OathkeeperStage3Service {
    private static final String TRIAL_FLAG = "TrialOathstrike";
    private static final String TRIAL_WEAPON = "TrialOathstrikeWeapon";
    private static final String TRIAL_ORIGINAL = "TrialOathstrikeOriginal";
    private static final String BOSS_TAG = "arcanevault:fallen_oathkeeper";
    private static final String SIGIL_MARKER = "arcanevault:oathkeeper_sigil";
    private static final int MAX_HEALTH = 300;
    private static final double AGGRO_RANGE = 32.0D;
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Set<UUID> BOSS_IDS = new HashSet<>();
    private static final Map<UUID, CombatState> STATES = new HashMap<>();
    private static final Map<UUID, Long> LAST_DIMENSION_TICK = new HashMap<>();

    private enum Weapon { SWORD, AXE, CROSSBOW, SHIELD, HOE }
    private enum Skill {
        OATHBOUND_DASH, TWIN_OATH, FALLEN_RETINUE,
        SHATTER_GUARD, IRON_CLEAVE, EARTH_SLAM,
        PIERCING_VOLLEY, SUPPRESSING_SHOT, SCATTER_BOLT,
        AEGIS_BASH, OATH_WALL, DEFLECT_STANCE,
        REAPERS_PULL, ROOT_SNARE, HARVEST_STRIKE
    }
    private static final class CombatState {
        Weapon weapon = Weapon.SWORD;
        long nextSwitch, nextSkill, phaseSince, heavyTelegraphUntil, lastTargetAttack, pendingSkillAt, rangedSince;
        Skill pendingSkill;
        long lastMovementSample;
        double sampleX, sampleZ;
        int attacksInWindow, shieldBlocks;
        long attackWindowStart, blockWindowStart;
        boolean phaseTwo;
        boolean guarding;
        long guardUntil;
        Skill lastSkill = Skill.OATHBOUND_DASH;
    }

    private OathkeeperStage3Service() {}

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                    || !AlveusRepairService.isAnvilState(world.getBlockState(hit.getBlockPos()))
                    || !OathboundService.isOathbound(player.getMainHandItem())) {
                return InteractionResult.PASS;
            }
            if (world.isClientSide()) return InteractionResult.SUCCESS;
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
            if (!OathboundQuestService.canUnlockStage3(serverPlayer, serverPlayer.getMainHandItem())) {
                serverPlayer.sendSystemMessage(Component.literal(
                        "The anvil recognizes your Oathbound blade, but all five Stage 2 oaths must be complete first."));
                return InteractionResult.SUCCESS;
            }
            serverPlayer.sendSystemMessage(Component.literal(
                    "The anvil recognizes your Oathbound blade. Use /arcanevault arena confirm to accept the Knight's Trial."));
            return InteractionResult.SUCCESS;
        });
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> registerCommands(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(OathkeeperStage3Service::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> onDeath(entity));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(OathkeeperStage3Service::allowBossDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof ServerPlayer player && source.getEntity() instanceof Skeleton boss
                    && isBoss(boss)) {
                CombatState state = STATES.get(boss.getUUID());
                if (state != null && blocked) state.shieldBlocks++;
            }
            if (entity instanceof Skeleton boss && isBoss(boss)
                    && source.getEntity() instanceof ServerPlayer) {
                CombatState state = STATES.get(boss.getUUID());
                if (state != null) state.attacksInWindow++;
            }
        });
    }

    private static boolean allowBossDamage(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source, float amount) {
        if (victim instanceof ServerPlayer player && source.getEntity() instanceof Skeleton boss && isBoss(boss)) {
            CombatState state = STATES.get(boss.getUUID());
            long now = player.level().getGameTime();
            if (state != null && state.pendingSkill != null && now < state.pendingSkillAt
                    && OathstrikeEnchantment.getLevel(player.getMainHandItem()) >= OathstrikeEnchantment.MAX_LEVEL
                    && OathstrikeService.isParryWindowActive(player)) {
                OathstrikeService.releaseParry(player);
                state.pendingSkill = null;
                state.guarding = false;
                state.nextSkill = now + 40L;
                boss.hurt(player.level().damageSources().playerAttack(player), 24.0F);
                player.level().playSound(null, boss.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.PLAYERS, 1.2F, 1.2F);
                ((ServerLevel) player.level()).sendParticles(ParticleTypes.CRIT, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 28, 0.8D, 0.8D, 0.8D, 0.12D);
                player.sendSystemMessage(Component.literal("Perfect parry! The Fallen Oathkeeper is staggered.").withStyle(ChatFormatting.GOLD));
                return false;
            }
        }
        if (victim instanceof Skeleton boss && isBoss(boss) && source.getEntity() instanceof ServerPlayer) {
            CombatState state = STATES.get(boss.getUUID());
            if (state != null && state.guarding && boss.level().getGameTime() <= state.guardUntil) return false;
        }
        return true;
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("arena")
                        .then(Commands.literal("confirm").executes(c -> confirm(c.getSource())))
                        .then(Commands.literal("surrender").executes(c -> surrender(c.getSource())))));
    }

    private static int confirm(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        ItemStack sword = player.getMainHandItem();
        if (!OathboundQuestService.canUnlockStage3(player, sword)) {
            source.sendFailure(Component.literal("This Oathbound Sword has not completed all five Stage 2 quests, or is not registered to you."));
            return 0;
        }
        if (player.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)) {
            source.sendFailure(Component.literal("You are already inside the Void Arena."));
            return 0;
        }
        if (!hasNearbyAnvil(player)) {
            source.sendFailure(Component.literal("Stand within 5 blocks of an Anvil to confirm the Knight's Trial."));
            return 0;
        }
        MinecraftServer server = source.getServer();
        ServerLevel arena = server.getLevel(VoidArenaDimensions.VOID_ARENA);
        if (arena == null) {
            source.sendFailure(Component.literal("Void Arena is unavailable. Ensure the ArcaneVault dimension data pack is enabled."));
            return 0;
        }
        UUID weaponId = OathboundService.getWeaponUuid(sword);
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(server);
        if (data.hasClaimedSigil(weaponId)) {
            source.sendFailure(Component.literal("This sword has already claimed its Oathkeeper's Sigil."));
            return 0;
        }
        if (data.get(player.getUUID()) != null) {
            source.sendFailure(Component.literal("A Stage 3 duel is already registered for you."));
            return 0;
        }
        VoidArenaService.ensureArenaGenerated(arena);
        int original = OathstrikeEnchantment.getLevel(sword);
        OathkeeperStage3SavedData.DuelRecord record = new OathkeeperStage3SavedData.DuelRecord(
                player.getUUID().toString(), weaponId.toString(), player.level().dimension().identifier().toString(),
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
                original, "", false);
        data.put(record);
        applyTrial(sword, arena);
        if (!player.teleportTo(arena, 0.0D, 65.0D, 22.0D, Set.of(), 180.0F, 0.0F, true)) {
            restoreTrialForPlayer(player, record, server);
            data.remove(player.getUUID());
            source.sendFailure(Component.literal("Could not enter the Void Arena."));
            return 0;
        }
        Skeleton boss = spawnBoss(arena, player, record);
        if (boss == null) {
            endDuel(player, false, "The Fallen Oathkeeper could not be summoned.", true);
            return 0;
        }
        data.put(record.withBoss(boss.getUUID()));
        source.sendSuccess(() -> Component.literal("The Knight's Trial begins. The Fallen Oathkeeper awaits.").withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static void applyTrial(ItemStack sword, ServerLevel level) {
        if (sword == null || sword.isEmpty() || isTrialStack(sword)) return;
        int original = OathstrikeEnchantment.getLevel(sword);
        Holder<Enchantment> holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable ench = new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        ench.set(holder, OathstrikeEnchantment.MAX_LEVEL);
        sword.set(DataComponents.ENCHANTMENTS, ench.toImmutable());
        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> {
            tag.putBoolean(TRIAL_FLAG, true);
            tag.putString(TRIAL_WEAPON, Objects.toString(OathboundService.getWeaponUuid(sword), ""));
            tag.putInt(TRIAL_ORIGINAL, original);
        });
    }

    public static boolean isProtectedSigil(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(SIGIL_MARKER, false);
    }

    private static boolean isTrialStack(ItemStack stack) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getBooleanOr(TRIAL_FLAG, false);
    }

    private static void restoreTrialStack(ItemStack stack, ServerLevel level, UUID weaponId) {
        if (stack == null || stack.isEmpty() || !isTrialStack(stack)) return;
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        var tag = data.copyTag();
        if (!Objects.equals(tag.getStringOr(TRIAL_WEAPON, ""), weaponId.toString())) return;
        int original = Math.max(0, Math.min(OathstrikeEnchantment.MAX_LEVEL, tag.getIntOr(TRIAL_ORIGINAL, 0)));
        Holder<Enchantment> holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable ench = new ItemEnchantments.Mutable(stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        ench.set(holder, original);
        stack.set(DataComponents.ENCHANTMENTS, ench.toImmutable());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> {
            t.remove(TRIAL_FLAG); t.remove(TRIAL_WEAPON); t.remove(TRIAL_ORIGINAL);
        });
    }

    private static void restoreTrialForPlayer(ServerPlayer player, OathkeeperStage3SavedData.DuelRecord record, MinecraftServer server) {
        UUID weapon = record.weaponId();
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) restoreTrialStack(player.getInventory().getItem(i), (ServerLevel) player.level(), weapon);
        restoreTrialStack(player.getOffhandItem(), (ServerLevel) player.level(), weapon);
        restoreTrialStack(player.getMainHandItem(), (ServerLevel) player.level(), weapon);
        for (int i = 0; i < player.getEnderChestInventory().getContainerSize(); i++) restoreTrialStack(player.getEnderChestInventory().getItem(i), (ServerLevel) player.level(), weapon);
        for (ServerLevel level : server.getAllLevels()) {
            Iterator<Entity> entities = level.getAllEntities().iterator();
            int scanned = 0;
            while (entities.hasNext() && scanned < 4096) {
                Entity entity = entities.next();
                scanned++;
                if (entity instanceof ItemEntity item) restoreTrialStack(item.getItem(), level, weapon);
            }
        }
    }

    static Skeleton spawnBoss(ServerLevel level, ServerPlayer challenger, OathkeeperStage3SavedData.DuelRecord record) {
        Skeleton boss = EntityTypes.SKELETON.create(level, EntitySpawnReason.EVENT);
        if (boss == null) return null;
        boss.setPos(0.5D, 65.0D, 0.5D);
        boss.addTag(BOSS_TAG);
        boss.setCustomName(Component.literal("The Fallen Oathkeeper").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        boss.setCustomNameVisible(true);
        boss.setPersistenceRequired();
        boss.setCanPickUpLoot(false);
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAX_HEALTH);
        boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.32D);
        boss.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(AGGRO_RANGE);
        boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.7D);
        boss.setHealth(MAX_HEALTH);
        boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, true, false, false));
        equipBoss(level, boss);
        boss.setTarget(challenger);
        if (!level.addFreshEntity(boss)) return null;
        BOSS_IDS.add(boss.getUUID());
        ServerBossEvent bar = new ServerBossEvent(boss.getUUID(), Component.literal("The Fallen Oathkeeper — Phase 1"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        bar.addPlayer(challenger);
        BARS.put(boss.getUUID(), bar);
        CombatState state = new CombatState();
        state.nextSwitch = level.getGameTime() + 120;
        state.nextSkill = level.getGameTime() + 35;
        state.attackWindowStart = level.getGameTime();
        state.blockWindowStart = level.getGameTime();
        state.sampleX = challenger.getX(); state.sampleZ = challenger.getZ();
        STATES.put(boss.getUUID(), state);
        return boss;
    }

    private static void equipBoss(ServerLevel level, Skeleton boss) {
        ItemStack[] armor = {new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE),
                new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS)};
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        Holder<Enchantment> protection = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", "protection")));
        Holder<Enchantment> unbreaking = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", "unbreaking")));
        for (int i = 0; i < armor.length; i++) {
            ItemEnchantments.Mutable ench = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            ench.set(protection, 4); ench.set(unbreaking, 10);
            armor[i].set(DataComponents.ENCHANTMENTS, ench.toImmutable());
            boss.setItemSlot(slots[i], armor[i]); boss.setDropChance(slots[i], 0.0F);
        }
        setWeapon(boss, Weapon.SWORD);
    }

    private static void setWeapon(Skeleton boss, Weapon weapon) {
        ItemStack stack = switch (weapon) {
            case SWORD -> new ItemStack(Items.NETHERITE_SWORD);
            case AXE -> new ItemStack(Items.NETHERITE_AXE);
            case CROSSBOW -> new ItemStack(Items.CROSSBOW);
            case SHIELD -> new ItemStack(Items.SHIELD);
            case HOE -> new ItemStack(Items.NETHERITE_HOE);
        };
        boss.setItemSlot(EquipmentSlot.MAINHAND, stack);
        boss.setItemSlot(EquipmentSlot.OFFHAND, weapon == Weapon.SHIELD ? new ItemStack(Items.SHIELD) : ItemStack.EMPTY);
        boss.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        boss.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
    }

    private static boolean isBoss(Skeleton boss) {
        if (boss == null) return false;
        if (BOSS_IDS.contains(boss.getUUID())) return true;
        return OathkeeperStage3SavedData.get(boss.level().getServer()).findByBoss(boss.getUUID()) != null;
    }

    private static void tick(MinecraftServer server) {
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(server);
        ServerLevel arena = server.getLevel(VoidArenaDimensions.VOID_ARENA);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            OathkeeperStage3SavedData.DuelRecord duel = data.get(player.getUUID());
            if (duel == null) continue;
            if (!player.isAlive()) { endDuel(player, false, "The trial has ended.", true); continue; }
            if (!player.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)) {
                endDuel(player, false, "You left the Void Arena. The trial has ended.", true);
                continue;
            }
            if (player.tickCount % 10 == 0) {
                boolean found = false;
                for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                    if (duel.weaponId().equals(OathboundService.getWeaponUuid(player.getInventory().getItem(i)))) {
                        found = true;
                        break;
                    }
                }
                if (!found && !duel.victory()) {
                    endDuel(player, false, "Your Oathbound Sword is no longer in your inventory.", true);
                    continue;
                }
            }
            UUID bossId = duel.bossId();
            if (!duel.victory() && bossId != null && arena != null) {
                Entity entity = arena.getEntity(bossId);
                if (entity instanceof Skeleton boss && boss.isAlive() && isBoss(boss)) {
                    tickBoss(arena, boss, data);
                }
            }
        }
    }

    static void tickForGameTest(MinecraftServer server) {
        tick(server);
    }

    private static boolean hasNearbyAnvil(ServerPlayer player) {
        BlockPos origin = player.blockPosition();
        for (int dx = -5; dx <= 5; dx++) {
            for (int dy = -5; dy <= 5; dy++) {
                for (int dz = -5; dz <= 5; dz++) {
                    if (dx * dx + dy * dy + dz * dz > 25) continue;
                    BlockPos pos = origin.offset(dx, dy, dz);
                    if (player.level().hasChunkAt(pos)
                            && AlveusRepairService.isAnvilState(player.level().getBlockState(pos))) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    static boolean hasNearbyAnvilForGameTest(ServerPlayer player) {
        return player != null && hasNearbyAnvil(player);
    }

    static boolean isStage3AnvilInteractionForGameTest(ServerPlayer player, InteractionHand hand, BlockPos pos) {
        return player != null && hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown()
                && AlveusRepairService.isAnvilState(player.level().getBlockState(pos))
                && OathboundQuestService.canUnlockStage3(player, player.getMainHandItem());
    }

    private static void tickBoss(ServerLevel level, Skeleton boss, OathkeeperStage3SavedData data) {
        tickBoss(level, boss, data, null);
    }

    static void tickBossForGameTest(ServerLevel level, Skeleton boss, ServerPlayer target) {
        tickBoss(level, boss, null, target);
    }

    static void tickEncounterForGameTest(ServerLevel level, UUID bossId, ServerPlayer target,
                                         boolean forceProjectileSkill) {
        Entity entity = level.getEntity(bossId);
        if (!(entity instanceof Skeleton boss) || !boss.isAlive() || !isBoss(boss)) return;
        if (forceProjectileSkill) {
            CombatState state = STATES.computeIfAbsent(boss.getUUID(), id -> new CombatState());
            state.pendingSkill = Skill.PIERCING_VOLLEY;
            state.pendingSkillAt = level.getGameTime();
        }
        tickBoss(level, boss, null, target);
    }

    private static void tickBoss(ServerLevel level, Skeleton boss, OathkeeperStage3SavedData data,
                                 ServerPlayer forcedTarget) {
        ServerPlayer target = forcedTarget;
        if (target == null) {
            double nearestDistanceSquared = AGGRO_RANGE * AGGRO_RANGE;
            for (ServerPlayer candidate : level.getPlayers(
                    player -> player.isAlive() && data.get(player.getUUID()) != null)) {
                double distanceSquared = boss.distanceToSqr(candidate);
                if (distanceSquared <= nearestDistanceSquared) {
                    nearestDistanceSquared = distanceSquared;
                    target = candidate;
                }
            }
        } else if (!target.isAlive() || target.level() != level) {
            return;
        }
        if (target == null) return;
        boss.setTarget(target);
        CombatState s = STATES.computeIfAbsent(boss.getUUID(), id -> new CombatState());
        long now = level.getGameTime();
        boolean phaseTwo = phaseTwoForGameTest(boss.getHealth());
        if (phaseTwo != s.phaseTwo) {
            s.phaseTwo = phaseTwo;
            boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(phaseTwo ? 0.43D : 0.32D);
            ServerBossEvent bar = BARS.get(boss.getUUID());
            if (bar != null) bar.setName(Component.literal("The Fallen Oathkeeper — Phase " + (phaseTwo ? "2" : "1")));
            level.playSound(null, boss.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.4F, phaseTwo ? 0.75F : 1.0F);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY()+1, boss.getZ(), 40, 1.2, 1.0, 1.2, 0.04);
        }
        ServerBossEvent bar = BARS.get(boss.getUUID());
        if (bar != null) {
            bar.setProgress(Math.max(0.0F, boss.getHealth() / boss.getMaxHealth()));
            if (!bar.getPlayers().contains(target)) bar.addPlayer(target);
        }
        updateAdaptiveCounter(level, boss, target, s, now);
        if (s.pendingSkill != null) {
            if (now >= s.pendingSkillAt) {
                Skill pending = s.pendingSkill;
                s.pendingSkill = null;
                executeSkill(level, boss, target, s, pending, now);
            }
            return;
        }
        if (now < s.nextSkill) return;
        s.nextSkill = now + (s.phaseTwo ? 42 : 65);
        performSkill(level, boss, target, s, now);
    }

    static int skillCountForGameTest() { return Skill.values().length; }
    static boolean phaseTwoForGameTest(float health) { return health <= MAX_HEALTH * 0.5F; }
    static void cleanupBossForGameTest(Skeleton boss) { if (boss != null) { ServerBossEvent bar=BARS.remove(boss.getUUID()); if(bar!=null)bar.removeAllPlayers(); STATES.remove(boss.getUUID()); boss.discard(); } }
    static int weaponCountForGameTest() { return Weapon.values().length; }
    static String chooseAdaptiveWeaponForGameTest(int shieldBlocks, boolean ranged, int attacks, boolean passive) {
        if (shieldBlocks >= 2) return "AXE";
        if (ranged) return "CROSSBOW";
        if (attacks >= 4) return "SHIELD";
        if (passive) return "HOE";
        return "SWORD";
    }
    static boolean isTrialStackForGameTest(ItemStack stack) { return isTrialStack(stack); }
    static void restoreTrialStackForGameTest(ItemStack stack, ServerLevel level, UUID id) { restoreTrialStack(stack, level, id); }
    static Skeleton spawnBossForGameTest(ServerLevel level, ServerPlayer challenger) {
        OathkeeperStage3SavedData.DuelRecord record = new OathkeeperStage3SavedData.DuelRecord(
                challenger.getUUID().toString(), UUID.randomUUID().toString(),
                challenger.level().dimension().identifier().toString(),
                challenger.getX(), challenger.getY(), challenger.getZ(), challenger.getYRot(), challenger.getXRot(),
                0, "", false);
        return spawnBoss(level, challenger, record);
    }
    private static void updateAdaptiveCounter(ServerLevel level, Skeleton boss, ServerPlayer p, CombatState s, long now) {
        if (now - s.attackWindowStart > 60) { s.attackWindowStart = now; s.attacksInWindow = 0; }
        if (now - s.blockWindowStart > 100) { s.blockWindowStart = now; s.shieldBlocks = 0; }
        double moved = Math.hypot(p.getX() - s.sampleX, p.getZ() - s.sampleZ);
        boolean passive = false;
        if (now - s.lastMovementSample >= 80) {
            passive = moved < 1.5D;
            s.sampleX = p.getX(); s.sampleZ = p.getZ(); s.lastMovementSample = now;
        }
        boolean usingRanged = p.getMainHandItem().is(Items.BOW) || p.getMainHandItem().is(Items.CROSSBOW);
        boolean far = p.distanceTo(boss) > 7.0D;
        if (far) { if (s.rangedSince == 0L) s.rangedSince = now; } else s.rangedSince = 0L;
        boolean ranged = usingRanged || (s.rangedSince != 0L && now - s.rangedSince >= 60L);
        String desired = chooseAdaptiveWeaponForGameTest(s.shieldBlocks, ranged, s.attacksInWindow, passive);
        switchWeapon(boss, s, Weapon.valueOf(desired), now);
    }

    private static void switchWeapon(Skeleton boss, CombatState s, Weapon weapon, long now) {
        if (s.weapon == weapon || now < s.nextSwitch) return;
        s.weapon = weapon; s.nextSwitch = now + (s.phaseTwo ? 80 : 120);
        setWeapon(boss, weapon);
        boss.level().playSound(null, boss.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(), SoundSource.HOSTILE, 1.0F, 0.8F + boss.getRandom().nextFloat()*0.3F);
    }

    private static void performSkill(ServerLevel level, Skeleton boss, ServerPlayer p, CombatState s, long now) {
        Skill skill = switch (s.weapon) {
            case SWORD -> Skill.values()[boss.getRandom().nextInt(3)];
            case AXE -> Skill.values()[3 + boss.getRandom().nextInt(3)];
            case CROSSBOW -> Skill.values()[6 + boss.getRandom().nextInt(3)];
            case SHIELD -> Skill.values()[9 + boss.getRandom().nextInt(3)];
            case HOE -> Skill.values()[12 + boss.getRandom().nextInt(3)];
        };
        s.lastSkill = skill;
        s.pendingSkill = skill;
        s.pendingSkillAt = now + 20L;
        s.heavyTelegraphUntil = s.pendingSkillAt;
        level.playSound(null, boss.blockPosition(), SoundEvents.ANVIL_LAND, SoundSource.HOSTILE, 0.9F, 0.75F);
        level.sendParticles(ParticleTypes.CRIT, boss.getX(), boss.getY()+1.0D, boss.getZ(), 18, 0.7, 0.7, 0.7, 0.1);
    }

    private static void executeSkill(ServerLevel level, Skeleton boss, ServerPlayer p, CombatState s, Skill skill, long now) {
        Vec3 direction = p.position().subtract(boss.position()).normalize();
        switch (skill) {
            case OATHBOUND_DASH -> { boss.setDeltaMovement(direction.scale(s.phaseTwo ? 1.7 : 1.3).add(0,0.15,0)); damageIfNear(level,boss,p,12,3.0); }
            case TWIN_OATH -> { damageIfNear(level,boss,p,9,3.0); damageIfNear(level,boss,p,9,3.0); }
            case FALLEN_RETINUE -> radialDamage(level,boss,p,10,5.0);
            case SHATTER_GUARD -> { damageIfNear(level,boss,p,14,3.2); p.getCooldowns().addCooldown(new ItemStack(Items.SHIELD),80); }
            case IRON_CLEAVE -> damageIfNear(level,boss,p,16,3.2);
            case EARTH_SLAM -> { radialDamage(level,boss,p,12,5.5); p.setDeltaMovement(p.getDeltaMovement().add(0,0.9,0)); }
            case PIERCING_VOLLEY -> firePiercingVolley(level, boss, p);
            case SUPPRESSING_SHOT -> { fireSuppressingShot(level, boss, p); p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS,50,1)); }
            case SCATTER_BOLT -> fireScatterBolt(level, boss, p);
            case AEGIS_BASH -> { damageIfNear(level,boss,p,10,2.5); p.setDeltaMovement(direction.scale(-1.1).add(0,0.3,0)); }
            case OATH_WALL -> { s.guarding=true; s.guardUntil=now+40L; boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,40,2)); }
            case DEFLECT_STANCE -> { s.guarding=true; s.guardUntil=now+35L; boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,35,1)); }
            case REAPERS_PULL -> { p.setDeltaMovement(direction.scale(-0.8).add(0,0.15,0)); damageIfNear(level,boss,p,6,14.0); }
            case ROOT_SNARE -> p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SLOWNESS,80,3));
            case HARVEST_STRIKE -> damageIfNear(level,boss,p,18,3.0);
        }
        boss.setAggressive(true);
    }

    private static AbstractArrow createBossArrow(ServerLevel level, Skeleton boss, Vec3 origin, Vec3 aim, double damage, float speed, float inaccuracy) {
        ItemStack crossbow = boss.getMainHandItem();
        AbstractArrow arrow = ProjectileUtil.getMobArrow(boss, new ItemStack(Items.ARROW), 1.0F, crossbow);
        arrow.setPos(origin.x, origin.y, origin.z);
        arrow.setBaseDamage(damage);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        Projectile.spawnProjectileUsingShoot(arrow, level, new ItemStack(Items.ARROW),
                aim.x, aim.y, aim.z, speed, inaccuracy);
        return arrow;
    }

    private static void firePiercingVolley(ServerLevel level, Skeleton boss, ServerPlayer target) {
        Vec3 origin = boss.getEyePosition();
        Vec3 base = target.getEyePosition().subtract(origin);
        Vec3 side = new Vec3(-base.z, 0.0D, base.x).normalize();
        for (int i = -2; i <= 2; i++) {
            Vec3 aim = base.add(side.scale(i * 0.12D));
            createBossArrow(level, boss, origin, aim, 5.0D, 3.2F, 0.04F);
        }
    }

    private static void fireSuppressingShot(ServerLevel level, Skeleton boss, ServerPlayer target) {
        Vec3 origin = boss.getEyePosition();
        Vec3 aim = target.getEyePosition().subtract(origin);
        createBossArrow(level, boss, origin, aim, 8.0D, 3.6F, 0.0F);
    }

    private static void fireScatterBolt(ServerLevel level, Skeleton boss, ServerPlayer target) {
        for (int i = 0; i < 12; i++) {
            double x = target.getX() + (level.getRandom().nextDouble() - 0.5D) * 20.0D;
            double z = target.getZ() + (level.getRandom().nextDouble() - 0.5D) * 20.0D;
            Vec3 origin = new Vec3(x, target.getY() + 12.0D, z);
            Vec3 aim = new Vec3(target.getX() - x, -12.0D, target.getZ() - z);
            createBossArrow(level, boss, origin, aim, 5.0D, 2.8F, 0.12F);
        }
    }

    private static void damageIfNear(ServerLevel level, Skeleton boss, ServerPlayer p, float damage, double range) {
        if (boss.distanceTo(p) <= range) p.hurt(level.damageSources().mobAttack(boss), damage);
    }
    private static void radialDamage(ServerLevel level, Skeleton boss, ServerPlayer p, float damage, double radius) {
        if (boss.distanceTo(p) <= radius) damageIfNear(level,boss,p,damage,radius);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK,boss.getX(),boss.getY()+0.3,boss.getZ(),24,radius/3,0.2,radius/3,0.02);
    }

    private static void onDeath(LivingEntity entity) {
        if (entity instanceof ServerPlayer deadPlayer) {
            OathkeeperStage3SavedData.DuelRecord active = OathkeeperStage3SavedData.get(deadPlayer.level().getServer()).get(deadPlayer.getUUID());
            if (active != null) endDuel(deadPlayer, false, "You fell in the Knight's Trial.", true);
            return;
        }
        if (!(entity instanceof Skeleton boss) || !isBoss(boss)) return;
        ServerLevel level = (ServerLevel) boss.level();
        ServerBossEvent bar = BARS.remove(boss.getUUID());
        if (bar != null) bar.removeAllPlayers();
        STATES.remove(boss.getUUID());
        BOSS_IDS.remove(boss.getUUID());
        MinecraftServer server = level.getServer();
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(server);
        OathkeeperStage3SavedData.DuelRecord duel = null;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            OathkeeperStage3SavedData.DuelRecord found = data.get(p.getUUID());
            if (found != null && boss.getUUID().equals(found.bossId())) { duel = found; break; }
        }
        if (duel == null) return;
        ServerPlayer player = server.getPlayerList().getPlayer(duel.playerId());
        data.put(duel.withVictory());
        if (player != null) {
            restoreTrialForPlayer(player, duel, server);
            awardSigil(player, duel, level);
            returnPlayer(player, duel, server);
        }
        data.remove(duel.playerId());
    }

    private static void awardSigil(ServerPlayer player, OathkeeperStage3SavedData.DuelRecord duel, ServerLevel level) {
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(level.getServer());
        if (!data.claimSigil(duel.weaponId())) return;
        ItemStack sigil = new ItemStack(Items.NETHER_STAR);
        sigil.set(DataComponents.CUSTOM_NAME, Component.literal("Oathkeeper's Sigil").withStyle(ChatFormatting.LIGHT_PURPLE, ChatFormatting.BOLD));
        CustomData.update(DataComponents.CUSTOM_DATA, sigil, tag -> {
            tag.putBoolean(SIGIL_MARKER, true); tag.putString("OathboundWeaponUUID", duel.weaponUuid());
        });
        if (!player.getInventory().add(sigil)) {
            ItemEntity drop = new ItemEntity(level, player.getX(), player.getY()+0.5, player.getZ(), sigil);
            drop.setUnlimitedLifetime(); level.addFreshEntity(drop);
        }
        player.sendSystemMessage(Component.literal("Victory! The Oathkeeper's Sigil is bound to your Oathbound Sword. Forge Oathstrike V yourself in Stage 4.").withStyle(ChatFormatting.GOLD));
    }

    private static int surrender(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (OathkeeperStage3SavedData.get(source.getServer()).get(player.getUUID()) == null) {
            source.sendFailure(Component.literal("You are not currently in a Stage 3 duel.")); return 0;
        }
        endDuel(player, false, "You surrendered. The trial has ended.", true);
        return 1;
    }

    private static void endDuel(ServerPlayer player, boolean victory, String message, boolean returnToOrigin) {
        MinecraftServer server = player.level().getServer();
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(server);
        OathkeeperStage3SavedData.DuelRecord duel = data.get(player.getUUID());
        if (duel == null) return;
        restoreTrialForPlayer(player, duel, server);
        UUID bossId = duel.bossId();
        if (bossId != null) BOSS_IDS.remove(bossId);
        if (bossId != null) for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(bossId);
            if (entity != null) entity.discard();
            ServerBossEvent bar = BARS.remove(bossId);
            if (bar != null) bar.removeAllPlayers();
            STATES.remove(bossId);
        }
        if (returnToOrigin) returnPlayer(player, duel, server);
        data.remove(player.getUUID());
        player.sendSystemMessage(Component.literal(message));
    }

    private static void returnPlayer(ServerPlayer player, OathkeeperStage3SavedData.DuelRecord duel, MinecraftServer server) {
        ResourceKey<Level> key;
        try { key = ResourceKey.create(Registries.DIMENSION, Identifier.parse(duel.dimension())); }
        catch (IllegalArgumentException ex) { key = Level.OVERWORLD; }
        ServerLevel destination = server.getLevel(key);
        if (destination == null) destination = server.overworld();
        player.teleportTo(destination, duel.x(), duel.y(), duel.z(), Set.of(), duel.yaw(), duel.pitch(), true);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        OathkeeperStage3SavedData.DuelRecord duel = OathkeeperStage3SavedData.get(player.level().getServer()).get(player.getUUID());
        if (duel != null) endDuel(player, false, "Your disconnect ended the Knight's Trial.", true);
    }

    public static void onJoin(ServerPlayer player) {
        if (player == null) return;
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(player.level().getServer());
        OathkeeperStage3SavedData.DuelRecord duel = data.get(player.getUUID());
        if (duel == null) return;
        restoreTrialForPlayer(player, duel, player.level().getServer());
        if (duel.victory()) awardSigil(player, duel, (ServerLevel) player.level());
        returnPlayer(player, duel, player.level().getServer());
        data.remove(player.getUUID());
        player.sendSystemMessage(Component.literal("Your unfinished Knight's Trial was safely closed after reconnecting."));
    }
}
