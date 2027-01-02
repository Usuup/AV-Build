package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class StrangerEntity extends Monster {
    private static final EntityDataAccessor<Integer> DATA_STATE =
            SynchedEntityData.defineId(StrangerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_CHARGE =
            SynchedEntityData.defineId(StrangerEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_ANOMALY_COLOR =
            SynchedEntityData.defineId(StrangerEntity.class, EntityDataSerializers.INT);

    private final ServerBossEvent bossEvent = new ServerBossEvent(UUID.randomUUID(),
            Component.translatable("entity.arcanevault.the_stranger"), BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.PROGRESS);
    private final Set<UUID> hitThisDash = new HashSet<>();
    private final Set<UUID> hitThisResolve = new HashSet<>();
    private final List<Vec3> dashPath = new ArrayList<>();

    private UUID summonerId;
    private int idleTicks;
    private int chargeTimer;
    private int attackCooldown;
    private int movementRefreshTicks;
    private int strafeDirection = 1;
    private int stateTicks;
    private int dashDuration;
    private int dashStep;
    private int forwardTicks;
    private int resolveParticleTick;
    private boolean dashBlocked;
    private boolean despawnEffectPlayed;
    private Vec3 originPos = Vec3.ZERO;
    private Vec3 dashDirection = Vec3.ZERO;
    private double dashDistance;
    private StrangerRngController.Anomaly anomaly = StrangerRngController.Anomaly.PHYSICAL;

    public StrangerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setAttribute(Attributes.MOVEMENT_SPEED, 0.34D);
        bossEvent.setPlayBossMusic(false);
        bossEvent.setCreateWorldFog(false);
        bossEvent.setDarkenScreen(false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_STATE, State.IDLE.ordinal());
        builder.define(DATA_CHARGE, 0);
        builder.define(DATA_ANOMALY_COLOR, StrangerRngController.Anomaly.PHYSICAL.color());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public int getStateId() { return entityData.get(DATA_STATE); }
    public int getChargeCount() { return entityData.get(DATA_CHARGE); }
    public int getAnomalyColor() { return entityData.get(DATA_ANOMALY_COLOR); }

    private State state() {
        int id = getStateId();
        return id >= 0 && id < State.values().length ? State.values()[id] : State.IDLE;
    }

    private void setState(State next, int duration) {
        entityData.set(DATA_STATE, next.ordinal());
        stateTicks = duration;
    }

    private void setCharge(int value) {
        entityData.set(DATA_CHARGE, Math.max(0, Math.min(3, value)));
    }

    private void selectAnomaly() {
        anomaly = StrangerRngController.rollAnomaly(getRandom());
        // Keep the head seam cyan during WINDUP; reveal the rolled color only on DASH.
        entityData.set(DATA_ANOMALY_COLOR, StrangerRngController.Anomaly.PHYSICAL.color());
    }

    public void setSummonerId(UUID id) { summonerId = id; }
    public UUID getSummonerId() { return summonerId; }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    public void playSummonEffect(ServerLevel level, BlockPos glassBase) {
        level.sendParticles(ParticleTypes.END_ROD, glassBase.getX() + 0.5D, glassBase.getY() + 1.0D,
                glassBase.getZ() + 0.5D, 28, 0.22D, 0.55D, 0.22D, 0.012D);
        level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.0D, getZ(),
                12, 0.18D, 0.45D, 0.18D, 0.02D);
        level.playSound(null, glassBase, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.8F, 0.55F);
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 0.65F, 0.6F);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (!Float.isFinite(amount) || amount <= 0.0F) return false;
        return super.hurtServer(level, source, Math.min(amount, getMaxHealth() * 0.20F));
    }

    @Override
    public void tick() {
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

        Player target = getTarget() instanceof Player player && player.isAlive()
                && player.level() == serverLevel ? player : null;
        if (target == null) {
            setTarget(null);
            boolean nearby = serverLevel.players().stream()
                    .anyMatch(player -> player.distanceToSqr(this) <= 64.0D * 64.0D);
            idleTicks = nearby ? 0 : idleTicks + 1;
            if (idleTicks >= 6000) {
                playDespawnEffect(serverLevel);
                discard();
                return;
            }
            getNavigation().stop();
            if (state() != State.IDLE) resetCycle();
            return;
        }

        idleTicks = 0;
        bossEvent.setProgress((float) Math.max(0.0D, Math.min(1.0D, getHealth() / getMaxHealth())));
        tickCombat(serverLevel, target);
    }

    private void tickCombat(ServerLevel level, Player target) {
        getLookControl().setLookAt(target, 30.0F, 30.0F);
        switch (state()) {
            case IDLE -> tickIdle(target);
            case WINDUP -> tickWindup(level);
            case DASH -> tickDash(level);
            case RESOLVE -> tickResolve(level);
        }
    }

    private void tickIdle(Player target) {
        if (attackCooldown > 0) attackCooldown--;

        Vec3 toTarget = target.position().subtract(position());
        double distance = toTarget.horizontalDistance();
        if (distance > StrangerRngController.KEEP_DISTANCE_MAX) {
            // Keep an existing path alive; only refresh it occasionally or when it ends.
            movementRefreshTicks++;
            if (getNavigation().isDone() || movementRefreshTicks >= 12) {
                getNavigation().moveTo(target, 1.05D);
                movementRefreshTicks = 0;
            }
        } else if (distance <= StrangerRngController.MELEE_RANGE) {
            getNavigation().stop();
            movementRefreshTicks++;
            if (attackCooldown <= 0 && hasLineOfSight(target)) {
                swing(InteractionHand.MAIN_HAND, true);
                target.hurtServer((ServerLevel) level(), damageSources().mobAttack(this),
                        (float) StrangerRngController.MELEE_DAMAGE);
                attackCooldown = StrangerRngController.MELEE_COOLDOWN_TICKS;
            }
            // At close range, make measured lateral adjustments instead of standing still.
            if (movementRefreshTicks >= 16 && distance > 0.001D) {
                strafeDirection *= -1;
                Vec3 toward = new Vec3(toTarget.x, 0.0D, toTarget.z).normalize();
                Vec3 side = new Vec3(-toward.z, 0.0D, toward.x).scale(strafeDirection * 1.5D);
                Vec3 flank = target.position().subtract(toward.scale(2.1D)).add(side);
                getNavigation().moveTo(flank.x, target.getY(), flank.z, 0.88D);
                movementRefreshTicks = 0;
            }
        } else {
            // Circle toward a flank position at mid-range; do not re-path every tick.
            movementRefreshTicks++;
            if (movementRefreshTicks >= 24 || (getNavigation().isDone() && movementRefreshTicks >= 8)) {
                Vec3 toward = new Vec3(toTarget.x, 0.0D, toTarget.z).normalize();
                Vec3 side = new Vec3(-toward.z, 0.0D, toward.x).scale(strafeDirection * 2.0D);
                Vec3 flank = target.position().subtract(toward.scale(3.8D)).add(side);
                getNavigation().moveTo(flank.x, target.getY(), flank.z, 0.92D);
                movementRefreshTicks = 0;
            }
        }

        if (++chargeTimer >= StrangerRngController.CHARGE_INTERVAL_TICKS) {
            chargeTimer = 0;
            setCharge(getChargeCount() + 1);
            levelChargeFeedback();
            if (getChargeCount() >= 3) beginWindup(target);
        }
    }

    private void levelChargeFeedback() {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0D, getZ(),
                3, 0.12D, 0.35D, 0.12D, 0.004D);
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 0.35F, 0.8F + getChargeCount() * 0.12F);
    }

    private void beginWindup(Player target) {
        getNavigation().stop();
        movementRefreshTicks = 0;
        originPos = position();
        Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 originCenter = originPos.add(0.0D, getBbHeight() * 0.5D, 0.0D);
        Vec3 toward = targetCenter.subtract(originCenter);
        dashDirection = toward.lengthSqr() < 1.0E-6D ? getLookAngle().normalize() : toward.normalize();
        dashDistance = Math.min(StrangerRngController.MAX_DASH_DISTANCE, Math.max(1.0D, toward.length()));
        hitThisDash.clear();
        hitThisResolve.clear();
        dashPath.clear();
        dashPath.add(originPos);
        dashBlocked = false;
        selectAnomaly();
        setState(State.WINDUP, StrangerRngController.WINDUP_TICKS);
        level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 0.7F, 0.55F);
    }

    private void tickWindup(ServerLevel level) {
        getNavigation().stop();
        if (stateTicks % 4 == 0) emitLockedLine(level);
        if (--stateTicks <= 0) {
            dashDuration = StrangerRngController.rollDashDuration(getRandom());
            forwardTicks = Math.max(2, (dashDuration + 1) / 2);
            dashStep = 0;
            dashBlocked = false;
            entityData.set(DATA_ANOMALY_COLOR, anomaly.color());
            setState(State.DASH, dashDuration);
            level.playSound(null, blockPosition(), SoundEvents.GLASS_HIT,
                    SoundSource.HOSTILE, 0.9F, 0.65F);
        }
    }

    private void emitLockedLine(ServerLevel level) {
        int samples = Math.max(2, (int) Math.ceil(dashDistance));
        for (int i = 0; i <= samples; i++) {
            Vec3 point = originPos.add(dashDirection.scale(dashDistance * i / samples));
            BlockPos surface = BlockPos.containing(point.x, point.y, point.z);
            double groundY = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, surface).getY() + 0.08D;
            level.sendParticles(ParticleTypes.END_ROD, point.x, groundY, point.z,
                    1, 0.0D, 0.025D, 0.0D, 0.004D);
        }
    }

    private void tickDash(ServerLevel level) {
        getNavigation().stop();
        dashStep++;
        if (!dashBlocked && dashStep <= forwardTicks) {
            double progress = Math.min(1.0D, (double) dashStep / forwardTicks);
            Vec3 next = originPos.add(dashDirection.scale(dashDistance * progress));
            if (!tryMoveSafely(level, next, true)) dashBlocked = true;
        } else {
            int returnSteps = Math.max(1, dashDuration - forwardTicks);
            int returnStep = Math.max(0, dashStep - forwardTicks);
            double progress = Math.min(1.0D, (double) returnStep / returnSteps);
            Vec3 next = position().lerp(originPos, progress);
            if (!tryMoveSafely(level, next, false)) dashBlocked = true;
        }

        if (dashStep >= dashDuration) {
            Vec3 back = originPos.subtract(position());
            if (originPos.y >= level.getMinY() + 1.0D
                    && level.noCollision(this, getBoundingBox().move(back))) {
                setPos(originPos.x, originPos.y, originPos.z);
            }
            setDeltaMovement(Vec3.ZERO);
            emitLockedLine(level);
            setState(State.RESOLVE, StrangerRngController.RESOLVE_TICKS);
            resolveParticleTick = 0;
        }
    }

    /** Move in short collision-tested substeps so a fast dash cannot tunnel through a wall. */
    private boolean tryMoveSafely(ServerLevel level, Vec3 candidate, boolean canDamage) {
        Vec3 start = position();
        Vec3 total = candidate.subtract(start);
        int substeps = Math.max(1, (int) Math.ceil(total.length() / 0.45D));
        for (int i = 1; i <= substeps; i++) {
            Vec3 previous = position();
            Vec3 step = start.add(total.scale((double) i / substeps));
            if (step.y < level.getMinY() + 1.0D) return false;
            AABB candidateBox = getBoundingBox().move(step.subtract(previous));
            if (!level.noCollision(this, candidateBox)) return false;
            setPos(step.x, step.y, step.z);
            dashPath.add(position());
            if (canDamage) damageAlongDash(level, previous, position());
        }
        return true;
    }

    private void damageAlongDash(ServerLevel level, Vec3 from, Vec3 to) {
        double halfWidth = getBbWidth() * 0.5D + StrangerRngController.DASH_HIT_RADIUS;
        AABB sweep = new AABB(
                Math.min(from.x, to.x) - halfWidth,
                Math.min(from.y, to.y) - 0.1D,
                Math.min(from.z, to.z) - halfWidth,
                Math.max(from.x, to.x) + halfWidth,
                Math.max(from.y, to.y) + getBbHeight() + 0.1D,
                Math.max(from.z, to.z) + halfWidth);
        for (Player player : level.getEntitiesOfClass(Player.class, sweep, Player::isAlive)) {
            if (!hitThisDash.add(player.getUUID())) continue;
            if (player.hurtServer(level, anomalyDamageSource(), (float) StrangerRngController.DASH_DAMAGE)) {
                level.sendParticles(ParticleTypes.CRIT, player.getX(), player.getY() + 0.8D, player.getZ(),
                        7, 0.18D, 0.28D, 0.18D, 0.025D);
            }
        }
    }

    private void tickResolve(ServerLevel level) {
        if (++resolveParticleTick % 3 == 0 && !dashPath.isEmpty()) {
            int index = Math.min(dashPath.size() - 1,
                    (resolveParticleTick / 3) * Math.max(1, dashPath.size() / 4));
            Vec3 point = dashPath.get(index);
            level.sendParticles(ParticleTypes.END_ROD, point.x, point.y + 0.9D, point.z,
                    5, 0.22D, 0.35D, 0.22D, 0.008D);
        }
        if (--stateTicks <= 0) {
            resolveStoredPath(level);
            level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                    SoundSource.HOSTILE, 0.8F, 0.62F);
            resetCycle();
        }
    }

    private void resolveStoredPath(ServerLevel level) {
        for (Vec3 point : dashPath) {
            AABB area = new AABB(point.x - StrangerRngController.RESOLVE_HIT_RADIUS,
                    point.y - 0.1D, point.z - StrangerRngController.RESOLVE_HIT_RADIUS,
                    point.x + StrangerRngController.RESOLVE_HIT_RADIUS,
                    point.y + getBbHeight(), point.z + StrangerRngController.RESOLVE_HIT_RADIUS);
            for (Player player : level.getEntitiesOfClass(Player.class, area, Player::isAlive)) {
                if (!hitThisResolve.add(player.getUUID())) continue;
                if (player.hurtServer(level, anomalyDamageSource(), (float) StrangerRngController.RESOLVE_DAMAGE)) {
                    applyAnomalyEffect(player);
                    level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 0.8D, player.getZ(),
                            1, 0.0D, 0.0D, 0.0D, 0.0D);
                }
            }
        }
    }

    private DamageSource anomalyDamageSource() {
        return switch (anomaly) {
            case PHYSICAL -> damageSources().mobAttack(this);
            case FIRE -> damageSources().onFire();
            case MAGIC -> damageSources().magic();
        };
    }

    private void applyAnomalyEffect(Player player) {
        switch (anomaly) {
            case PHYSICAL -> {
                Vec3 away = player.position().subtract(position()).normalize();
                player.push(away.x * 0.35D, 0.10D, away.z * 0.35D);
            }
            case FIRE -> player.igniteForSeconds(3.0F);
            case MAGIC -> player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                    net.minecraft.world.effect.MobEffects.SLOWNESS, 40, 0), this);
        }
    }

    private void resetCycle() {
        setCharge(0);
        chargeTimer = 0;
        movementRefreshTicks = 0;
        hitThisDash.clear();
        hitThisResolve.clear();
        dashPath.clear();
        dashBlocked = false;
        entityData.set(DATA_ANOMALY_COLOR, StrangerRngController.Anomaly.PHYSICAL.color());
        setState(State.IDLE, 0);
    }

    private void playDespawnEffect(ServerLevel level) {
        if (despawnEffectPlayed) return;
        despawnEffectPlayed = true;
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.9D, getZ(),
                24, 0.35D, 0.7D, 0.35D, 0.018D);
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.8D, getZ(),
                10, 0.22D, 0.4D, 0.22D, 0.018D);
        level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK,
                SoundSource.HOSTILE, 0.7F, 0.5F);
        bossEvent.removeAllPlayers();
    }

    private void setAttribute(net.minecraft.core.Holder<Attribute> attribute, double value) {
        if (getAttribute(attribute) != null && Double.isFinite(value)) getAttribute(attribute).setBaseValue(value);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("stranger_state", getStateId());
        output.putInt("stranger_charge", getChargeCount());
        output.putInt("stranger_charge_timer", chargeTimer);
        output.putString("stranger_anomaly", anomaly.name());
        output.putInt("stranger_idle_ticks", idleTicks);
        output.putString("stranger_summoner", summonerId == null ? "" : summonerId.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        chargeTimer = Math.max(0, input.getIntOr("stranger_charge_timer", 0));
        setCharge(input.getIntOr("stranger_charge", 0));
        idleTicks = Math.max(0, input.getIntOr("stranger_idle_ticks", 0));
        try {
            anomaly = StrangerRngController.Anomaly.valueOf(
                    input.getStringOr("stranger_anomaly", StrangerRngController.Anomaly.PHYSICAL.name()));
        } catch (IllegalArgumentException ignored) {
            anomaly = StrangerRngController.Anomaly.PHYSICAL;
        }
        entityData.set(DATA_ANOMALY_COLOR, StrangerRngController.Anomaly.PHYSICAL.color());
        // Dash paths are transient: safely restart at IDLE after an entity reload.
        setState(State.IDLE, 0);
        String id = input.getStringOr("stranger_summoner", "");
        if (!id.isBlank()) {
            try { summonerId = UUID.fromString(id); }
            catch (IllegalArgumentException ignored) { summonerId = null; }
        }
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (reason != Entity.RemovalReason.UNLOADED_TO_CHUNK
                && reason != Entity.RemovalReason.UNLOADED_WITH_PLAYER
                && summonerId != null && level() instanceof ServerLevel serverLevel) {
            StrangerEncounterSavedData.get(serverLevel.getServer()).clear(summonerId, getUUID());
        }
        bossEvent.removeAllPlayers();
        super.remove(reason);
    }

    @Override
    public boolean canPickUpLoot() { return false; }

    public enum State { IDLE, WINDUP, DASH, RESOLVE }
}
