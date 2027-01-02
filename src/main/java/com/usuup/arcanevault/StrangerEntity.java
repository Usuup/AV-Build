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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

import java.util.Random;
import java.util.UUID;
import java.util.random.RandomGenerator;

public final class StrangerEntity extends Monster {
    private static final EntityDataAccessor<Integer> DATA_PHASE =
            SynchedEntityData.defineId(StrangerEntity.class, EntityDataSerializers.INT);
    private static final int IDLE_DESPAWN_TICKS = 6000;
    private static final long RNG_STREAM_STEP = 0x9E3779B97F4A7C15L;

    private final ServerBossEvent bossEvent = new ServerBossEvent(UUID.randomUUID(),
            Component.literal("The Stranger"), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.PROGRESS);
    private Phase phase = Phase.REFLECTION;
    private UUID summonerId;
    private long encounterSeed;
    private long rngRollIndex;
    private int idleTicks;
    private boolean despawnEffectPlayed;

    public StrangerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        encounterSeed = level.getRandom().nextLong();
        setPersistenceRequired();
        setCanPickUpLoot(false);
        setAttribute(Attributes.SCALE, rngConfig().bodyScale().roll(nextRng()));
        setAttribute(Attributes.MOVEMENT_SPEED, 0.30D * rngConfig().movementSpeedMultiplier().roll(nextRng()));
        bossEvent.setPlayBossMusic(false);
        bossEvent.setCreateWorldFog(false);
        bossEvent.setDarkenScreen(false);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_PHASE, Phase.REFLECTION.ordinal());
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new StrangerCombatGoal(this));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    public StrangerRngController.Config rngConfig() {
        return StrangerRngController.DEFAULT;
    }

    /** Each roll receives its own deterministic substream from the encounter seed. */
    public RandomGenerator nextRng() {
        return new Random(encounterSeed + RNG_STREAM_STEP * rngRollIndex++);
    }

    public void setSummonerId(UUID id) {
        summonerId = id;
    }

    public UUID getSummonerId() {
        return summonerId;
    }

    public Phase getPhase() {
        int ordinal = entityData.get(DATA_PHASE);
        Phase[] phases = Phase.values();
        return ordinal >= 0 && ordinal < phases.length ? phases[ordinal] : phase;
    }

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
                glassBase.getZ() + 0.5D, 34, 0.28D, 0.75D, 0.28D, 0.018D);
        level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.0D, getZ(),
                18, 0.25D, 0.6D, 0.25D, 0.035D);
        level.playSound(null, glassBase, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 0.9F, 0.65F);
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 0.7F, 0.55F);
    }

    private void playPhaseEffect(ServerLevel level) {
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 1.0D, getZ(),
                28, 0.42D, 0.8D, 0.42D, 0.025D);
        level.sendParticles(ParticleTypes.CRIT, getX(), getY() + 1.0D, getZ(),
                20, 0.5D, 0.7D, 0.5D, 0.045D);
        level.playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME,
                SoundSource.HOSTILE, 0.85F, phase == Phase.TRUE_STRANGER ? 0.48F : 0.72F);
    }

    private void playDespawnEffect(ServerLevel level) {
        if (despawnEffectPlayed) return;
        despawnEffectPlayed = true;
        level.sendParticles(ParticleTypes.END_ROD, getX(), getY() + 0.9D, getZ(),
                38, 0.45D, 0.85D, 0.45D, 0.025D);
        level.sendParticles(ParticleTypes.SMOKE, getX(), getY() + 0.8D, getZ(),
                16, 0.3D, 0.55D, 0.3D, 0.025D);
        level.playSound(null, blockPosition(), SoundEvents.GLASS_BREAK,
                SoundSource.HOSTILE, 0.75F, 0.5F);
        bossEvent.removeAllPlayers();
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.is(DamageTypes.FELL_OUT_OF_WORLD) || source.is(DamageTypes.GENERIC_KILL)) {
            return super.hurtServer(level, source, amount);
        }
        if (!Float.isFinite(amount) || amount <= 0.0F) return false;
        double multiplier = rngConfig().incomingDamageMultiplier().roll(nextRng());
        double capped = Math.min(amount * multiplier, getMaxHealth() * 0.20D);
        return super.hurtServer(level, source, (float) Math.max(0.0D, capped));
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
        bossEvent.setProgress((float) Math.max(0.0D, Math.min(1.0D, getHealth() / getMaxHealth())));
    }

    void updatePhase(ServerLevel level) {
        double ratio = getHealth() / Math.max(1.0D, getMaxHealth());
        Phase next = ratio > 0.66D ? Phase.REFLECTION
                : ratio > 0.33D ? Phase.ANOMALY : Phase.TRUE_STRANGER;
        if (next == phase) return;

        phase = next;
        entityData.set(DATA_PHASE, phase.ordinal());
        bossEvent.setColor(switch (phase) {
            case REFLECTION -> BossEvent.BossBarColor.PURPLE;
            case ANOMALY -> BossEvent.BossBarColor.PINK;
            case TRUE_STRANGER -> BossEvent.BossBarColor.RED;
        });
        bossEvent.setName(Component.literal(switch (phase) {
            case REFLECTION -> "The Stranger";
            case ANOMALY -> "The Stranger — Fracture";
            case TRUE_STRANGER -> "The Stranger — Unbound";
        }));
        playPhaseEffect(level);
    }

    void setAttribute(net.minecraft.core.Holder<Attribute> attribute, double value) {
        if (getAttribute(attribute) != null && Double.isFinite(value)) {
            getAttribute(attribute).setBaseValue(value);
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putString("stranger_phase", phase.name());
        output.putInt("stranger_idle_ticks", idleTicks);
        output.putLong("stranger_rng_seed", encounterSeed);
        output.putLong("stranger_rng_roll_index", rngRollIndex);
        output.putString("stranger_summoner", summonerId == null ? "" : summonerId.toString());
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        try {
            phase = Phase.valueOf(input.getStringOr("stranger_phase", Phase.REFLECTION.name()));
        } catch (IllegalArgumentException ignored) {
            phase = Phase.REFLECTION;
        }
        entityData.set(DATA_PHASE, phase.ordinal());
        idleTicks = Math.max(0, input.getIntOr("stranger_idle_ticks", 0));
        encounterSeed = input.getLongOr("stranger_rng_seed", encounterSeed);
        rngRollIndex = Math.max(0L, input.getLongOr("stranger_rng_roll_index", 0L));
        String id = input.getStringOr("stranger_summoner", "");
        if (!id.isBlank()) {
            try {
                summonerId = UUID.fromString(id);
            } catch (IllegalArgumentException ignored) {
                summonerId = null;
            }
        }
        bossEvent.setColor(switch (phase) {
            case REFLECTION -> BossEvent.BossBarColor.PURPLE;
            case ANOMALY -> BossEvent.BossBarColor.PINK;
            case TRUE_STRANGER -> BossEvent.BossBarColor.RED;
        });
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
    public boolean canPickUpLoot() {
        return false;
    }

    public enum Phase {
        REFLECTION, ANOMALY, TRUE_STRANGER
    }
}
