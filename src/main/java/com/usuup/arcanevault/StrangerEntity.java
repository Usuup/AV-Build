package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedBowAttackGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import java.util.UUID;

public final class StrangerEntity extends Monster implements RangedAttackMob, CrossbowAttackMob {
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(StrangerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> DATA_CHARGING_CROSSBOW =
            SynchedEntityData.defineId(StrangerEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int IDLE_DESPAWN_TICKS = 6000;
    private final RangedBowAttackGoal<StrangerEntity> bowGoal =
            new RangedBowAttackGoal<>(this, 1.0D, 24, 15.0F);
    private final RangedCrossbowAttackGoal<StrangerEntity> crossbowGoal =
            new RangedCrossbowAttackGoal<>(this, 1.0D, 8.0F);
    private final MeleeAttackGoal meleeGoal = new MeleeAttackGoal(this, 1.12D, false);
    private final ServerBossEvent bossEvent = new ServerBossEvent(UUID.randomUUID(),
            Component.literal("The Stranger"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private Phase phase = Phase.REFLECTION;
    private UUID summonerId;
    private int adaptationCooldown, idleTicks, dashCooldown;
    private boolean despawnEffectPlayed;
    private double snapshotAttackDamage = 6.0D, snapshotMovementSpeed = 0.30D;
    private double snapshotArmor, snapshotArmorToughness, snapshotKnockbackResistance = 0.65D;

    public StrangerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        bossEvent.setPlayBossMusic(false);
        bossEvent.setCreateWorldFog(false);
        bossEvent.setDarkenScreen(false);
        reassessWeaponGoal();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, Phase.REFLECTION.ordinal());
        builder.define(DATA_CHARGING_CROSSBOW, false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public void captureCombatSnapshot(Player player) {
        copySlot(player, EquipmentSlot.HEAD);
        copySlot(player, EquipmentSlot.CHEST);
        copySlot(player, EquipmentSlot.LEGS);
        copySlot(player, EquipmentSlot.FEET);
        copySlot(player, EquipmentSlot.MAINHAND);
        copySlot(player, EquipmentSlot.OFFHAND);
        snapshotAttackDamage = clamp(4.5D + player.getAttributeValue(Attributes.ATTACK_DAMAGE) * 0.35D, 5.0D, 9.0D);
        snapshotMovementSpeed = clamp(0.28D + (player.getAttributeValue(Attributes.MOVEMENT_SPEED) - 0.10D) * 0.35D, 0.26D, 0.36D);
        snapshotArmor = clamp(player.getAttributeValue(Attributes.ARMOR), 0.0D, 30.0D);
        snapshotArmorToughness = clamp(player.getAttributeValue(Attributes.ARMOR_TOUGHNESS), 0.0D, 20.0D);
        snapshotKnockbackResistance = clamp(player.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE), 0.0D, 1.0D);
        applyAdaptiveAttributes(null);
    }

    public void captureEquipment(Player player) { captureCombatSnapshot(player); }

    private void copySlot(Player player, EquipmentSlot slot) {
        ItemStack snapshot = player.getItemBySlot(slot).copy();
        setItemSlot(slot, snapshot);
        setDropChance(slot, 0.0F);
    }

    public void reassessWeaponGoal() {
        if (bowGoal == null || level().isClientSide()) return;
        goalSelector.removeGoal(meleeGoal);
        goalSelector.removeGoal(bowGoal);
        goalSelector.removeGoal(crossbowGoal);
        if (isHolding(Items.BOW)) goalSelector.addGoal(2, bowGoal);
        else if (isHolding(Items.CROSSBOW)) goalSelector.addGoal(2, crossbowGoal);
        else goalSelector.addGoal(2, meleeGoal);
    }

    @Override
    public void onEquipItem(EquipmentSlot slot, ItemStack oldStack, ItemStack stack) {
        super.onEquipItem(slot, oldStack, stack);
        if ((slot == EquipmentSlot.MAINHAND || slot == EquipmentSlot.OFFHAND)
                && bowGoal != null && !level().isClientSide()) reassessWeaponGoal();
    }

    @Override public boolean canUseNonMeleeWeapon(ItemStack item) {
        return item.is(Items.BOW) || item.is(Items.CROSSBOW);
    }

    public boolean isChargingCrossbow() { return entityData.get(DATA_CHARGING_CROSSBOW); }

    @Override public void setChargingCrossbow(boolean charging) {
        entityData.set(DATA_CHARGING_CROSSBOW, charging);
    }

    @Override public void onCrossbowAttackPerformed() { noActionTime = 0; }

    @Override
    public void performRangedAttack(LivingEntity target, float power) {
        if (isHolding(Items.CROSSBOW)) {
            performCrossbowAttack(this, 1.6F);
            return;
        }
        if (!isHolding(Items.BOW)) return;
        ItemStack bow = getItemInHand(ProjectileUtil.getWeaponHoldingHand(this, Items.BOW));
        ItemStack projectile = getProjectile(bow);
        AbstractArrow arrow = ProjectileUtil.getMobArrow(this, projectile, power, bow);
        double dx = target.getX() - getX();
        double dy = target.getY(0.3333333333333333D) - arrow.getY();
        double dz = target.getZ() - getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        if (level() instanceof ServerLevel serverLevel) {
            Projectile.spawnProjectileUsingShoot(arrow, serverLevel, projectile,
                    dx, dy + horizontalDistance * 0.2F, dz, 1.6F, rangedAttackUncertainty(serverLevel));
        }
        playSound(SoundEvents.SKELETON_SHOOT, 1.0F,
                1.0F / (getRandom().nextFloat() * 0.4F + 0.8F));
    }

    public void setSummonerId(UUID id) { summonerId = id; }
    public UUID getSummonerId() { return summonerId; }
    public Phase getPhase() {
        int ordinal = entityData.get(DATA_PHASE);
        Phase[] phases = Phase.values();
        return ordinal >= 0 && ordinal < phases.length ? phases[ordinal] : phase;
    }

    @Override public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    public void playSummonEffect(ServerLevel level, BlockPos glassBase) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, glassBase.getX()+0.5D, glassBase.getY()+1.0D,
                glassBase.getZ()+0.5D, 56, 0.35D, 0.8D, 0.35D, 0.08D);
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY()+1.0D, getZ(),
                18, 0.25D, 0.65D, 0.25D, 0.025D);
        level.playSound(null, glassBase, SoundEvents.ENDERMAN_TELEPORT, SoundSource.HOSTILE, 1.0F, 0.72F);
    }

