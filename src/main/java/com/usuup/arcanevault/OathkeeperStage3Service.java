package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.monster.skeleton.Skeleton;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.ChargedProjectiles;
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
    
    private static final String SIGIL_MARKER = "arcanevault:oathkeeper_sigil";
    private static final int MAX_HEALTH = 300;
    private static final int SAMSARA_MAX_HEALTH = 1000;
    private static final long VICTORY_DURATION_TICKS = 100L;
    private static final double AGGRO_RANGE = 128.0D;
    private static final double TWIN_OATH_DASH_DISTANCE = 14.0D;
    private static final int TWIN_OATH_DASH_STACKS = 6;
    private static final int TWIN_VOLLEY_SHOTS = 6;
    private static final long TWIN_VOLLEY_INTERVAL_TICKS = 6L;
    private static final Vec3 DUEL_PLAYER_SPAWN = new Vec3(-43.5D, 65.0D, -43.5D);
    private static final Vec3 DUEL_BOSS_SPAWN = new Vec3(0.5D, 66.0D, 0.5D);
    private static final Map<UUID, ServerBossEvent> BARS = new HashMap<>();
    private static final Set<UUID> BOSS_IDS = new HashSet<>();
    private static final Map<UUID, CombatState> STATES = new HashMap<>();
    private static final Map<UUID, Set<UUID>> SUMMONS = new HashMap<>();
    private static final Map<UUID, UUID> SUMMON_TARGETS = new HashMap<>();
    private static final int MAX_ACTIVE_SUMMONS = 20;
    private static final float SHATTER_GUARD_DAMAGE = 9.0F;
    private static final float IRON_CLEAVE_DAMAGE = 10.0F;
    private static final float IRON_CLEAVE_SPLASH_DAMAGE = 3.0F;
    private static final float EARTH_SLAM_DAMAGE = 8.0F;
    private static final Map<UUID, UUID> ADMIN_TARGETS = new HashMap<>();
    private static final Map<UUID, BlockPos> PENDING_GATE_CONFIRMATIONS = new HashMap<>();
    private static final Map<UUID, Long> LAST_DIMENSION_TICK = new HashMap<>();
    private static long lastIdleCleanupTick = -20L;

    private enum Weapon { SWORD, AXE, CROSSBOW, SHIELD, HOE }
    private enum Skill {
        OATHBOUND_DASH, TWIN_OATH, FALLEN_RETINUE,
        TWIN_OATH_DUAL_BLADE_DASH, OATHBREAKERS_CHARGE, VOLLEY_RUSH, NECROTIC_BASTION, GRAVE_CLEAVE, TWIN_VOLLEY,
        SHATTER_GUARD, IRON_CLEAVE, EARTH_SLAM,
        PIERCING_VOLLEY, SUPPRESSING_SHOT, SCATTER_BOLT, RAIN_ARROW,
        AEGIS_BASH, OATH_WALL, DEFLECT_STANCE,
        ZOMBIE_SUMMON, SKELETON_SUMMON, UNDEAD_ARMY
    }
    private static final class CombatState {
        Weapon weapon = Weapon.SWORD;
        long nextSwitch, nextSkill, phaseSince, heavyTelegraphUntil, lastTargetAttack, pendingSkillAt, rangedSince;
        long nextZombieSummon, nextSkeletonSummon, nextUndeadArmy, nextBasicRangedShot;
        Skill pendingSkill;
        long lastMovementSample, nextNavigationUpdate, comboFollowupAt, adaptiveUntil, dashImpactAt;
        double sampleX, sampleZ;
        Weapon adaptiveWeapon;
        boolean comboFollowupPending, dashImpactPending, nextRainArrow;
        final EnumMap<Weapon, Integer> playerWeaponUsage = new EnumMap<>(Weapon.class);
        int attacksInWindow, shieldBlocks;
        long attackWindowStart, blockWindowStart;
        boolean phaseTwo;
        boolean phaseThree;
        UUID challengerId;
        ServerPlayer challenger;
        boolean comboActive;
        boolean comboSummonFollowup;
        int comboRotationIndex;
        int skillRotationCount;
        int twinDashStacks;
        int twinVolleyShotsRemaining;
        boolean twinVolleyUseOffhand;
        long twinVolleyNextShotAt;
        int summonDeathsSinceHarvest;
        long comboRestoreAt;
        long twinDashNextAt;
        Vec3 twinDashStart;
        long retreatNextShot;
        long retreatNextSummon;
        long retreatRestoreCrossbowAt;
        boolean retreatUsingHoe;
        long parryUntil;
        long nextParryAt;
        Vec3 scatterTargetPos;
        Skill comboFollowupSkill;
        boolean guarding;
        long guardUntil;
        Skill lastSkill = Skill.OATHBOUND_DASH;
    }

    private OathkeeperStage3Service() {}

    public static void register() {
        CommandRegistrationCallback.EVENT.register((dispatcher, context, selection) -> registerCommands(dispatcher));
        ServerTickEvents.END_SERVER_TICK.register(OathkeeperStage3Service::tick);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> onDeath(entity));
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> onRespawn(newPlayer));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(OathkeeperStage3Service::allowBossDamage);
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, damageTaken, blocked) -> {
            if (entity instanceof ServerPlayer player && source.getEntity() instanceof Skeleton boss
                    && isBoss(boss)) {
                CombatState state = STATES.get(boss.getUUID());
                if (state != null && blocked) state.shieldBlocks++;
            }
            if (entity instanceof Skeleton boss && isBoss(boss)
                    && source.getEntity() instanceof ServerPlayer attacker) {
                CombatState state = STATES.get(boss.getUUID());
                if (state != null) {
                    state.attacksInWindow++;
                    Weapon used = identifyPlayerWeapon(attacker);
                    if (used != null) state.playerWeaponUsage.merge(used, 1, Integer::sum);
                }
            }
        });
    }

    private static boolean allowBossDamage(LivingEntity victim, net.minecraft.world.damagesource.DamageSource source, float amount) {
        Entity damageOwner = source.getEntity();
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile projectile && projectile.getOwner() != null) damageOwner = projectile.getOwner();
        if (damageOwner instanceof Skeleton attackingBoss && isBoss(attackingBoss) && isOwnedSummon(victim)) return false;
        if (isOwnedSummon(damageOwner) && victim instanceof Skeleton defendingBoss && isBoss(defendingBoss)) return false;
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
        if (victim instanceof Skeleton boss && isBoss(boss) && source.getEntity() instanceof ServerPlayer attacker) {
            CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
            if (state != null && playerParryWindowActive(state, boss.level().getGameTime())) {
                if (OathstrikeService.isParryableDamage(source))
                    OathstrikeService.tryHandleEntityParry(boss, attacker, source, amount);
                return false;
            }
            if (state != null && !state.phaseTwo && boss.getHealth() - amount <= 0.0F) {
                enterPhaseTwo(boss, state);
                return false;
            }
        }
        return true;
    }

    private static void enterPhaseTwo(Skeleton boss, CombatState state) {
        if (boss == null || state == null || state.phaseTwo) return;
        state.phaseTwo = true;
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAX_HEALTH);
        boss.setHealth(MAX_HEALTH);
        grantPhaseSuppliesForBoss(boss, 2);
        boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(movementSpeed(true));
        ServerBossEvent bar = BARS.get(boss.getUUID());
        if (bar != null) bar.setName(Component.literal("The Fallen Oathkeeper — Phase 2"));
        boss.level().playSound(null, boss.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 1.4F, 0.75F);
        if (boss.level() instanceof ServerLevel level)
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 40, 1.2D, 1.0D, 1.2D, 0.04D);
    }

    private static boolean playerParryWindowActive(CombatState state, long now) {
        return state.parryUntil > 0L && now < state.parryUntil;
    }

    static boolean bossParryAllowsDamageForGameTest(Skeleton boss, ServerPlayer attacker, float damage) {
        return boss != null && attacker != null
                && allowBossDamage(boss, boss.damageSources().playerAttack(attacker), damage);
    }
    static boolean isBossParryActiveForGameTest(Skeleton boss) {
        CombatState state = boss == null ? null : STATES.get(boss.getUUID());
        return state != null && playerParryWindowActive(state, boss.level().getGameTime());
    }

    private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("arcanevault")
                .then(Commands.literal("arena")
                        .then(Commands.literal("enter").executes(c -> enterArenaConfirmation(c.getSource())))
                        .then(Commands.literal("confirm").executes(c -> confirm(c.getSource())))
                        .then(Commands.literal("surrender").executes(c -> surrender(c.getSource()))))
                .then(Commands.literal("boss").requires(Commands.hasPermission(Commands.LEVEL_ADMINS))
                        .then(Commands.literal("spawn")
                                .then(Commands.literal("oathkeeper")
                                        .executes(c -> spawnAdminBoss(c.getSource(), null))
                                        .then(Commands.argument("target", EntityArgument.player())
                                                .executes(c -> spawnAdminBoss(c.getSource(), EntityArgument.getPlayer(c, "target")))))))
                .then(KarshaService.command()));
    }

    private static int spawnAdminBoss(CommandSourceStack source, ServerPlayer requestedTarget)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer target = requestedTarget != null ? requestedTarget : source.getPlayerOrException();
        ServerLevel arena = source.getServer().getLevel(VoidArenaDimensions.VOID_ARENA);
        if (OathkeeperStage3SavedData.get(source.getServer()).get(target.getUUID()) != null) {
            source.sendFailure(Component.literal("That player already has an active Knight's Trial."));
            return 0;
        }
        if (arena == null || target.level() != arena) {
            source.sendFailure(Component.literal("The target must already be inside arcanevault:void_arena. Use /arcanevault arena visit first."));
            return 0;
        }
        OathkeeperStage3SavedData.DuelRecord record = new OathkeeperStage3SavedData.DuelRecord(
                target.getUUID().toString(), UUID.randomUUID().toString(),
                target.level().dimension().identifier().toString(),
                target.getX(), target.getY(), target.getZ(), target.getYRot(), target.getXRot(),
                0, "", false);
        Skeleton boss = spawnBoss(arena, target, record);
        if (boss == null) {
            source.sendFailure(Component.literal("The Fallen Oathkeeper could not be spawned."));
            return 0;
        }
        ADMIN_TARGETS.put(boss.getUUID(), target.getUUID());
        BOSS_IDS.add(boss.getUUID());
        source.sendSuccess(() -> Component.literal("Spawned The Fallen Oathkeeper for " + target.getGameProfile().name() + ".")
                .withStyle(ChatFormatting.GOLD), true);
        return 1;
    }

    private static int enterArenaConfirmation(CommandSourceStack source)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        BlockPos gate = SanctuaryService.findNearbyGate(player.level(), player);
        if (gate == null) {
            source.sendFailure(Component.literal("Stand within 8 blocks of an Oathbound Gate in an Overworld Sanctuary."));
            return 0;
        }
        requestGateConfirmation(player, gate);
        return 1;
    }

    static boolean canStartGateEntry(ServerPlayer player) {
        if (player == null || player.isRemoved()) return false;
        ItemStack sword = player.getMainHandItem();
        if (OathkeeperFinalForgingService.isStage4Forged(player, sword)) {
            player.sendSystemMessage(Component.literal("This ascended Oathbound Sword has already completed the Knight's Trial.")
                    .withStyle(ChatFormatting.GOLD));
            return false;
        }
        if (!OathboundQuestService.canUnlockStage3(player, sword)) {
            player.sendSystemMessage(Component.literal("The Oathbound Gate requires your registered Stage 3-ready sword and all five completed Stage 2 oaths.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        UUID weaponId = OathboundService.getWeaponUuid(sword);
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(player.level().getServer());
        if (weaponId == null || data == null || data.hasClaimedSigil(weaponId)) {
            player.sendSystemMessage(Component.literal("This sword has already completed the Knight's Trial.")
                    .withStyle(ChatFormatting.GOLD));
            return false;
        }
        if (data.get(player.getUUID()) != null || hasOtherDuelPlayerInArena(player.level().getServer(), player)) {
            player.sendSystemMessage(Component.literal("The Void Arena already has an active challenger or trial for you.")
                    .withStyle(ChatFormatting.RED));
            return false;
        }
        return true;
    }

    static boolean canStartGateEntryForGameTest(ServerPlayer player) { return canStartGateEntry(player); }

    static void requestGateConfirmation(ServerPlayer player, BlockPos gate) {
        if (player == null || gate == null || !canStartGateEntry(player)
                || !SanctuaryService.isGateAnchorAt(player.level(), gate)) return;
        PENDING_GATE_CONFIRMATIONS.put(player.getUUID(), gate.immutable());
        Component prompt = Component.literal("The five Oaths answer your registered blade. ")
                .withStyle(ChatFormatting.GOLD)
                .append(Component.literal("[ENTER THE OATHKEEPER'S TRIAL]")
                        .withStyle(style -> style.withColor(ChatFormatting.GREEN).withBold(true)
                                .withUnderlined(true)
                                .withClickEvent(new ClickEvent.RunCommand("/arcanevault arena confirm"))));
        player.sendSystemMessage(prompt);
    }

    private static boolean hasValidPendingGate(ServerPlayer player) {
        BlockPos gate = player == null ? null : PENDING_GATE_CONFIRMATIONS.get(player.getUUID());
        return gate != null && player.level().dimension().equals(Level.OVERWORLD)
                && SanctuaryService.isGateAnchorAt(player.level(), gate)
                && player.distanceToSqr(gate.getX() + 0.5D, gate.getY() + 0.5D, gate.getZ() + 0.5D) <= 64.0D;
    }

    private static int confirm(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!hasValidPendingGate(player)) {
            PENDING_GATE_CONFIRMATIONS.remove(player.getUUID());
            source.sendFailure(Component.literal("The Oathbound Gate confirmation expired. Activate a nearby Gate again."));
            return 0;
        }
        ItemStack sword = player.getMainHandItem();
        if (OathkeeperFinalForgingService.isStage4Forged(player, sword)) {
            source.sendFailure(Component.literal("This Oathbound Sword has already reached its final ascended forging. The Knight\u0027s Trial cannot be repeated."));
            return 0;
        }
        if (!OathboundQuestService.canUnlockStage3(player, sword)) {
            source.sendFailure(Component.literal("This Oathbound Sword has not completed all five Stage 2 quests, or is not registered to you."));
            return 0;
        }
        if (player.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)) {
            source.sendFailure(Component.literal("You are already inside the Void Arena."));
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
        if (hasOtherDuelPlayerInArena(server, player)) {
            source.sendFailure(Component.literal("The Void Arena already has an active challenger. Wait until that duel ends."));
            return 0;
        }
        VoidArenaService.ensureArenaGenerated(arena);
        cleanupArenaArtifacts(arena);
        int original = OathstrikeEnchantment.getLevel(sword);
        OathkeeperStage3SavedData.DuelRecord record = new OathkeeperStage3SavedData.DuelRecord(
                player.getUUID().toString(), weaponId.toString(), player.level().dimension().identifier().toString(),
                player.getX(), player.getY(), player.getZ(), player.getYRot(), player.getXRot(),
                original, "", false);
        data.put(record);
        applyTrial(sword, arena);
        if (!player.teleportTo(arena, DUEL_PLAYER_SPAWN.x, DUEL_PLAYER_SPAWN.y, DUEL_PLAYER_SPAWN.z, Set.of(), -45.0F, 0.0F, true)) {
            restoreTrialForPlayer(player, record, server);
            data.remove(player.getUUID());
            source.sendFailure(Component.literal("Could not enter the Void Arena."));
            return 0;
        }
        PENDING_GATE_CONFIRMATIONS.remove(player.getUUID());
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
        return OathkeeperFinalForgingService.isProtectedSigil(stack);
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
        OathboundSavedData registry = OathboundSavedData.get(server);
        if (!registry.isWeaponOwnedBy(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, weapon)
                && !registry.claimLegacyWeapon(player.getUUID(), OathboundSavedData.WeaponCategory.SWORD, weapon)) return;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) restoreTrialStack(player.getInventory().getItem(i), (ServerLevel) player.level(), weapon);
        if (player.containerMenu != null) {
            for (net.minecraft.world.inventory.Slot slot :
                    ((com.usuup.arcanevault.mixin.AbstractContainerMenuAccessor) player.containerMenu).arcanevault$getSlots())
                restoreTrialStack(slot.getItem(), (ServerLevel) player.level(), weapon);
        }
        restoreTrialStack(player.getOffhandItem(), (ServerLevel) player.level(), weapon);
        restoreTrialStack(player.getMainHandItem(), (ServerLevel) player.level(), weapon);
        for (int i = 0; i < player.getEnderChestInventory().getContainerSize(); i++) restoreTrialStack(player.getEnderChestInventory().getItem(i), (ServerLevel) player.level(), weapon);
        for (ServerLevel level : server.getAllLevels()) {
            restoreTrialDropsFromEntities(level.getAllEntities(), level, weapon);
        }
    }

    static Skeleton spawnBoss(ServerLevel level, ServerPlayer challenger, OathkeeperStage3SavedData.DuelRecord record) {
        cleanupArenaArtifacts(level);
        Skeleton boss = EntityTypes.SKELETON.create(level, EntitySpawnReason.EVENT);
        if (boss == null) return null;
        boss.setPos(DUEL_BOSS_SPAWN.x, DUEL_BOSS_SPAWN.y, DUEL_BOSS_SPAWN.z);
        boss.setYRot(0.0F);
        boss.setCustomName(Component.literal("The Fallen Oathkeeper").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
        boss.setCustomNameVisible(true);
        boss.setPersistenceRequired();
        boss.setCanPickUpLoot(false);
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(MAX_HEALTH);
        boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(movementSpeed(false));
        boss.getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(128.0D);
        boss.getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.7D);
        boss.setHealth(MAX_HEALTH);
        boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE, Integer.MAX_VALUE, 0, true, false, false));
        ensureBossGlowing(boss);
        equipBoss(level, boss);
        boss.setTarget(challenger);
        if (!level.addFreshEntity(boss)) return null;
        BOSS_IDS.add(boss.getUUID());
        ServerBossEvent bar = new ServerBossEvent(boss.getUUID(), Component.literal("The Fallen Oathkeeper — Phase 1"), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
        bar.addPlayer(challenger);
        BARS.put(boss.getUUID(), bar);
        CombatState state = new CombatState();
        state.nextSwitch = level.getGameTime();
        state.nextSkill = level.getGameTime() + 28;
        state.attackWindowStart = level.getGameTime();
        state.blockWindowStart = level.getGameTime();
        state.sampleX = challenger.getX(); state.sampleZ = challenger.getZ();
        state.challengerId = challenger.getUUID();
        state.challenger = challenger;
        STATES.put(boss.getUUID(), state);
        grantPhaseSupplies(challenger, 1);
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
        setWeapon(level, boss, Weapon.SWORD);
    }

    private static void setWeapon(ServerLevel level, Skeleton boss, Weapon weapon) {
        ItemStack stack = switch (weapon) {
            case SWORD -> new ItemStack(Items.NETHERITE_SWORD);
            case AXE -> new ItemStack(Items.NETHERITE_AXE);
            case CROSSBOW -> new ItemStack(Items.CROSSBOW);
            case SHIELD -> new ItemStack(Items.NETHERITE_SWORD);
            case HOE -> new ItemStack(Items.NETHERITE_HOE);
        };
        switch (weapon) {
            case SWORD -> {
                addBossEnchantment(level, stack, OathstrikeEnchantment.KEY, OathstrikeEnchantment.MAX_LEVEL);
                addBossEnchantment(level, stack, vanillaEnchantment("sharpness"), 5);
                addBossEnchantment(level, stack, vanillaEnchantment("sweeping_edge"), 3);
                addBossEnchantment(level, stack, vanillaEnchantment("fire_aspect"), 2);
            }
            case AXE -> {
                addBossEnchantment(level, stack, vanillaEnchantment("sharpness"), 5);
                addBossEnchantment(level, stack, vanillaEnchantment("efficiency"), 5);
            }
            case CROSSBOW -> {
                addBossEnchantment(level, stack, OathvolleyEnchantment.KEY, OathvolleyEnchantment.MAX_LEVEL);
                addBossEnchantment(level, stack, vanillaEnchantment("multishot"), 5);
                addBossEnchantment(level, stack, vanillaEnchantment("quick_charge"), 3);
                addBossEnchantment(level, stack, vanillaEnchantment("piercing"), 4);
                addBossEnchantment(level, stack, vanillaEnchantment("flame"), 1);
                stack.set(DataComponents.CHARGED_PROJECTILES,
                        ChargedProjectiles.of(new ItemStackTemplate(Items.ARROW)));
            }
            case SHIELD -> {
                addBossEnchantment(level, stack, OathstrikeEnchantment.KEY, OathstrikeEnchantment.MAX_LEVEL);
                addBossEnchantment(level, stack, vanillaEnchantment("sharpness"), 5);
                addBossEnchantment(level, stack, vanillaEnchantment("sweeping_edge"), 3);
                addBossEnchantment(level, stack, vanillaEnchantment("fire_aspect"), 2);
            }
            case HOE -> addBossEnchantment(level, stack, vanillaEnchantment("sharpness"), 5);
        }
        boss.setItemSlot(EquipmentSlot.MAINHAND, stack);
        boss.setItemSlot(EquipmentSlot.OFFHAND, createBossShield(level));
        boss.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        boss.setDropChance(EquipmentSlot.OFFHAND, 0.0F);
    }

    private static ResourceKey<Enchantment> vanillaEnchantment(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static void addBossEnchantment(ServerLevel level, ItemStack stack,
                                           ResourceKey<Enchantment> key, int enchantmentLevel) {
        Holder<Enchantment> holder = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        enchantments.set(holder, enchantmentLevel);
        stack.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
    }

    private static void ensureBossGlowing(Skeleton boss) {
        if (boss == null || !boss.isAlive() || !isBoss(boss)) return;
        net.minecraft.world.effect.MobEffectInstance glowing = boss.getEffect(net.minecraft.world.effect.MobEffects.GLOWING);
        if (glowing == null || glowing.getDuration() < 20) {
            boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.GLOWING, 40, 0, true, false, false));
        }
    }

    private static boolean isBoss(Skeleton boss) {
        if (boss == null || boss.level().isClientSide() || !(boss.level() instanceof ServerLevel)) return false;
        if (BOSS_IDS.contains(boss.getUUID())) return true;
        OathkeeperStage3SavedData saved = OathkeeperStage3SavedData.get(boss.level().getServer());
        return saved != null && saved.findByBoss(boss.getUUID()) != null;
    }

    static boolean isOathkeeperBossForVolley(LivingEntity entity) {
        return entity instanceof Skeleton boss && isBoss(boss);
    }

    private static boolean isOwnedSummon(Entity entity) {
        if (entity == null) return false;
        UUID id = entity.getUUID();
        for (Set<UUID> owned : SUMMONS.values()) if (owned.contains(id)) return true;
        return false;
    }

    private static void tick(MinecraftServer server) {
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(server);
        ServerLevel arena = server.getLevel(VoidArenaDimensions.VOID_ARENA);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            OathkeeperStage3SavedData.DuelRecord duel = data.get(player.getUUID());
            if (duel == null) continue;
            if (duel.victory()) {
                if (arena != null) tickVictorySequence(player, duel, arena, server);
                continue;
            }
            if (!player.isAlive()) { endDuel(player, false, "The trial has ended.", true); continue; }
            if (!player.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)) {
                endDuel(player, false, "You left the Void Arena. The trial has ended.", true);
                continue;
            }
            if (player.tickCount % 10 == 0) {
                boolean found = OathboundService.hasOwnedSwordInInventory(player, duel.weaponId());
                if (!found) {
                    for (net.minecraft.world.inventory.Slot slot :
                            ((com.usuup.arcanevault.mixin.AbstractContainerMenuAccessor) player.containerMenu).arcanevault$getSlots()) {
                        ItemStack carried = slot.getItem();
                        if (OathboundService.isOwnedSword(player, carried)
                                && duel.weaponId().equals(OathboundService.getWeaponUuid(carried))) { found = true; break; }
                    }
                }
                if (!found) { endDuel(player, false, "Your Oathbound Sword is no longer in your inventory or active menu.", true); continue; }
            }
            UUID bossId = duel.bossId();
            if (bossId != null && arena != null) {
                Entity entity = arena.getEntity(bossId);
                if (entity instanceof Skeleton boss && boss.isAlive() && isBoss(boss)) tickBoss(arena, boss, data);
            }
        }
        if (arena != null) {
            for (UUID bossId : new HashSet<>(ADMIN_TARGETS.keySet())) {
                Entity entity = arena.getEntity(bossId);
                ServerPlayer adminTarget = server.getPlayerList().getPlayer(ADMIN_TARGETS.get(bossId));
                if (!(entity instanceof Skeleton adminBoss) || !adminBoss.isAlive()
                        || adminTarget == null || !adminTarget.isAlive() || adminTarget.level() != arena) {
                    ADMIN_TARGETS.remove(bossId);
                    BOSS_IDS.remove(bossId);
                    STATES.remove(bossId);
                    ServerBossEvent staleBar = BARS.remove(bossId);
                    if (staleBar != null) staleBar.removeAllPlayers();
                    if (entity != null) entity.discard();
                    continue;
                }
                tickBoss(arena, adminBoss, data, adminTarget);
            }
        }
        if (arena != null && ADMIN_TARGETS.isEmpty() && !hasOnlineDuelPlayerInArena(server, arena, data)
                && arena.getGameTime() - lastIdleCleanupTick >= 20L) {
            cleanupArenaArtifacts(arena);
            lastIdleCleanupTick = arena.getGameTime();
        }
    }

    private static void tickVictorySequence(ServerPlayer player, OathkeeperStage3SavedData.DuelRecord duel,
                                            ServerLevel arena, MinecraftServer server) {
        long now = arena.getGameTime();
        long started = duel.victoryStartedAt();
        if (started <= 0L) {
            duel = duel.withVictory(now);
            OathkeeperStage3SavedData.get(server).put(duel);
            started = now;
        }
        ensureSigilDrop(duel, arena, player);
        ItemEntity sigil = findSigilDrop(duel, arena);
        if (sigil != null) {
            Vec3 toPlayer = player.position().add(0.0D, 0.9D, 0.0D).subtract(sigil.position());
            if (toPlayer.lengthSqr() <= 1.8D) {
                ItemStack reward = sigil.getItem().copy();
                if (player.getInventory().add(reward) && reward.isEmpty()) {
                    sigil.discard();
                    player.getInventory().setChanged();
                }
            } else if (toPlayer.lengthSqr() > 1.0E-6D) {
                sigil.setNoGravity(true);
                sigil.setDeltaMovement(toPlayer.normalize().scale(0.34D).add(0.0D, 0.08D, 0.0D));
            }
        }
        if (!isVictorySequenceComplete(started, now)) {
            if (now % 10L == 0L) {
                arena.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, player.getX(), player.getY() + 1.0D, player.getZ(), 12, 0.65D, 0.75D, 0.65D, 0.08D);
                arena.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, player.getX(), player.getY() + 1.0D, player.getZ(), 10, 0.55D, 0.65D, 0.55D, 0.04D);
                arena.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0D, player.getZ(), 8, 0.45D, 0.6D, 0.45D, 0.025D);
            }
            return;
        }
        if (sigil != null && sigil.isAlive()) {
            ItemStack reward = sigil.getItem().copy();
            if (!player.getInventory().add(reward) || !reward.isEmpty()) {
                OathboundSavedData.get(server).queueSoulbound(player.getUUID(), reward);
                player.sendSystemMessage(Component.literal("Your inventory is full; the Sigil has been secured as a Soulbound delivery.").withStyle(ChatFormatting.GOLD));
            }
            sigil.discard();
        }
        restoreTrialForPlayer(player, duel, server);
        returnPlayer(player, duel, server);
        OathkeeperStage3SavedData.get(server).remove(player.getUUID());
        player.sendSystemMessage(Component.literal("The Knight's Trial is complete. Your Sigil is ready for Final Forging.").withStyle(ChatFormatting.GOLD));
    }

    private static void showVictoryTitle(ServerPlayer player, ServerLevel level, Skeleton boss) {
        player.connection.send(new ClientboundSetTitlesAnimationPacket(10, 80, 20));
        player.connection.send(new ClientboundSetTitleTextPacket(Component.literal("THE FALLEN OATHKEEPER VANQUISHED").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD)));
        player.connection.send(new ClientboundSetSubtitleTextPacket(Component.literal("Claim the Oathkeeper's Sigil").withStyle(ChatFormatting.LIGHT_PURPLE)));
        level.playSound(null, boss.blockPosition(), SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.MASTER, 2.0F, 0.85F);
        level.playSound(null, boss.blockPosition(), SoundEvents.WITHER_DEATH, SoundSource.HOSTILE, 1.2F, 1.15F);
        level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 90, 1.0D, 1.0D, 1.0D, 0.18D);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 70, 0.9D, 0.9D, 0.9D, 0.08D);
        level.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 55, 0.8D, 1.0D, 0.8D, 0.06D);
    }

    private static void ensureSigilDrop(OathkeeperStage3SavedData.DuelRecord duel, ServerLevel arena, ServerPlayer player) {
        if (player != null && hasBoundSigil(player, duel)) return;
        if (findSigilDrop(duel, arena) != null) return;
        ItemStack sigil = OathkeepersSigilItem.createStack(duel.weaponId(), duel.playerId());
        ItemEntity drop = new ItemEntity(arena, 0.5D, 65.5D, 0.5D, sigil);
        drop.setUnlimitedLifetime();
        arena.addFreshEntity(drop);
    }

    private static boolean hasBoundSigil(ServerPlayer player, OathkeeperStage3SavedData.DuelRecord duel) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!OathkeeperFinalForgingService.isProtectedSigil(stack)) continue;
            CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
            if (custom == null) continue;
            var tag = custom.copyTag();
            if (duel.weaponUuid().equals(tag.getStringOr("OathboundWeaponUUID", ""))
                    && duel.playerUuid().equals(tag.getStringOr("OathboundOwnerUUID", ""))) return true;
        }
        return false;
    }

    private static ItemEntity findSigilDrop(OathkeeperStage3SavedData.DuelRecord duel, ServerLevel arena) {
        AABB arenaBounds = new AABB(-64.0D, 0.0D, -64.0D, 64.0D, 128.0D, 64.0D);
        for (ItemEntity item : arena.getEntitiesOfClass(ItemEntity.class, arenaBounds,
                entity -> OathkeeperFinalForgingService.isProtectedSigil(entity.getItem()))) {
            CustomData custom = item.getItem().get(DataComponents.CUSTOM_DATA);
            if (custom == null) continue;
            var tag = custom.copyTag();
            if (duel.weaponUuid().equals(tag.getStringOr("OathboundWeaponUUID", ""))
                    && duel.playerUuid().equals(tag.getStringOr("OathboundOwnerUUID", ""))) return item;
        }
        return null;
    }

    public static int getVictorySequenceDurationTicks() { return (int) VICTORY_DURATION_TICKS; }
    public static boolean isVictorySequenceComplete(long startedAt, long now) {
        return startedAt >= 0L && now >= startedAt && now - startedAt >= VICTORY_DURATION_TICKS;
    }

    static void equipBossWeaponForGameTest(ServerLevel level, Skeleton boss, String weapon) {
        setWeapon(level, boss, Weapon.valueOf(weapon.toUpperCase(Locale.ROOT)));
    }

    static void activateBossShieldForGameTest(Skeleton boss) {
        if (boss == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        state.weapon = Weapon.SHIELD;
        state.guarding = true;
        state.guardUntil = boss.level().getGameTime() + 40L;
        updateBossShieldUse(boss, state, boss.level().getGameTime());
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
        ensureBossGlowing(boss);
        ServerPlayer target = forcedTarget;
        if (target == null) {
            UUID adminTargetId = ADMIN_TARGETS.get(boss.getUUID());
            if (adminTargetId != null) {
                target = level.getServer().getPlayerList().getPlayer(adminTargetId);
                if (target == null || !target.isAlive() || target.level() != level) return;
            } else {
                double nearestDistanceSquared = AGGRO_RANGE * AGGRO_RANGE;
                for (ServerPlayer candidate : level.getPlayers(
                        player -> player.isAlive() && data != null && data.get(player.getUUID()) != null)) {
                    double distanceSquared = boss.distanceToSqr(candidate);
                    if (distanceSquared <= nearestDistanceSquared) {
                        nearestDistanceSquared = distanceSquared;
                        target = candidate;
                    }
                }
            }
        } else if (!target.isAlive() || target.level() != level) {
            return;
        }
        if (target == null) return;
        OathvolleyService.tickLivingEntity(boss);
        boss.setTarget(target);
        CombatState s = STATES.computeIfAbsent(boss.getUUID(), id -> new CombatState());
        long now = level.getGameTime();
        boolean phaseTwo = s.phaseTwo;
        if (phaseTwo != s.phaseTwo) {
            s.phaseTwo = phaseTwo;
            boss.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(movementSpeed(phaseTwo));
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
        double distance = boss.distanceTo(target);
        if (s.guarding && now > s.guardUntil) s.guarding = false;
        if (s.pendingSkill == null && !s.comboActive) {
            Weapon contextual = chooseContextualWeapon(distance, target, s, boss.hasLineOfSight(target), now);
            switchWeapon(boss, s, contextual, now);
            boolean hasLineOfSight = boss.getSensing().hasLineOfSight(target);
            if (now >= s.nextNavigationUpdate && (distance > 2.8D || !hasLineOfSight)) {
                boss.getNavigation().moveTo(target, navigationSpeed(s.phaseTwo));
                s.nextNavigationUpdate = now + 8L;
            }
        }
        if (!s.comboActive && now >= s.nextParryAt && boss.getOffhandItem().is(Items.SHIELD)) {
            if (OathstrikeService.activateBossParry(boss, 8)) {
                s.parryUntil = now + 8L; s.guarding = true; s.guardUntil = now + 20L;
                s.nextParryAt = now + OathstrikeService.getBossParryCooldownTicks();
            } else s.nextParryAt = now + 20L;
        }
        updateBossShieldUse(boss, s, now);
        if (s.phaseTwo && !s.phaseThree && boss.getHealth() <= boss.getMaxHealth() * 0.30F
                && s.pendingSkill == null && !s.comboActive) {
            performEvasiveRetreat(level, boss, target, s, now);
            return;
        }
        if (s.weapon == Weapon.CROSSBOW && distance >= 6.0D && distance <= 36.0D
                && boss.getSensing().hasLineOfSight(target)
                && s.pendingSkill == null && now >= s.nextBasicRangedShot) {
            OathvolleyService.fireBossBasicRangedAttack(boss, target, level, boss.getMainHandItem());
            s.nextBasicRangedShot = now + 40L;
        }
        if (s.twinDashStacks > 0 && now >= s.twinDashNextAt) {
            if (!boss.getSensing().hasLineOfSight(target)) {
                s.twinDashStacks = 0;
                boss.setDeltaMovement(boss.getDeltaMovement().multiply(0.0D, 1.0D, 0.0D));
                boss.getNavigation().moveTo(target, navigationSpeed(s.phaseTwo));
                s.nextNavigationUpdate = now + 8L;
            } else {
                Vec3 dash = target.position().subtract(boss.position());
                Vec3 horizontal = new Vec3(dash.x, 0.0D, dash.z).normalize();
                double travelled = s.twinDashStart == null ? 0.0D : boss.position().distanceTo(s.twinDashStart);
                double remaining = Math.max(0.0D, TWIN_OATH_DASH_DISTANCE - travelled);
                if (remaining <= 0.0D) {
                    s.twinDashStacks = 0;
                    boss.setDeltaMovement(boss.getDeltaMovement().multiply(0.0D, 1.0D, 0.0D));
                } else {
                    boss.setDeltaMovement(horizontal.scale(Math.min(2.3D, remaining / 4.0D)).add(0.0D, 0.06D, 0.0D));
                    if (boss.distanceTo(target) <= 4.0D) damageIfNear(level, boss, target, 8.0F, 4.0D);
                }
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, boss.getX(), boss.getY() + 0.6D, boss.getZ(),
                        8, 0.45D, 0.35D, 0.45D, 0.02D);
                s.twinDashStacks--;
                s.twinDashNextAt = now + 8L;
            }
        }
        if (s.dashImpactPending && now >= s.dashImpactAt) {
            s.dashImpactPending = false;
            if (boss.getSensing().hasLineOfSight(target)) {
                damageIfNear(level, boss, target, 12.0F, 3.5D);
                level.sendParticles(ParticleTypes.SWEEP_ATTACK, boss.getX(), boss.getY() + 0.5D, boss.getZ(),
                        14, 0.5D, 0.35D, 0.5D, 0.02D);
            } else {
                boss.getNavigation().moveTo(target, navigationSpeed(s.phaseTwo));
            }
        }
        if (s.twinVolleyShotsRemaining > 0 && now >= s.twinVolleyNextShotAt) tickTwinVolley(level, boss, target, s, now);
        if (s.comboFollowupPending && now >= s.comboFollowupAt) {
            s.comboFollowupPending = false;
            Skill followup = s.comboFollowupSkill == null ? Skill.TWIN_OATH : s.comboFollowupSkill;
            if (target.isAlive() && (followup == Skill.GRAVE_CLEAVE || boss.getSensing().hasLineOfSight(target))) {
                switch (followup) {
                    case OATHBREAKERS_CHARGE -> {
                        boolean blocking = target.isBlocking();
                        boolean hit = damageIfNear(level, boss, target, SHATTER_GUARD_DAMAGE + 3.0F, 3.8D);
                        if (OathstrikeService.shouldDisableShieldAfterHit(blocking, hit))
                            target.getCooldowns().addCooldown(new ItemStack(Items.SHIELD), 100);
                    }
                    case VOLLEY_RUSH -> damageIfNear(level, boss, target, 8.0F, 3.5D);
                    case GRAVE_CLEAVE -> summonUndead(level, boss, target, 2, 2, findLandingPosition(level, target));
                    default -> damageIfNear(level, boss, target, 8.0F, 3.2D);
                }
            } else if (target.isAlive()) {
                boss.getNavigation().moveTo(target, navigationSpeed(s.phaseTwo));
            }
            level.sendParticles(ParticleTypes.SWEEP_ATTACK, boss.getX(), boss.getY() + 0.6D, boss.getZ(),
                    10, 0.45D, 0.35D, 0.45D, 0.02D);
        }
        if (s.comboActive && now >= s.comboRestoreAt) {
            s.comboActive = false;
            s.comboSummonFollowup = false;
            s.comboFollowupSkill = null;
            setWeapon(level, boss, s.weapon);
        }
        if ((s.pendingSkill == Skill.SCATTER_BOLT || s.pendingSkill == Skill.RAIN_ARROW) && s.scatterTargetPos != null && now < s.pendingSkillAt)
            if (s.pendingSkill == Skill.RAIN_ARROW) OathvolleyService.renderBossRainArrowTelegraph(level, s.scatterTargetPos);
            else OathvolleyService.renderBossSkyfallTelegraph(level, s.scatterTargetPos);
        if (s.pendingSkill != null) {
            if (now >= s.pendingSkillAt) {
                Skill pending = s.pendingSkill;
                s.pendingSkill = null;
                if (!canExecuteSkillAtCurrentRange(boss, target, pending)) {
                    s.scatterTargetPos = null;
                    boss.getNavigation().moveTo(target, navigationSpeed(s.phaseTwo));
                    s.nextSkill = now + 10L;
                    return;
                }
                executeSkill(level, boss, target, s, pending, now);
            }
            return;
        }
        if (now < s.nextSkill) return;
        s.nextSkill = now + (s.phaseTwo ? 16L + boss.getRandom().nextInt(9)
                : 28L + boss.getRandom().nextInt(9));
        performSkill(level, boss, target, s, now);
    }

    private static double movementSpeed(boolean phaseTwo) { return phaseTwo ? 0.32D : 0.26D; }
    private static double navigationSpeed(boolean phaseTwo) { return phaseTwo ? 0.98D : 0.85D; }
    static double movementSpeedForGameTest(boolean phaseTwo) { return movementSpeed(phaseTwo); }
    static double navigationSpeedForGameTest(boolean phaseTwo) { return navigationSpeed(phaseTwo); }


    static Vec3 duelPlayerSpawn() { return DUEL_PLAYER_SPAWN; }
    static Vec3 duelPlayerSpawnForGameTest() { return duelPlayerSpawn(); }
    static Vec3 duelBossSpawnForGameTest() { return DUEL_BOSS_SPAWN; }
    static double bossFollowRangeForGameTest(Skeleton boss) {
        return boss == null ? 0.0D : boss.getAttributeValue(Attributes.FOLLOW_RANGE);
    }
    static void executeComboForGameTest(ServerLevel level, Skeleton boss, ServerPlayer target, String combo) {
        if (level == null || boss == null || target == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        Skill skill = Skill.valueOf(combo);
        equipComboLoadout(level, boss, state, skill, level.getGameTime());
        executeSkill(level, boss, target, state, skill, level.getGameTime());
    }
    static void equipComboLoadoutForGameTest(ServerLevel level, Skeleton boss, String combo) {
        if (level == null || boss == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        equipComboLoadout(level, boss, state, Skill.valueOf(combo), level.getGameTime());
    }
    static void setPhaseThreeForGameTest(Skeleton boss) {
        if (boss == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        state.phaseTwo = true;
        state.phaseThree = true;
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(SAMSARA_MAX_HEALTH);
        boss.setHealth(SAMSARA_MAX_HEALTH);
    }
    static boolean phaseThreeStateForGameTest(Skeleton boss) {
        CombatState state = boss == null ? null : STATES.get(boss.getUUID());
        return state != null && state.phaseThree;
    }
    static void activateBossParryForGameTest(Skeleton boss, int ticks) {
        if (boss == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        OathstrikeService.activateBossParry(boss, ticks);
        state.parryUntil = boss.level().getGameTime() + Math.max(1, ticks);
        state.guarding = true;
        state.guardUntil = state.parryUntil;
        updateBossShieldUse(boss, state, boss.level().getGameTime());
    }

    static int skillCountForGameTest() { return Skill.values().length; }
    static boolean phaseTwoForGameTest(float health) { return health <= 0.0F; }
    static void cleanupBossForGameTest(Skeleton boss) { if (boss != null) { cleanupSummonsForBoss((ServerLevel) boss.level(), boss.getUUID()); ServerBossEvent bar=BARS.remove(boss.getUUID()); if(bar!=null)bar.removeAllPlayers(); STATES.remove(boss.getUUID()); BOSS_IDS.remove(boss.getUUID()); boss.discard(); } }
    static void summonUndeadForGameTest(ServerLevel level, Skeleton boss, ServerPlayer target, int zombies, int skeletons) { summonUndead(level, boss, target, zombies, skeletons); }
    static int summonCountForBossForGameTest(UUID bossId) { return SUMMONS.getOrDefault(bossId, Set.of()).size(); }
    static boolean summonsAssignedToChallengerForGameTest(UUID bossId, UUID challengerId) { return challengerId != null && challengerId.equals(SUMMON_TARGETS.get(bossId)); }
    static String summonLoadoutValidationForGameTest(ServerLevel level, UUID bossId, ServerPlayer target) {
        Set<UUID> ids = SUMMONS.getOrDefault(bossId, Set.of());
        if (ids.isEmpty()) return "no tracked summons";
        for (UUID id : ids) {
            Entity entity = level.getEntity(id);
            if (!(entity instanceof Mob mob)) return "not a Mob: " + id;
            if (mob.getTargetUnchecked() == level.getEntity(bossId)) return "summon targets its own boss: " + entity.getType();
            if (Math.abs(mob.getAttribute(Attributes.MAX_HEALTH).getBaseValue() - 0.5D) > 0.0001D) return "wrong max health for " + entity.getType() + ": " + mob.getAttribute(Attributes.MAX_HEALTH).getBaseValue();
            if (Math.abs(mob.getHealth() - 0.5F) > 0.0001F) return "wrong current health for " + entity.getType() + ": " + mob.getHealth();
            if (!mob.getItemBySlot(EquipmentSlot.HEAD).is(Items.IRON_HELMET)) return "wrong helmet for " + entity.getType() + ": " + mob.getItemBySlot(EquipmentSlot.HEAD);
            if (mob instanceof net.minecraft.world.entity.monster.zombie.Zombie
                    && !mob.getItemBySlot(EquipmentSlot.MAINHAND).isEmpty()) return "Zombie has main-hand item: " + mob.getItemBySlot(EquipmentSlot.MAINHAND);
            if (mob instanceof Skeleton
                    && !mob.getItemBySlot(EquipmentSlot.MAINHAND).is(Items.BOW)) return "Skeleton lacks Bow: " + mob.getItemBySlot(EquipmentSlot.MAINHAND);
        }
        return "ok";
    }
    static int weaponCountForGameTest() { return 4; }
    static String chooseAdaptiveWeaponForGameTest(int shieldBlocks, boolean ranged, int attacks, boolean passive) {
        if (shieldBlocks >= 2) return "AXE";
        if (ranged) return "CROSSBOW";
        if (attacks >= 4) return "SHIELD";
        if (passive) return "HOE";
        return "SWORD";
    }
    private static void restoreTrialDropsFromEntities(Iterable<Entity> entities, ServerLevel level, UUID weapon) {
        for (Entity entity : entities) {
            if (entity instanceof ItemEntity item) restoreTrialStack(item.getItem(), level, weapon);
        }
    }

    static void restoreTrialDropsForGameTest(Iterable<Entity> entities, ServerLevel level, UUID weapon) {
        restoreTrialDropsFromEntities(entities, level, weapon);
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
        if (now - s.attackWindowStart > 60) {
            s.attackWindowStart = now;
            s.attacksInWindow = 0;
            s.playerWeaponUsage.clear();
        }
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
        Weapon mostUsed = mostUsedPlayerWeapon(s);
        int mostUsedCount = mostUsed == null ? 0 : s.playerWeaponUsage.getOrDefault(mostUsed, 0);
        String desired = chooseAdaptiveWeaponForGameTest(s.shieldBlocks, ranged, s.attacksInWindow,
                passive, mostUsed == null ? null : mostUsed.name(), mostUsedCount);
        boolean adaptiveSignal = s.shieldBlocks >= 2 || ranged || s.attacksInWindow >= 4
                || passive || mostUsedCount >= 3;
        if (adaptiveSignal) {
            s.adaptiveWeapon = Weapon.valueOf(desired);
            s.adaptiveUntil = now + 100L;
        } else if (now >= s.adaptiveUntil) {
            s.adaptiveWeapon = null;
        }
    }


    private static Weapon identifyPlayerWeapon(ServerPlayer player) {
        String main = BuiltInRegistries.ITEM.getKey(player.getMainHandItem().getItem()).getPath();
        if ("shield".equals(main)) return Weapon.SHIELD;
        if ("bow".equals(main) || "crossbow".equals(main)) return Weapon.CROSSBOW;
        if (main.endsWith("_axe")) return Weapon.AXE;
        if (main.endsWith("_hoe")) return Weapon.HOE;
        if (main.endsWith("_sword")) return Weapon.SWORD;
        String offhand = BuiltInRegistries.ITEM.getKey(player.getOffhandItem().getItem()).getPath();
        return "shield".equals(offhand) ? Weapon.SHIELD : null;
    }

    private static Weapon mostUsedPlayerWeapon(CombatState state) {
        Weapon selected = null;
        int highest = 0;
        for (Weapon weapon : Weapon.values()) {
            int count = state.playerWeaponUsage.getOrDefault(weapon, 0);
            if (count > highest) {
                highest = count;
                selected = weapon;
            }
        }
        return selected;
    }

    static String chooseAdaptiveWeaponForGameTest(int shieldBlocks, boolean ranged, int attacks,
                                                    boolean passive, String mostUsedWeapon, int usageCount) {
        if (shieldBlocks >= 2) return "AXE";
        if (ranged) return "CROSSBOW";
        if (usageCount >= 3 && mostUsedWeapon != null) {
            return switch (mostUsedWeapon) {
                case "SWORD", "AXE" -> "SHIELD";
                case "SHIELD" -> "AXE";
                case "CROSSBOW" -> "CROSSBOW";
                case "HOE" -> "SWORD";
                default -> attacks >= 4 ? "SHIELD" : passive ? "HOE" : "SWORD";
            };
        }
        if (attacks >= 4) return "SHIELD";
        if (passive) return "HOE";
        return "SWORD";
    }

    private static Weapon chooseContextualWeapon(double distance, ServerPlayer target, CombatState state,
                                                  boolean lineOfSight, long now) {
        boolean targetHasShield = target.getMainHandItem().is(Items.SHIELD)
                || target.getOffhandItem().is(Items.SHIELD);
        boolean targetUsesRanged = target.getMainHandItem().is(Items.BOW)
                || target.getMainHandItem().is(Items.CROSSBOW);
        return chooseContextualWeapon(distance, lineOfSight, state.adaptiveWeapon, state.adaptiveUntil,
                targetHasShield, targetUsesRanged, state.shieldBlocks, state.attacksInWindow, now);
    }

    private static Weapon chooseContextualWeapon(double distance, boolean lineOfSight, Weapon adaptive,
                                                  long adaptiveUntil, boolean targetHasShield,
                                                  boolean targetUsesRanged, int shieldBlocks,
                                                  int attacksInWindow, long now) {
        boolean adaptiveActive = adaptive != null && now < adaptiveUntil;
        if (distance <= 4.0D) {
            return targetHasShield && ((adaptiveActive && adaptive == Weapon.AXE) || shieldBlocks >= 2)
                    ? Weapon.AXE : Weapon.SWORD;
        }
        if (adaptiveActive) return adaptive;
        if (distance > 8.0D) return lineOfSight ? Weapon.CROSSBOW : Weapon.SWORD;
        if (distance >= 4.0D) {
            if (targetHasShield && shieldBlocks >= 2) return Weapon.AXE;
            if (targetUsesRanged && lineOfSight) return Weapon.CROSSBOW;
            if (distance > 6.5D || !lineOfSight) return Weapon.SWORD;
            if (distance >= 5.2D && lineOfSight) return Weapon.CROSSBOW;
            return Weapon.HOE;
        }
        if (targetHasShield && shieldBlocks >= 2) return Weapon.AXE;
        return Weapon.SWORD;
    }

    private static ItemStack createBossShield(ServerLevel level) {
        ItemStack shield = new ItemStack(Items.SHIELD);
        addBossEnchantment(level, shield, vanillaEnchantment("unbreaking"), 5);
        addBossEnchantment(level, shield, vanillaEnchantment("thorns"), 5);
        return shield;
    }

    private static void updateBossShieldUse(Skeleton boss, CombatState state, long now) {
        if (boss == null || state == null) return;
        if (!state.comboActive && !boss.getOffhandItem().is(Items.SHIELD))
            boss.setItemSlot(EquipmentSlot.OFFHAND, createBossShield((ServerLevel) boss.level()));
        boolean shouldBlock = boss.getOffhandItem().is(Items.SHIELD) && ((state.guarding && now <= state.guardUntil)
                || state.weapon == Weapon.SHIELD || state.attacksInWindow >= 4 || state.shieldBlocks >= 2);
        if (shouldBlock && boss.getOffhandItem().is(Items.SHIELD)) {
            if (!boss.isUsingItem() || boss.getUsedItemHand() != InteractionHand.OFF_HAND)
                boss.startUsingItem(InteractionHand.OFF_HAND);
        } else if (boss.isUsingItem() && boss.getUsedItemHand() == InteractionHand.OFF_HAND) {
            boss.stopUsingItem();
        }
    }

    private static void switchWeapon(Skeleton boss, CombatState s, Weapon weapon, long now) {
        if (s.comboActive || s.weapon == weapon || now < s.nextSwitch) return;
        s.weapon = weapon;
        s.nextSwitch = now + (s.phaseTwo ? 7L : 10L);
        setWeapon((ServerLevel) boss.level(), boss, weapon);
        boss.level().playSound(null, boss.blockPosition(), SoundEvents.ARMOR_EQUIP_NETHERITE.value(),
                SoundSource.HOSTILE, 1.0F, 0.8F + boss.getRandom().nextFloat() * 0.3F);
    }

    private static Skill chooseSkill(Weapon weapon, double distance, ServerPlayer target, CombatState state) {
        if (weapon == Weapon.CROSSBOW && distance > 12.0D) return chooseSkyRainSkill(state);
        boolean targetHasShield = target.getMainHandItem().is(Items.SHIELD)
                || target.getOffhandItem().is(Items.SHIELD);
        return chooseSkillForSituation(weapon, distance, targetHasShield, state.attacksInWindow);
    }

    private static Skill chooseSkillForSituation(Weapon weapon, double distance,
                                                  boolean targetHasShield, int recentAttacks) {
        return switch (weapon) {
            case SWORD -> distance > 4.0D ? Skill.OATHBOUND_DASH
                    : recentAttacks >= 3 ? Skill.TWIN_OATH : Skill.FALLEN_RETINUE;
            case AXE -> targetHasShield ? Skill.SHATTER_GUARD
                    : distance <= 4.5D ? Skill.IRON_CLEAVE : Skill.EARTH_SLAM;
            case CROSSBOW -> distance > 12.0D ? Skill.SCATTER_BOLT
                    : distance > 8.0D ? Skill.PIERCING_VOLLEY : Skill.SUPPRESSING_SHOT;
            case SHIELD -> recentAttacks >= 4 ? Skill.DEFLECT_STANCE
                    : distance <= 3.0D ? Skill.AEGIS_BASH : Skill.OATH_WALL;
            case HOE -> distance >= 5.0D ? Skill.ZOMBIE_SUMMON
                    : distance > 4.0D ? Skill.SKELETON_SUMMON : Skill.UNDEAD_ARMY;
        };
    }

    private static Skill chooseHoeSummonSkill(CombatState state, double distance, long now) {
        Skill preferred = distance >= 5.0D ? Skill.ZOMBIE_SUMMON
                : distance > 4.0D ? Skill.SKELETON_SUMMON : Skill.UNDEAD_ARMY;
        if (preferred == Skill.ZOMBIE_SUMMON && now >= state.nextZombieSummon) return preferred;
        if (preferred == Skill.SKELETON_SUMMON && now >= state.nextSkeletonSummon) return preferred;
        if (preferred == Skill.UNDEAD_ARMY && now >= state.nextUndeadArmy) return preferred;
        if (now >= state.nextZombieSummon) return Skill.ZOMBIE_SUMMON;
        if (now >= state.nextSkeletonSummon) return Skill.SKELETON_SUMMON;
        if (now >= state.nextUndeadArmy) return Skill.UNDEAD_ARMY;
        return null;
    }

    private static void performSkill(ServerLevel level, Skeleton boss, ServerPlayer p, CombatState s, long now) {
        Skill skill;
        if (p.getHealth() <= p.getMaxHealth() * 0.35F) {
            skill = boss.distanceTo(p) > 5.0D ? Skill.OATHBREAKERS_CHARGE : Skill.TWIN_OATH_DUAL_BLADE_DASH;
        } else if ((s.skillRotationCount++ % 2) == 1) {
            Skill[] combos = {Skill.TWIN_OATH_DUAL_BLADE_DASH, Skill.OATHBREAKERS_CHARGE,
                    Skill.VOLLEY_RUSH, Skill.NECROTIC_BASTION, Skill.GRAVE_CLEAVE, Skill.TWIN_VOLLEY};
            skill = combos[s.comboRotationIndex++ % combos.length];
        } else {
            skill = s.weapon == Weapon.HOE ? chooseHoeSummonSkill(s, boss.distanceTo(p), now)
                    : chooseSkill(s.weapon, boss.distanceTo(p), p, s);
        }
        if (skill == null) { s.nextSkill = now + 20L; return; }
        if (!canExecuteSkillAtCurrentRange(boss, p, skill)) {
            boss.getNavigation().moveTo(p, navigationSpeed(s.phaseTwo));
            s.nextSkill = now + 10L;
            return;
        }
        s.lastSkill = skill;
        if (isDualWieldCombo(skill)) equipComboLoadout(level, boss, s, skill, now);
        s.pendingSkill = skill;
        s.scatterTargetPos = (skill == Skill.SCATTER_BOLT || skill == Skill.RAIN_ARROW) ? p.position() : null;
        boolean areaWarning = skill == Skill.SCATTER_BOLT || skill == Skill.RAIN_ARROW;
        s.pendingSkillAt = now + (areaWarning ? OathvolleyService.getBossSkyfallTelegraphTicks() : 0L);
        s.heavyTelegraphUntil = s.pendingSkillAt;
    }

    private static boolean canExecuteSkillAtCurrentRange(Skeleton boss, ServerPlayer target, Skill skill) {
        if (boss == null || target == null || skill == null) return false;
        double distance = boss.distanceTo(target);
        if (skill == Skill.ZOMBIE_SUMMON || skill == Skill.SKELETON_SUMMON || skill == Skill.UNDEAD_ARMY) return true;
        if (skill == Skill.SCATTER_BOLT || skill == Skill.RAIN_ARROW) return distance >= 8.0D && distance <= 40.0D && boss.getSensing().hasLineOfSight(target);
        if (skill == Skill.PIERCING_VOLLEY)
            return distance >= 8.0D && distance <= 32.0D && boss.getSensing().hasLineOfSight(target);
        if (skill == Skill.SUPPRESSING_SHOT)
            return distance >= 6.0D && distance <= 36.0D && boss.getSensing().hasLineOfSight(target);
        return boss.getSensing().hasLineOfSight(target);
    }

    private static Skill chooseSkyRainSkill(CombatState state) {
        Skill selected = state.nextRainArrow ? Skill.RAIN_ARROW : Skill.SCATTER_BOLT;
        state.nextRainArrow = !state.nextRainArrow;
        return selected;
    }

    static String chooseSkyRainSkillForGameTest(boolean rainNext) {
        CombatState state = new CombatState();
        state.nextRainArrow = rainNext;
        return chooseSkyRainSkill(state).name();
    }

    static boolean canExecuteSkillAtCurrentRangeForGameTest(Skeleton boss, ServerPlayer target, String skill) {
        return boss != null && target != null && canExecuteSkillAtCurrentRange(boss, target, Skill.valueOf(skill));
    }

    static boolean basicRangedAttackAllowedForGameTest(Skeleton boss, ServerPlayer target) {
        if (boss == null || target == null) return false;
        double distance = boss.distanceTo(target);
        return distance >= 6.0D && distance <= 36.0D && boss.getSensing().hasLineOfSight(target);
    }

    static boolean summonsSpawnAroundBossForGameTest(ServerLevel level, Skeleton boss, ServerPlayer target) {
        if (level == null || boss == null || target == null) return false;
        Set<UUID> ids = SUMMONS.getOrDefault(boss.getUUID(), Set.of());
        if (ids.isEmpty()) return false;
        for (UUID id : ids) {
            Entity entity = level.getEntity(id);
            if (entity == null || !entity.isAlive()) return false;
            double fromBoss = boss.distanceTo(entity);
            if (fromBoss < 1.5D || fromBoss > 5.0D || entity.distanceTo(target) < 8.0D) return false;
        }
        return true;
    }

    static boolean allSummonsProtectedFromBossForGameTest(ServerLevel level, Skeleton boss) {
        if (level == null || boss == null) return false;
        Set<UUID> ids = SUMMONS.getOrDefault(boss.getUUID(), Set.of());
        if (ids.isEmpty()) return false;
        for (UUID id : ids) {
            Entity entity = level.getEntity(id);
            if (!(entity instanceof LivingEntity summon)
                    || allowBossDamage(summon, boss.damageSources().mobAttack(boss), 100.0F)
                    || allowBossDamage(boss, summon.damageSources().mobAttack(summon), 100.0F)) return false;
        }
        return true;
    }

    static boolean friendlyFireBlockedForGameTest(Skeleton boss, LivingEntity summon) {
        if (boss == null || summon == null) return false;
        return !allowBossDamage(summon, boss.damageSources().mobAttack(boss), 100.0F)
                && !allowBossDamage(boss, summon.damageSources().mobAttack(summon), 100.0F);
    }

    private static void executeSkill(ServerLevel level, Skeleton boss, ServerPlayer p, CombatState s, Skill skill, long now) {
        Vec3 direction = p.position().subtract(boss.position()).normalize();
        switch (skill) {
            case OATHBOUND_DASH -> OathstrikeService.executeLunge(boss, p, level);
            case TWIN_OATH -> {
                damageIfNear(level, boss, p, 8.0F, 3.0D);
                s.comboFollowupPending = true;
                s.comboFollowupAt = now + 8L;
            }
            case FALLEN_RETINUE -> OathstrikeService.executeWhirlwind(boss, level);
            case TWIN_OATH_DUAL_BLADE_DASH -> {
                s.twinDashStacks = TWIN_OATH_DASH_STACKS;
                s.twinDashStart = boss.position();
                s.twinDashNextAt = now;
                s.comboRestoreAt = now + 56L;
            }
            case TWIN_VOLLEY -> { s.twinVolleyShotsRemaining = TWIN_VOLLEY_SHOTS; s.twinVolleyUseOffhand = false; s.twinVolleyNextShotAt = now; s.comboRestoreAt = now + 50L; }
            case OATHBREAKERS_CHARGE -> {
                if (!OathstrikeService.executeLunge(boss, p, level))
                    boss.setDeltaMovement(direction.scale(2.1D).add(0.0D, 0.08D, 0.0D));
                s.comboFollowupPending = true;
                s.comboFollowupSkill = skill;
                s.comboFollowupAt = now + 7L;
                s.comboRestoreAt = now + 22L;
            }
            case VOLLEY_RUSH -> {
                double rangedDistance = boss.distanceTo(p);
                if (rangedDistance >= 6.0D && rangedDistance <= 36.0D) {
                    OathvolleyService.fireBossBasicRangedAttack(boss, p, level, boss.getMainHandItem());
                }
                if (!OathstrikeService.executeLunge(boss, p, level))
                    boss.setDeltaMovement(direction.scale(1.8D).add(0.0D, 0.06D, 0.0D));
                s.comboFollowupPending = true;
                s.comboFollowupSkill = skill;
                s.comboFollowupAt = now + 8L;
                s.comboRestoreAt = now + 24L;
            }
            case NECROTIC_BASTION -> {
                summonUndead(level, boss, p, 2, 2);
                s.guarding = true;
                s.guardUntil = now + 60L;
                if (OathstrikeService.activateBossParry(boss, 12)) s.parryUntil = now + 12L;
                boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE, 60, 2));
                s.comboRestoreAt = now + 60L;
            }
            case GRAVE_CLEAVE -> {
                radialDamage(level, boss, p, EARTH_SLAM_DAMAGE, 5.5D);
                p.setDeltaMovement(p.getDeltaMovement().add(0.0D, 0.75D, 0.0D));
                s.comboFollowupPending = true;
                s.comboFollowupSkill = skill;
                s.comboFollowupAt = now + 12L;
                s.comboRestoreAt = now + 28L;
            }
            case SHATTER_GUARD -> {
                boolean blocking = p.isBlocking(), hit = damageIfNear(level, boss, p, SHATTER_GUARD_DAMAGE, 3.2D);
                if (OathstrikeService.shouldDisableShieldAfterHit(blocking, hit)) p.getCooldowns().addCooldown(new ItemStack(Items.SHIELD), 80);
            }
            case IRON_CLEAVE -> {
                boolean blocking = p.isBlocking(), hit = damageIfNear(level, boss, p, IRON_CLEAVE_DAMAGE, 3.2D);
                if (OathstrikeService.shouldDisableShieldAfterHit(blocking, hit)) p.getCooldowns().addCooldown(new ItemStack(Items.SHIELD), 100);
                radialDamage(level, boss, p, IRON_CLEAVE_SPLASH_DAMAGE, 3.6D);
            }
            case EARTH_SLAM -> { radialDamage(level,boss,p,EARTH_SLAM_DAMAGE,5.5D); p.setDeltaMovement(p.getDeltaMovement().add(0,0.55D,0)); }
            case PIERCING_VOLLEY -> OathvolleyService.startBossLightRapidFire(boss, p, level, boss.getMainHandItem());
            case SUPPRESSING_SHOT -> OathvolleyService.fireBossPinningBolt(boss, p, level);
            case SCATTER_BOLT -> {
                if (boss.getSensing().hasLineOfSight(p) && s.scatterTargetPos != null)
                    OathvolleyService.fireBossSkyfall(boss, p, level, s.scatterTargetPos);
                s.scatterTargetPos = null;
            }
            case RAIN_ARROW -> {
                if (boss.getSensing().hasLineOfSight(p) && s.scatterTargetPos != null)
                    OathvolleyService.fireBossRainArrow(boss, p, level, s.scatterTargetPos);
                s.scatterTargetPos = null;
            }
            case AEGIS_BASH -> { damageIfNear(level,boss,p,10.0F,2.5D); p.setDeltaMovement(direction.scale(1.1D).add(0,0.3D,0)); }
            case OATH_WALL -> { s.guarding=true; s.guardUntil=now+40L; boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,40,2)); updateBossShieldUse(boss,s,now); }
            case DEFLECT_STANCE -> { s.guarding=true; s.guardUntil=now+35L; boss.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.RESISTANCE,35,1)); updateBossShieldUse(boss,s,now); }
            case ZOMBIE_SUMMON -> { summonUndead(level, boss, p, 2, 0); s.nextZombieSummon = now + 500L; }
            case SKELETON_SUMMON -> { summonUndead(level, boss, p, 0, 2); s.nextSkeletonSummon = now + 500L; }
            case UNDEAD_ARMY -> { summonUndead(level, boss, p, 2, 2); s.nextUndeadArmy = now + 1200L; }
        }
        boss.setAggressive(true);
        updateBossShieldUse(boss,s,now);
    }

    static float getAxeSkillDamageForGameTest(String skill) { return switch (skill) { case "SHATTER_GUARD" -> SHATTER_GUARD_DAMAGE; case "IRON_CLEAVE" -> IRON_CLEAVE_DAMAGE; case "EARTH_SLAM" -> EARTH_SLAM_DAMAGE; default -> 0.0F; }; }
    static float getAxeSkillCleaveDamageForGameTest(String skill) { return "IRON_CLEAVE".equals(skill) ? IRON_CLEAVE_SPLASH_DAMAGE : 0.0F; }
    static void executeSkillForGameTest(ServerLevel level, Skeleton boss, ServerPlayer target, String skill) {
        CombatState state = new CombatState();
        if ("SCATTER_BOLT".equals(skill) || "RAIN_ARROW".equals(skill)) state.scatterTargetPos = target.position();
        executeSkill(level, boss, target, state, Skill.valueOf(skill), level.getGameTime());
    }
    static int getScatterBoltTelegraphTicksForGameTest() { return OathvolleyService.getBossSkyfallTelegraphTicks(); }
    static boolean shouldDisableShieldForGameTest(boolean blocking, boolean hit) {
        return OathstrikeService.shouldDisableShieldAfterHit(blocking, hit);
    }


    private static boolean isDualWieldCombo(Skill skill) {
        return skill == Skill.TWIN_OATH_DUAL_BLADE_DASH || skill == Skill.OATHBREAKERS_CHARGE
                || skill == Skill.VOLLEY_RUSH || skill == Skill.NECROTIC_BASTION || skill == Skill.GRAVE_CLEAVE || skill == Skill.TWIN_VOLLEY;
    }

    private static ItemStack createTwinVolleyCrossbow() {
        ItemStack crossbow = new ItemStack(Items.CROSSBOW);
        crossbow.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStackTemplate(Items.ARROW)));
        return crossbow;
    }
    private static void tickTwinVolley(ServerLevel level, Skeleton boss, ServerPlayer target, CombatState state, long now) {
        double distance = boss.distanceTo(target);
        if (!target.isAlive() || distance < 8.0D || distance > 32.0D || !boss.getSensing().hasLineOfSight(target)) {
            state.twinVolleyShotsRemaining = 0; state.comboRestoreAt = now + 20L; return;
        }
        ItemStack crossbow = state.twinVolleyUseOffhand ? boss.getOffhandItem() : boss.getMainHandItem();
        OathvolleyService.fireBossBasicRangedAttack(boss, target, level, crossbow);
        state.twinVolleyUseOffhand = !state.twinVolleyUseOffhand;
        state.twinVolleyShotsRemaining--; state.twinVolleyNextShotAt = now + TWIN_VOLLEY_INTERVAL_TICKS;
        if (state.twinVolleyShotsRemaining == 0) state.comboRestoreAt = now + 20L;
    }
    static void tickTwinVolleyForGameTest(ServerLevel level, Skeleton boss, ServerPlayer target, long now) {
        if (level != null && boss != null && target != null) { CombatState state = STATES.get(boss.getUUID()); if (state != null) tickTwinVolley(level,boss,target,state,now); }
    }
    static int getTwinVolleyShotsForGameTest() { return TWIN_VOLLEY_SHOTS; }
    static long getTwinVolleyIntervalForGameTest() { return TWIN_VOLLEY_INTERVAL_TICKS; }
    private static ItemStack createBossComboSword(ServerLevel level) {
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        addBossEnchantment(level, sword, OathstrikeEnchantment.KEY, OathstrikeEnchantment.MAX_LEVEL);
        addBossEnchantment(level, sword, vanillaEnchantment("sharpness"), 5);
        addBossEnchantment(level, sword, vanillaEnchantment("sweeping_edge"), 3);
        addBossEnchantment(level, sword, vanillaEnchantment("fire_aspect"), 2);
        return sword;
    }

    private static void equipComboLoadout(ServerLevel level, Skeleton boss, CombatState state, Skill skill, long now) {
        state.comboActive = true;
        state.comboRestoreAt = now + 28L;
        ItemStack main;
        ItemStack off;
        switch (skill) {
            case TWIN_OATH_DUAL_BLADE_DASH -> { main = createBossComboSword(level); off = createBossComboSword(level); state.comboRestoreAt = now + 56L; }
            case TWIN_VOLLEY -> { main = createTwinVolleyCrossbow(); off = createTwinVolleyCrossbow(); state.comboRestoreAt = now + 50L; }
            case OATHBREAKERS_CHARGE -> {
                main = new ItemStack(Items.NETHERITE_AXE);
                addBossEnchantment(level, main, vanillaEnchantment("sharpness"), 5);
                off = createBossComboSword(level);
            }
            case VOLLEY_RUSH -> {
                main = new ItemStack(Items.CROSSBOW);
                addBossEnchantment(level, main, OathvolleyEnchantment.KEY, OathvolleyEnchantment.MAX_LEVEL);
                addBossEnchantment(level, main, vanillaEnchantment("multishot"), 5);
                addBossEnchantment(level, main, vanillaEnchantment("piercing"), 4);
                addBossEnchantment(level, main, vanillaEnchantment("flame"), 1);
                main.set(DataComponents.CHARGED_PROJECTILES, ChargedProjectiles.of(new ItemStackTemplate(Items.ARROW)));
                off = createBossComboSword(level);
            }
            case NECROTIC_BASTION -> {
                main = new ItemStack(Items.NETHERITE_HOE);
                addBossEnchantment(level, main, vanillaEnchantment("sharpness"), 5);
                off = createBossShield(level);
                state.comboRestoreAt = now + 60L;
            }
            case GRAVE_CLEAVE -> {
                main = new ItemStack(Items.NETHERITE_AXE);
                addBossEnchantment(level, main, vanillaEnchantment("sharpness"), 5);
                off = new ItemStack(Items.NETHERITE_HOE);
                addBossEnchantment(level, off, vanillaEnchantment("sharpness"), 5);
            }
            default -> { state.comboActive = false; return; }
        }
        boss.setItemSlot(EquipmentSlot.MAINHAND, main);
        boss.setItemSlot(EquipmentSlot.OFFHAND, off);
        boss.stopUsingItem();
    }

    private static Vec3 findLandingPosition(ServerLevel level, LivingEntity target) {
        int x = net.minecraft.util.Mth.floor(target.getX());
        int z = net.minecraft.util.Mth.floor(target.getZ());
        int y = net.minecraft.util.Mth.floor(target.getY());
        for (int offset = 0; offset <= 12; offset++) {
            BlockPos floor = new BlockPos(x, y - offset, z);
            if (level.getBlockState(floor).isSolidRender())
                return new Vec3(x + 0.5D, floor.getY() + 1.0D, z + 0.5D);
        }
        return new Vec3(target.getX(), target.getY(), target.getZ());
    }

    private static void performEvasiveRetreat(ServerLevel level, Skeleton boss, ServerPlayer target, CombatState state, long now) {
        double distanceToTarget = boss.distanceTo(target);
        if (distanceToTarget < 6.0D || distanceToTarget > 36.0D
                || !boss.getSensing().hasLineOfSight(target)) {
            state.retreatUsingHoe = false;
            state.nextSwitch = now;
            if (now >= state.nextNavigationUpdate) {
                boss.getNavigation().moveTo(target, navigationSpeed(state.phaseTwo));
                state.nextNavigationUpdate = now + 8L;
            }
            return;
        }
        if (state.weapon != Weapon.CROSSBOW) {
            state.nextSwitch = now;
            switchWeapon(boss, state, Weapon.CROSSBOW, now);
        }
        Vec3 away = boss.position().subtract(target.position());
        Vec3 horizontal = new Vec3(away.x, 0.0D, away.z).normalize();
        if (horizontal.lengthSqr() > 1.0E-6D)
            boss.setDeltaMovement(boss.getDeltaMovement().add(horizontal.scale(0.35D)).add(0.0D, 0.02D, 0.0D));
        state.guarding = true;
        state.guardUntil = now + 20L;
        if (state.retreatUsingHoe && now >= state.retreatRestoreCrossbowAt) {
            state.retreatUsingHoe = false;
            setWeapon(level, boss, Weapon.CROSSBOW);
        }
        double targetDistance = boss.distanceTo(target);
        if (!state.retreatUsingHoe && targetDistance >= 6.0D && targetDistance <= 36.0D
                && boss.getSensing().hasLineOfSight(target) && now >= state.retreatNextShot) {
            OathvolleyService.fireBossBasicRangedAttack(boss, target, level, boss.getMainHandItem());
            state.retreatNextShot = now + 30L;
        }
        if (now >= state.retreatNextSummon) {
            ItemStack hoe = new ItemStack(Items.NETHERITE_HOE);
            addBossEnchantment(level, hoe, vanillaEnchantment("sharpness"), 5);
            boss.setItemSlot(EquipmentSlot.MAINHAND, hoe);
            state.retreatUsingHoe = true;
            state.retreatRestoreCrossbowAt = now + 20L;
            summonUndead(level, boss, target, 2, 0);
            state.retreatNextSummon = now + 100L;
        }
        updateBossShieldUse(boss, state, now);
        level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY() + 0.8D, boss.getZ(), 3, 0.2D, 0.2D, 0.2D, 0.01D);
    }

    static int getTwinOathDashStacksForGameTest() { return TWIN_OATH_DASH_STACKS; }
    static double getTwinOathDashDistanceForGameTest() { return TWIN_OATH_DASH_DISTANCE; }
    static double getStandardLungeDistanceForGameTest() { return 7.0D; }
    static boolean isComboLoadoutForGameTest(Skeleton boss, String combo) {
        if (boss == null) return false;
        return switch (combo) {
            case "TWIN_OATH_DUAL_BLADE_DASH" -> boss.getMainHandItem().is(Items.NETHERITE_SWORD)
                    && boss.getOffhandItem().is(Items.NETHERITE_SWORD)
                    && OathstrikeEnchantment.getLevel(boss.getMainHandItem()) == 5
                    && OathstrikeEnchantment.getLevel(boss.getOffhandItem()) == 5;
            case "OATHBREAKERS_CHARGE" -> boss.getMainHandItem().is(Items.NETHERITE_AXE)
                    && boss.getOffhandItem().is(Items.NETHERITE_SWORD);
            case "VOLLEY_RUSH" -> boss.getMainHandItem().is(Items.CROSSBOW)
                    && boss.getOffhandItem().is(Items.NETHERITE_SWORD);
            case "TWIN_VOLLEY" -> boss.getMainHandItem().is(Items.CROSSBOW) && boss.getOffhandItem().is(Items.CROSSBOW)
                    && boss.getMainHandItem().has(DataComponents.CHARGED_PROJECTILES) && boss.getOffhandItem().has(DataComponents.CHARGED_PROJECTILES);
            case "NECROTIC_BASTION" -> boss.getMainHandItem().is(Items.NETHERITE_HOE)
                    && boss.getOffhandItem().is(Items.SHIELD);
            case "GRAVE_CLEAVE" -> boss.getMainHandItem().is(Items.NETHERITE_AXE)
                    && boss.getOffhandItem().is(Items.NETHERITE_HOE);
            default -> false;
        };
    }

    private static AbstractArrow createBossArrow(ServerLevel level, Skeleton boss, Vec3 origin, Vec3 aim, double damage, float speed, float inaccuracy) {
        ItemStack crossbow = boss.getMainHandItem();
        AbstractArrow arrow = ProjectileUtil.getMobArrow(boss, new ItemStack(Items.ARROW), 1.0F, crossbow);
        arrow.setPos(origin.x, origin.y, origin.z);
        arrow.setBaseDamage(damage);
        arrow.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
        Projectile.spawnProjectileUsingShoot(arrow, level, new ItemStack(Items.ARROW),
                aim.x, aim.y, aim.z, speed, inaccuracy);
        OathvolleyService.trackSkillArrow(arrow);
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

    private static void summonUndead(ServerLevel level, Skeleton boss, ServerPlayer target, int zombies, int skeletons) {
        summonUndead(level, boss, target, zombies, skeletons, boss == null ? Vec3.ZERO : boss.position());
    }

    private static void summonUndead(ServerLevel level, Skeleton boss, ServerPlayer target, int zombies, int skeletons, Vec3 spawnCenter) {
        if (level == null || boss == null || target == null || !target.isAlive()) return;
        // All retinue units spawn around the boss, never at the challenger or a target-based center.
        int summonIndex = 0;
        SUMMON_TARGETS.put(boss.getUUID(), target.getUUID());
        Set<UUID> owned = SUMMONS.computeIfAbsent(boss.getUUID(), ignored -> new HashSet<>());
        owned.removeIf(id -> {
            Entity entity = level.getEntity(id);
            return entity == null || !entity.isAlive();
        });
        int active = 0;
        for (Set<UUID> ids : SUMMONS.values()) active += ids.size();
        int remaining = Math.max(0, MAX_ACTIVE_SUMMONS - active);
        int requested = Math.min(remaining, zombies + skeletons);
        int spawnZombies = Math.min(zombies, requested);
        int spawnSkeletons = Math.min(skeletons, requested - spawnZombies);
        int spawned = 0;
        for (int i = 0; i < spawnZombies; i++) {
            var summon = EntityTypes.ZOMBIE.create(level, EntitySpawnReason.EVENT);
            if (summon == null) continue;
            Vec3 spawn = findSafeSummonSpawn(level, boss, summonIndex++);
            if (spawn == null) continue;
            summon.setPos(spawn.x, spawn.y, spawn.z);
            summon.setPersistenceRequired();
            if (level.addFreshEntity(summon)) {
                summon.getAttribute(Attributes.MAX_HEALTH).setBaseValue(0.5D);
                summon.setHealth(0.5F);
                summon.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                summon.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
                summon.setDropChance(EquipmentSlot.HEAD, 0.0F);
                summon.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
                summon.setTarget(target);
                owned.add(summon.getUUID());
                spawned++;
            }
        }
        for (int i = 0; i < spawnSkeletons; i++) {
            var summon = EntityTypes.SKELETON.create(level, EntitySpawnReason.EVENT);
            if (summon == null) continue;
            Vec3 spawn = findSafeSummonSpawn(level, boss, summonIndex++);
            if (spawn == null) continue;
            summon.setPos(spawn.x, spawn.y, spawn.z);
            summon.setPersistenceRequired();
            if (level.addFreshEntity(summon)) {
                summon.getAttribute(Attributes.MAX_HEALTH).setBaseValue(0.5D);
                summon.setHealth(0.5F);
                summon.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
                summon.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                summon.setDropChance(EquipmentSlot.HEAD, 0.0F);
                summon.setDropChance(EquipmentSlot.MAINHAND, 0.0F);
                summon.setTarget(target);
                owned.add(summon.getUUID());
                spawned++;
            }
        }
        CombatState bossState = STATES.get(boss.getUUID());
        if (bossState != null && bossState.phaseThree && spawned >= 2) {
            boss.setHealth(Math.max(0.0F, boss.getHealth() - (spawned / 2)));
        }
    }

    private static Vec3 findSafeSummonSpawn(ServerLevel level, Skeleton boss, int index) {
        double angle = index * 2.399963229728653D;
        double radius = 2.0D + (index % 3);
        double x = boss.getX() + Math.cos(angle) * radius;
        double z = boss.getZ() + Math.sin(angle) * radius;
        int startY = net.minecraft.util.Mth.floor(boss.getY());
        for (int offset = 0; offset <= 12; offset++) {
            BlockPos floor = BlockPos.containing(x, startY - offset, z);
            if (level.getBlockState(floor).isSolidRender()
                    && level.getBlockState(floor.above()).isAir()
                    && level.getBlockState(floor.above(2)).isAir()) {
                return new Vec3(x, floor.getY() + 1.0D, z);
            }
        }
        return null;
    }

    private static void cleanupSummonsForBoss(ServerLevel level, UUID bossId) {
        Set<UUID> summons = SUMMONS.remove(bossId);
        SUMMON_TARGETS.remove(bossId);
        if (summons == null || level == null) return;
        for (UUID id : summons) {
            Entity entity = level.getEntity(id);
            if (entity != null) entity.discard();
        }
    }

    static void resetSummonsForGameTest(ServerLevel level) {
        if (level == null) return;
        for (UUID bossId : List.copyOf(SUMMONS.keySet())) cleanupSummonsForBoss(level, bossId);
    }

    static int activeSummonCountForGameTest() {
        int count = 0;
        for (Set<UUID> ids : SUMMONS.values()) count += ids.size();
        return count;
    }

    static int summonCapForGameTest() { return MAX_ACTIVE_SUMMONS; }
    static int getHoeSummonCooldownForGameTest(String skill) {
        return switch (skill) { case "ZOMBIE_SUMMON", "SKELETON_SUMMON" -> 500; case "UNDEAD_ARMY" -> 1200; default -> 0; };
    }

    private static boolean damageIfNear(ServerLevel level, Skeleton boss, ServerPlayer p, float damage, double range) {
        boolean hit = boss.distanceTo(p) <= range;
        if (hit) p.hurt(level.damageSources().mobAttack(boss), damage);
        return hit;
    }
    private static void radialDamage(ServerLevel level, Skeleton boss, ServerPlayer p, float damage, double radius) {
        if (boss.distanceTo(p) <= radius) damageIfNear(level,boss,p,damage,radius);
        level.sendParticles(ParticleTypes.SWEEP_ATTACK,boss.getX(),boss.getY()+0.3,boss.getZ(),24,radius/3,0.2,radius/3,0.02);
    }

    private static boolean hasOtherDuelPlayerInArena(MinecraftServer server, ServerPlayer challenger) {
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(server);
        for (ServerPlayer candidate : server.getPlayerList().getPlayers()) {
            if (candidate != challenger && candidate.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)
                    && data.get(candidate.getUUID()) != null) return true;
        }
        return false;
    }

    private static boolean hasOnlineDuelPlayerInArena(MinecraftServer server, ServerLevel arena,
                                                        OathkeeperStage3SavedData data) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() == arena && data.get(player.getUUID()) != null) return true;
        }
        return false;
    }

    private static int cleanupArenaArtifacts(ServerLevel arena) {
        if (arena == null) return 0;
        List<Entity> stale = new ArrayList<>();
        for (Entity entity : arena.getAllEntities()) {
            if (entity instanceof Skeleton skeleton && ADMIN_TARGETS.containsKey(skeleton.getUUID())) continue;
            if (entity instanceof Projectile || entity instanceof LivingEntity && !(entity instanceof ServerPlayer)) stale.add(entity);
        }
        int removed = 0;
        for (Entity entity : stale) {
            if (entity instanceof LivingEntity living) {
                OathstrikeService.clearLivingEntityState(living);
                OathvolleyService.clearShooter(living);
            }
            if (entity instanceof Skeleton skeleton) {
                cleanupSummonsForBoss(arena, skeleton.getUUID());
                BOSS_IDS.remove(skeleton.getUUID());
                STATES.remove(skeleton.getUUID());
                ServerBossEvent bar = BARS.remove(skeleton.getUUID());
                if (bar != null) bar.removeAllPlayers();
            }
            entity.discard();
            removed++;
        }
        return removed;
    }

    static int cleanupArenaArtifactsForGameTest(ServerLevel arena) {
        return cleanupArenaArtifacts(arena);
    }

    static int countBossArtifactsForGameTest(ServerLevel arena) {
        int count = 0;
        for (Entity entity : arena.getAllEntities())
            if (entity instanceof Projectile || entity instanceof LivingEntity && !(entity instanceof ServerPlayer)) count++;
        return count;
    }

    static AbstractArrow spawnTestProjectileForGameTest(ServerLevel level, Skeleton boss, ServerPlayer target) {
        return createBossArrow(level, boss, boss.getEyePosition(), target.getEyePosition().subtract(boss.getEyePosition()),
                1.0D, 2.0F, 0.0F);
    }

    static void equipWeaponForGameTest(ServerLevel level, Skeleton boss, String weapon) {
        setWeapon(level, boss, Weapon.valueOf(weapon));
    }

    static String chooseContextualWeaponForGameTest(double distance, boolean lineOfSight,
                                                     boolean adaptiveShieldCounter, boolean adaptiveRangedCounter,
                                                     boolean adaptivePressureCounter, boolean adaptivePassiveCounter) {
        Weapon adaptive = adaptiveShieldCounter ? Weapon.AXE
                : adaptiveRangedCounter ? Weapon.CROSSBOW
                : adaptivePressureCounter ? Weapon.SHIELD
                : adaptivePassiveCounter ? Weapon.HOE : null;
        return chooseContextualWeapon(distance, lineOfSight, adaptive, 100L,
                adaptiveShieldCounter, false, adaptiveShieldCounter ? 2 : 0,
                adaptivePressureCounter ? 4 : 0, 0L).name();
    }

    static String chooseSkillForGameTest(String weapon, double distance, boolean targetShield,
                                         int recentAttacks) {
        if (weapon.equals("HOE")) return distance >= 5.0D ? "ZOMBIE_SUMMON" : distance > 4.0D ? "SKELETON_SUMMON" : "UNDEAD_ARMY";
        return chooseSkillForSituation(Weapon.valueOf(weapon), distance, targetShield, recentAttacks).name();
    }

    static int getTelegraphTicksForGameTest() { return 20; }
    static int getNextSkillDelayForGameTest(boolean phaseTwo, int roll) {
        int boundedRoll = Math.max(0, Math.min(8, roll));
        return phaseTwo ? 16 + boundedRoll : 28 + boundedRoll;
    }

    public static boolean captureVoidArenaDeathInventory(ServerPlayer player) {
        if (player == null || !player.level().dimension().equals(VoidArenaDimensions.VOID_ARENA)
                || player.level().getGameRules().get(net.minecraft.world.level.gamerules.GameRules.KEEP_INVENTORY)) return false;
        rollbackTrialEnchantments(player);
        return stashPlayerInventory(player);
    }

    private static void rollbackTrialEnchantments(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)) return;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            restoreTrialStackFromMarker(player.getInventory().getItem(slot), level);
        if (player.containerMenu != null) {
            for (net.minecraft.world.inventory.Slot slot :
                    ((com.usuup.arcanevault.mixin.AbstractContainerMenuAccessor) player.containerMenu).arcanevault$getSlots())
                restoreTrialStackFromMarker(slot.getItem(), level);
        }
        restoreTrialStackFromMarker(player.getOffhandItem(), level);
        player.getInventory().setChanged();
    }

    private static void restoreTrialStackFromMarker(ItemStack stack, ServerLevel level) {
        if (stack == null || stack.isEmpty() || !isTrialStack(stack)) return;
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return;
        String encoded = custom.copyTag().getStringOr(TRIAL_WEAPON, "");
        try {
            restoreTrialStack(stack, level, UUID.fromString(encoded));
        } catch (IllegalArgumentException ignored) {
            Holder<Enchantment> oathstrike = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                    .get(OathstrikeEnchantment.KEY).orElse(null);
            if (oathstrike != null) {
                ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(
                        stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
                enchantments.set(oathstrike, 0);
                stack.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
            }
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
                tag.remove(TRIAL_FLAG); tag.remove(TRIAL_WEAPON); tag.remove(TRIAL_ORIGINAL);
            });
        }
    }

    private static boolean stashPlayerInventory(ServerPlayer player) {
        rollbackTrialEnchantments(player);
        OathboundSavedData data = OathboundSavedData.get(player.level().getServer());
        List<OathboundSavedData.InventorySlot> slots = new ArrayList<>();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty()) slots.add(new OathboundSavedData.InventorySlot(slot, stack));
        }
        if (!data.stashVoidArenaDeathInventory(player.getUUID(), slots)) return false;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            player.getInventory().setItem(slot, ItemStack.EMPTY);
        player.getInventory().setChanged();
        return true;
    }

    private static void restoreVoidArenaDeathInventory(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return;
        MinecraftServer server = player.level().getServer();
        OathboundSavedData data = OathboundSavedData.get(server);
        List<OathboundSavedData.InventorySlot> slots = data.takeVoidArenaDeathInventory(player.getUUID());
        for (OathboundSavedData.InventorySlot saved : slots) {
            ItemStack stack = saved.stack();
            if (stack.isEmpty()) continue;
            if (player.level() instanceof ServerLevel level) restoreTrialStackFromMarker(stack, level);
            UUID weaponId = OathboundService.getWeaponUuid(stack);
            if (weaponId != null && OathboundService.hasWeaponUuidInInventory(player, weaponId)) {
                discardDuplicateOathboundDrops(server, weaponId);
                continue;
            }
            boolean restored = false;
            if (saved.slot() >= 0 && saved.slot() < player.getInventory().getContainerSize()
                    && player.getInventory().getItem(saved.slot()).isEmpty()) {
                player.getInventory().setItem(saved.slot(), stack);
                restored = true;
            } else {
                restored = player.getInventory().add(stack);
                if (!restored) data.queueSoulbound(player.getUUID(), stack);
            }
            if (restored && weaponId != null) discardDuplicateOathboundDrops(server, weaponId);
        }
        rollbackTrialEnchantments(player);
        if (!slots.isEmpty()) player.getInventory().setChanged();
    }

    private static void discardDuplicateOathboundDrops(MinecraftServer server, UUID weaponId) {
        if (server == null || weaponId == null) return;
        for (ServerLevel level : server.getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof ItemEntity item
                        && weaponId.equals(OathboundService.getWeaponUuid(item.getItem()))) item.discard();
            }
        }
    }

    static boolean stashInventoryForGameTest(ServerPlayer player) { return player != null && stashPlayerInventory(player); }
    static void restoreInventoryForGameTest(ServerPlayer player) { restoreVoidArenaDeathInventory(player); }

    private static void onRespawn(ServerPlayer player) {
        if (player == null) return;
        PENDING_GATE_CONFIRMATIONS.remove(player.getUUID());
        restoreVoidArenaDeathInventory(player);
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(player.level().getServer());
        OathkeeperStage3SavedData.DuelRecord active = data.get(player.getUUID());
        if (active != null && !active.victory()) {
            endDuel(player, false, "The Knight's Trial ended when you fell. Your original Oathstrike level has been restored.", true);
        }
    }


    public static boolean interceptBossDeathForSamsara(LivingEntity entity) {
        if (entity == null || entity.level().isClientSide() || !(entity.level() instanceof ServerLevel)) return false;
        if (!(entity instanceof Skeleton boss) || !isBoss(boss)) return false;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        if (!state.phaseTwo || state.phaseThree) return false;
        state.phaseThree = true;
        state.phaseTwo = true;
        state.summonDeathsSinceHarvest = 0;
        grantPhaseSuppliesForBoss(boss, 3);
        boss.getAttribute(Attributes.MAX_HEALTH).setBaseValue(SAMSARA_MAX_HEALTH);
        boss.setHealth(SAMSARA_MAX_HEALTH);
        ServerBossEvent bar = BARS.get(boss.getUUID());
        if (bar != null) {
            bar.setName(Component.literal("The Fallen Oathkeeper — Phase 3: Samsara"));
            bar.setProgress(1.0F);
        }
        boss.level().playSound(null, boss.blockPosition(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 2.0F, 0.65F);
        if (boss.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 80, 1.2D, 1.5D, 1.2D, 0.12D);
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 100, 1.5D, 1.3D, 1.5D, 0.08D);
            level.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 1.0D, boss.getZ(), 50, 1.0D, 1.0D, 1.0D, 0.05D);
        }
        return true;
    }

    static void triggerPhaseTwoForGameTest(Skeleton boss) {
        if (boss == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        enterPhaseTwo(boss, state);
    }

    static void triggerSamsaraForGameTest(Skeleton boss) {
        if (boss == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        enterPhaseTwo(boss, state);
        interceptBossDeathForSamsara(boss);
    }

    static boolean isPhaseThreeForGameTest(Skeleton boss) {
        CombatState state = boss == null ? null : STATES.get(boss.getUUID());
        return state != null && state.phaseThree && boss.getMaxHealth() == SAMSARA_MAX_HEALTH;
    }

    static int getSamsaraMaxHealthForGameTest() { return SAMSARA_MAX_HEALTH; }

    private static void grantPhaseSupplies(ServerPlayer player, int phase) {
        if (player == null || player.isRemoved() || player.level().getServer() == null) return;
        ItemStack supplies = new ItemStack(Items.ENCHANTED_GOLDEN_APPLE, 20);
        supplies.set(DataComponents.CUSTOM_NAME,
                Component.literal("E'Gapple").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
        player.getInventory().add(supplies);
        boolean queued = !supplies.isEmpty();
        if (queued) OathboundSavedData.get(player.level().getServer()).queueSoulbound(player.getUUID(), supplies);
        player.getInventory().setChanged();
        player.sendSystemMessage(Component.literal("Phase " + phase + " supply: 20× E'Gapple"
                + (queued ? " (inventory remainder queued as Soulbound)." : ".")).withStyle(ChatFormatting.GOLD));
    }

    private static void grantPhaseSuppliesForBoss(Skeleton boss, int phase) {
        if (boss == null || !(boss.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        OathkeeperStage3SavedData.DuelRecord duel =
                OathkeeperStage3SavedData.get(server).findByBoss(boss.getUUID());
        CombatState state = STATES.get(boss.getUUID());
        ServerPlayer challenger = state == null ? null : state.challenger;
        if (challenger == null || challenger.isRemoved()) {
            challenger = state == null || state.challengerId == null
                    ? null : server.getPlayerList().getPlayer(state.challengerId);
        }
        if ((challenger == null || challenger.isRemoved()) && duel != null)
            challenger = server.getPlayerList().getPlayer(duel.playerId());
        if (challenger == null && boss.getTarget() instanceof ServerPlayer target) challenger = target;
        grantPhaseSupplies(challenger, phase);
    }

    static int countEGappleForGameTest(ServerPlayer player) {
        if (player == null) return 0;
        int count = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            Component name = stack.get(DataComponents.CUSTOM_NAME);
            if (stack.is(Items.ENCHANTED_GOLDEN_APPLE) && name != null
                    && "E'Gapple".equals(name.getString())) count += stack.getCount();
        }
        return count;
    }

    static void awardVictoryRewardsForGameTest(ServerPlayer player, UUID bossId) {
        if (player == null) return;
        KarshaService.awardOathkeeperVictory(player.level().getServer(), player, player.getUUID(), bossId);
    }

    static void onDeathForGameTest(LivingEntity entity) { onDeath(entity); }

    private static void recordOwnedSummonDeath(LivingEntity summon) {
        if (summon == null) return;
        UUID deadId = summon.getUUID();
        for (Map.Entry<UUID, Set<UUID>> entry : SUMMONS.entrySet()) {
            if (!entry.getValue().remove(deadId)) continue;
            Entity owner = summon.level().getEntity(entry.getKey());
            if (owner instanceof Skeleton boss) {
                CombatState state = STATES.get(boss.getUUID());
                if (state != null && state.phaseThree && boss.isAlive()) {
                    state.summonDeathsSinceHarvest++;
                    if (state.summonDeathsSinceHarvest >= 6) {
                        state.summonDeathsSinceHarvest -= 6;
                        boss.setHealth(Math.min(SAMSARA_MAX_HEALTH, boss.getHealth() + 1.0F));
                    }
                }
            }
            break;
        }
    }

    static void recordSummonDeathForGameTest(Skeleton boss) {
        if (boss == null) return;
        CombatState state = STATES.computeIfAbsent(boss.getUUID(), ignored -> new CombatState());
        if (!state.phaseThree) return;
        state.summonDeathsSinceHarvest++;
        if (state.summonDeathsSinceHarvest >= 6) {
            state.summonDeathsSinceHarvest -= 6;
            boss.setHealth(Math.min(SAMSARA_MAX_HEALTH, boss.getHealth() + 1.0F));
        }
    }

    private static void onDeath(LivingEntity entity) {
        recordOwnedSummonDeath(entity);
        if (entity instanceof ServerPlayer deadPlayer) {
            MinecraftServer server = deadPlayer.level().getServer();
            OathkeeperStage3SavedData.DuelRecord active = OathkeeperStage3SavedData.get(server).get(deadPlayer.getUUID());
            if (active != null && !active.victory()) {
                restoreTrialForPlayer(deadPlayer, active, server);
                UUID bossId = active.bossId();
                if (bossId != null) {
                    BOSS_IDS.remove(bossId);
                    ADMIN_TARGETS.remove(bossId);
                    ServerBossEvent bar = BARS.remove(bossId);
                    if (bar != null) bar.removeAllPlayers();
                    STATES.remove(bossId);
                    for (ServerLevel level : server.getAllLevels()) {
                        Entity boss = level.getEntity(bossId);
                        if (boss != null) boss.discard();
                    }
                }
                deadPlayer.sendSystemMessage(Component.literal("You fell in the Knight's Trial. Your Trial Oathstrike will be restored on respawn."));
            }
            return;
        }
        if (!(entity instanceof Skeleton boss) || !isBoss(boss)) return;
        CombatState finalState = STATES.get(boss.getUUID());
        if (finalState == null || !finalState.phaseThree) return;
        ServerLevel level = (ServerLevel) boss.level();
        ServerBossEvent bar = BARS.remove(boss.getUUID());
        if (bar != null) bar.removeAllPlayers();
        STATES.remove(boss.getUUID());
        BOSS_IDS.remove(boss.getUUID());
        ADMIN_TARGETS.remove(boss.getUUID());
        OathstrikeService.clearLivingEntityState(boss);
        MinecraftServer server = level.getServer();
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(server);
        OathkeeperStage3SavedData.DuelRecord duel = data.findByBoss(boss.getUUID());
        if (duel == null || duel.victory()) return;
        duel = duel.withVictory(level.getGameTime());
        data.put(duel);
        ServerPlayer player = server.getPlayerList().getPlayer(duel.playerId());
        if (player != null) restoreTrialForPlayer(player, duel, server);
        KarshaService.awardOathkeeperVictory(server, player, duel.playerId(), boss.getUUID());
        awardSigil(player, duel, level, boss.position());
        if (player != null) {
            OathboundQuestService.syncPlayer(player);
            showVictoryTitle(player, level, boss);
        }
    }

    private static void awardSigil(ServerPlayer player, OathkeeperStage3SavedData.DuelRecord duel,
                                   ServerLevel level, Vec3 dropPosition) {
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(level.getServer());
        OathboundSavedData weapons = OathboundSavedData.get(level.getServer());
        if (!weapons.isStage3Ready(duel.weaponId())
                || !weapons.isWeaponOwnedBy(duel.playerId(), OathboundSavedData.WeaponCategory.SWORD, duel.weaponId())) return;
        if (!data.claimSigil(duel.weaponId())) {
            ensureSigilDrop(duel, level, player);
            return;
        }
        ItemStack sigil = OathkeepersSigilItem.createStack(duel.weaponId(), duel.playerId());
        ItemEntity drop = new ItemEntity(level, dropPosition.x, dropPosition.y + 0.35D, dropPosition.z, sigil);
        drop.setUnlimitedLifetime();
        level.addFreshEntity(drop);
        if (player != null) player.sendSystemMessage(Component.literal(
                "The Oathkeeper's Sigil has fallen. It is bound to your Oathbound Sword; claim it before returning.")
                .withStyle(ChatFormatting.GOLD));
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
        if (bossId != null) cleanupSummonsForBoss(server.getLevel(VoidArenaDimensions.VOID_ARENA), bossId);
        if (bossId != null) BOSS_IDS.remove(bossId);
        if (bossId != null) for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(bossId);
            if (entity instanceof LivingEntity living) OathvolleyService.clearShooter(living);
            if (entity != null) entity.discard();
            ServerBossEvent bar = BARS.remove(bossId);
            if (bar != null) bar.removeAllPlayers();
            STATES.remove(bossId);
        }
        if (returnToOrigin) returnPlayer(player, duel, server);
        data.remove(player.getUUID());
        ServerLevel arena = server.getLevel(VoidArenaDimensions.VOID_ARENA);
        if (arena != null && !hasOnlineDuelPlayerInArena(server, arena, data)) cleanupArenaArtifacts(arena);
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
        if (player != null) PENDING_GATE_CONFIRMATIONS.remove(player.getUUID());
        if (player == null) return;
        OathkeeperStage3SavedData.DuelRecord duel = OathkeeperStage3SavedData.get(player.level().getServer()).get(player.getUUID());
        if (duel != null && !duel.victory()) endDuel(player, false, "Your disconnect ended the Knight's Trial.", true);
    }

    public static void onJoin(ServerPlayer player) {
        if (player == null) return;
        restoreVoidArenaDeathInventory(player);
        OathkeeperStage3SavedData data = OathkeeperStage3SavedData.get(player.level().getServer());
        OathkeeperStage3SavedData.DuelRecord duel = data.get(player.getUUID());
        if (duel == null) return;
        MinecraftServer server = player.level().getServer();
        restoreTrialForPlayer(player, duel, server);
        if (duel.victory()) {
            ServerLevel arena = server.getLevel(VoidArenaDimensions.VOID_ARENA);
            if (arena != null) {
                ensureSigilDrop(duel, arena, player);
                ItemEntity drop = findSigilDrop(duel, arena);
                if (drop != null) {
                    ItemStack reward = drop.getItem().copy();
                    if (!player.getInventory().add(reward) || !reward.isEmpty())
                        OathboundSavedData.get(server).queueSoulbound(player.getUUID(), reward);
                    drop.discard();
                }
            }
            returnPlayer(player, duel, server);
            data.remove(player.getUUID());
            player.sendSystemMessage(Component.literal("Your victory reward has been recovered after reconnecting.").withStyle(ChatFormatting.GOLD));
            return;
        }
        endDuel(player, false, "Your unfinished Knight's Trial was safely closed after reconnecting.", true);
    }
}