    private void playPhaseEffect(ServerLevel level) {
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY()+1.0D, getZ(),
                34, 0.45D, 0.85D, 0.45D, 0.08D);
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY()+1.0D, getZ(),
                10, 0.25D, 0.6D, 0.25D, 0.015D);
        level.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 0.85F, phase == Phase.TRUE_STRANGER ? 0.58F : 0.82F);
    }

    private void playDespawnEffect(ServerLevel level) {
        if (despawnEffectPlayed) return;
        despawnEffectPlayed = true;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY()+0.9D, getZ(),
                48, 0.45D, 0.85D, 0.45D, 0.10D);
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY()+0.8D, getZ(),
                16, 0.3D, 0.55D, 0.3D, 0.025D);
        level.playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT,
                SoundSource.HOSTILE, 0.9F, 0.62F);
        bossEvent.removeAllPlayers();
    }

    @Override public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel serverLevel)) return;
        if (!serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            playDespawnEffect(serverLevel);
            discard();
            return;
        }
        if (isDeadOrDying()) {
            playDespawnEffect(serverLevel);
            return;
        }
        if (dashCooldown > 0) dashCooldown--;

        if (getTarget() instanceof Player target && target.isAlive() && target.level() == serverLevel) {
            idleTicks = 0;
        } else {
            setTarget(null);
            boolean nearby = serverLevel.players().stream()
                    .anyMatch(player -> player.distanceToSqr(this) <= 64.0D * 64.0D);
            idleTicks = nearby ? 0 : idleTicks + 1;
        }
        if (idleTicks >= IDLE_DESPAWN_TICKS) {
            playDespawnEffect(serverLevel);
            discard();
            return;
        }

        updatePhase(serverLevel);
        bossEvent.setProgress((float) clamp(getHealth() / getMaxHealth(), 0.0D, 1.0D));
        if (++adaptationCooldown >= 20) {
            adaptationCooldown = 0;
            applyAdaptiveAttributes(getTarget() instanceof Player p ? p : null);
        }
        if (phase == Phase.TRUE_STRANGER && dashCooldown == 0 && getTarget() instanceof Player target) {
            tryReflectionStep(serverLevel, target);
        }
    }

    void updatePhase(ServerLevel level) {
        double ratio = getHealth() / Math.max(1.0D, getMaxHealth());
        Phase next = ratio > 0.66D ? Phase.REFLECTION : ratio > 0.33D ? Phase.ADAPTATION : Phase.TRUE_STRANGER;
        if (next == phase) return;
        phase = next;
        entityData.set(DATA_PHASE, phase.ordinal());
        bossEvent.setColor(switch (phase) {
            case REFLECTION -> BossEvent.BossBarColor.PURPLE;
            case ADAPTATION -> BossEvent.BossBarColor.PINK;
            case TRUE_STRANGER -> BossEvent.BossBarColor.RED;
        });
        playPhaseEffect(level);
        applyAdaptiveAttributes(getTarget() instanceof Player p ? p : null);
    }

    private void applyAdaptiveAttributes(Player target) {
        double speed = snapshotMovementSpeed;
        double damage = snapshotAttackDamage;
        double armor = Math.min(4.0D, snapshotArmor * 0.12D);
        double toughness = Math.min(2.0D, snapshotArmorToughness * 0.10D);
        double knockback = clamp(0.55D + snapshotKnockbackResistance * 0.20D, 0.55D, 0.78D);
        if (phase == Phase.ADAPTATION) { speed += 0.02D; damage += 0.8D; }
        else if (phase == Phase.TRUE_STRANGER) { speed += 0.04D; damage += 1.5D; knockback += 0.05D; }

        if (target != null && target.level() instanceof ServerLevel serverLevel) {
            var profile = StrangerLearningSavedData.get(serverLevel.getServer()).profile(target.getUUID());
            if (profile.rangedObservations() >= 8
                    && profile.rangedObservations() > profile.meleeObservations() * 1.25D) speed += 0.025D;
            if (profile.shieldObservations() >= 8) damage += 0.55D;
            if (profile.meleeObservations() >= 12
                    && profile.meleeObservations() > profile.rangedObservations()) damage += 0.35D;
            if (profile.jumpObservations() >= 8) knockback += 0.06D;
            if (profile.parryObservations() >= 5) speed -= 0.015D;
            if (profile.healingObservations() >= 3) damage += 0.35D;
            if (profile.spacingObservations() >= 6) speed += 0.02D;
            if (profile.dodgeObservations() >= 8) speed += 0.015D;
        }
        setAttribute(Attributes.MOVEMENT_SPEED, clamp(speed, 0.25D, 0.42D));
        setAttribute(Attributes.ATTACK_DAMAGE, clamp(damage, 5.0D, 14.0D));
        setAttribute(Attributes.ARMOR, clamp(armor, 0.0D, 10.0D));
        setAttribute(Attributes.ARMOR_TOUGHNESS, clamp(toughness, 0.0D, 6.0D));
        setAttribute(Attributes.KNOCKBACK_RESISTANCE, clamp(knockback, 0.45D, 0.90D));
    }

    private void setAttribute(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        if (getAttribute(attribute) != null) getAttribute(attribute).setBaseValue(value);
    }

    private void tryReflectionStep(ServerLevel level, Player target) {
        double distance = distanceToSqr(target);
        if (distance < 36.0D || distance > 225.0D) return;
        Vec3 direction = target.position().subtract(position()).normalize();
        setDeltaMovement(getDeltaMovement().add(direction.scale(0.24D)).add(0.0D, 0.045D, 0.0D));
        dashCooldown = 100;
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY()+0.9D, getZ(),
                12, 0.25D, 0.45D, 0.25D, 0.05D);
    }

    private static double clamp(double v, double min, double max) { return Math.max(min, Math.min(max, v)); }

    @Override protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("stranger_phase", phase.name());
        output.putInt("stranger_idle_ticks", idleTicks);
        output.putInt("stranger_dash_cooldown", dashCooldown);
        output.putDouble("stranger_snapshot_attack", snapshotAttackDamage);
        output.putDouble("stranger_snapshot_speed", snapshotMovementSpeed);
        output.putDouble("stranger_snapshot_armor", snapshotArmor);
        output.putDouble("stranger_snapshot_toughness", snapshotArmorToughness);
        output.putDouble("stranger_snapshot_knockback", snapshotKnockbackResistance);
        output.putString("stranger_summoner", summonerId == null ? "" : summonerId.toString());
    }

    @Override protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        try { phase = Phase.valueOf(input.getStringOr("stranger_phase", Phase.REFLECTION.name())); }
        catch (IllegalArgumentException ignored) { phase = Phase.REFLECTION; }
        entityData.set(DATA_PHASE, phase.ordinal());
        idleTicks = Math.max(0, input.getIntOr("stranger_idle_ticks", 0));
        dashCooldown = Math.max(0, input.getIntOr("stranger_dash_cooldown", 0));
        snapshotAttackDamage = clamp(input.getDoubleOr("stranger_snapshot_attack", 6.0D), 4.0D, 12.0D);
        snapshotMovementSpeed = clamp(input.getDoubleOr("stranger_snapshot_speed", 0.30D), 0.25D, 0.40D);
        snapshotArmor = clamp(input.getDoubleOr("stranger_snapshot_armor", 0.0D), 0.0D, 30.0D);
        snapshotArmorToughness = clamp(input.getDoubleOr("stranger_snapshot_toughness", 0.0D), 0.0D, 20.0D);
        snapshotKnockbackResistance = clamp(input.getDoubleOr("stranger_snapshot_knockback", 0.65D), 0.0D, 1.0D);
        String id = input.getStringOr("stranger_summoner", "");
        if (!id.isBlank()) {
            try { summonerId = UUID.fromString(id); }
            catch (IllegalArgumentException ignored) { summonerId = null; }
        }
        bossEvent.setColor(switch (phase) {
            case REFLECTION -> BossEvent.BossBarColor.PURPLE;
            case ADAPTATION -> BossEvent.BossBarColor.PINK;
            case TRUE_STRANGER -> BossEvent.BossBarColor.RED;
        });
        reassessWeaponGoal();
    }

    @Override
    public void remove(net.minecraft.world.entity.Entity.RemovalReason reason) {
        if (reason != net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_TO_CHUNK
                && reason != net.minecraft.world.entity.Entity.RemovalReason.UNLOADED_WITH_PLAYER
                && summonerId != null && level() instanceof ServerLevel serverLevel) {
            StrangerEncounterSavedData.get(serverLevel.getServer()).clear(summonerId, getUUID());
        }
        bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    @Override public boolean canPickUpLoot() { return false; }

    public enum Phase { REFLECTION, ADAPTATION, TRUE_STRANGER }
}
