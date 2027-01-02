package com.usuup.arcanevault;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.random.RandomGenerator;

/** Server-authoritative telegraphed attack state machine; no vanilla weapon goals. */
final class StrangerCombatGoal extends Goal {
    private enum State { APPROACH, WINDUP, DELAYED_IMPACT, RECOVERY }

    private final StrangerEntity boss;
    private State state = State.APPROACH;
    private StrangerRngController.AttackPattern pattern;
    private StrangerRngController.DamageFamily damageFamily;
    private Vec3 lockedTargetPosition = Vec3.ZERO;
    private Vec3 lockedDirection = Vec3.ZERO;
    private double attackRange;
    private double damageMultiplier;
    private int ticksRemaining;
    private int cooldownTicks;
    private int subHitCount;
    private java.util.UUID approachTargetId;
    private double preferredDistance = 3.25D;
    private double approachSpeed = 0.72D;
    private boolean hasPendingAttack;

    StrangerCombatGoal(StrangerEntity boss) {
        this.boss = boss;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        return boss.getTarget() instanceof Player target && target.isAlive()
                && target.level() == boss.level();
    }

    @Override
    public boolean canContinueToUse() {
        return boss.isAlive() && boss.getTarget() instanceof Player target && target.isAlive()
                && target.level() == boss.level() && boss.distanceToSqr(target) <= 48.0D * 48.0D;
    }

    @Override
    public void start() {
        state = State.APPROACH;
        cooldownTicks = 0;
        hasPendingAttack = false;
        approachTargetId = null;
        if (boss.getTarget() instanceof Player target) rollApproachProfile(target);
        boss.getNavigation().stop();
    }

    @Override
    public void stop() {
        boss.getNavigation().stop();
        state = State.APPROACH;
        ticksRemaining = 0;
        hasPendingAttack = false;
        approachTargetId = null;
    }

    @Override
    public void tick() {
        if (!(boss.level() instanceof ServerLevel level)
                || !(boss.getTarget() instanceof Player target) || !target.isAlive()) return;

        boss.getLookControl().setLookAt(target, 30.0F, 30.0F);
        if (cooldownTicks > 0) cooldownTicks--;

        switch (state) {
            case APPROACH -> tickApproach(level, target);
            case WINDUP -> tickWindup(level, target);
            case DELAYED_IMPACT -> {
                if (--ticksRemaining <= 0) executeAttack(level, target);
            }
            case RECOVERY -> {
                if (--ticksRemaining <= 0) {
                    state = State.APPROACH;
                    hasPendingAttack = false;
                    rollApproachProfile(target);
                }
            }
        }
    }

    private void rollApproachProfile(Player target) {
        RandomGenerator random = boss.nextRng();
        preferredDistance = boss.rngConfig().preferredAttackDistance().roll(random);
        approachSpeed = 0.72D * boss.rngConfig().movementSpeedMultiplier().roll(random);
        approachTargetId = target.getUUID();
    }

    private void tickApproach(ServerLevel level, Player target) {
        if (approachTargetId == null || !approachTargetId.equals(target.getUUID())) {
            rollApproachProfile(target);
            hasPendingAttack = false;
        }

        double distance = boss.distanceTo(target);
        if (distance > preferredDistance + 0.75D) {
            boss.getNavigation().moveTo(target, approachSpeed);
            return;
        }
        boss.getNavigation().stop();
        if (cooldownTicks > 0) return;

        // Select one attack and keep it while closing the distance; do not reroll each tick.
        if (!hasPendingAttack) {
            pattern = StrangerRngController.choose(boss.nextRng(), boss.rngConfig().attackPatterns());
            attackRange = switch (pattern) {
                case CONTACT -> boss.rngConfig().closeAttackReach().roll(boss.nextRng());
                case ARC -> new StrangerRngController.Range(2.5D, 6.5D).roll(boss.nextRng());
                case REFLECTED_LINE -> boss.rngConfig().longAttackReach().roll(boss.nextRng());
                case FAN -> new StrangerRngController.Range(3.5D, 10.0D).roll(boss.nextRng());
                case RING -> new StrangerRngController.Range(2.5D, 8.0D).roll(boss.nextRng());
                case DELAYED_POINT -> new StrangerRngController.Range(4.0D, 14.0D).roll(boss.nextRng());
            };
            hasPendingAttack = true;
        }

        if (distance > attackRange + 1.0D) {
            boss.getNavigation().moveTo(target, approachSpeed);
            return;
        }

        lockedTargetPosition = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        lockedDirection = lockedTargetPosition.subtract(
                boss.position().add(0.0D, boss.getBbHeight() * 0.5D, 0.0D)).normalize();
        damageMultiplier = boss.rngConfig().outgoingDamageMultiplier().roll(boss.nextRng());
        damageFamily = StrangerRngController.choose(boss.nextRng(), boss.rngConfig().damageFamilies());
        subHitCount = Math.max(1, Math.min(5, boss.rngConfig().subHitCount().rollInt(boss.nextRng())));
        ticksRemaining = Math.max(1, boss.rngConfig().attackWindupTicks().rollInt(boss.nextRng()));
        hasPendingAttack = false;
        state = State.WINDUP;
        telegraph(level, target);
    }

    private void tickWindup(ServerLevel level, Player target) {
        boss.getNavigation().stop();
        if (--ticksRemaining > 0) {
            if (ticksRemaining % 5 == 0) {
                level.sendParticles(ParticleTypes.END_ROD,
                        lockedTargetPosition.x, lockedTargetPosition.y, lockedTargetPosition.z,
                        4, 0.18D, 0.18D, 0.18D, 0.005D);
            }
            return;
        }

        if (pattern == StrangerRngController.AttackPattern.DELAYED_POINT) {
            ticksRemaining = 4;
            state = State.DELAYED_IMPACT;
        } else {
            executeAttack(level, target);
        }
    }

    private void telegraph(ServerLevel level, Player target) {
        level.sendParticles(ParticleTypes.END_ROD, boss.getX(), boss.getY() + 1.0D, boss.getZ(),
                12 + subHitCount * 2, 0.35D, 0.55D, 0.35D, 0.012D);
        level.sendParticles(ParticleTypes.CRIT, lockedTargetPosition.x, lockedTargetPosition.y,
                lockedTargetPosition.z, 8, 0.25D, 0.25D, 0.25D, 0.02D);
        boss.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.65F,
                (float) boss.rngConfig().soundPitch().roll(boss.nextRng()));
        level.playSound(null, target.blockPosition(), SoundEvents.GLASS_HIT,
                SoundSource.HOSTILE, 0.45F, 0.65F);
    }

    private void executeAttack(ServerLevel level, Player target) {
        if (state == State.RECOVERY) return;
        boss.getNavigation().stop();
        boolean hit = isInsideAttack(target);
        if (hit) {
            double baseDamage = boss.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
            double budgetScale = 0.72D + 0.28D * subHitCount;
            double damage = StrangerRngController.boundedDamage(
                    baseDamage * budgetScale, damageMultiplier, target.getMaxHealth(),
                    boss.rngConfig().maxAttackWindowHealthFraction());
            if (damage > 0.0D && target.hurtServer(level,
                    attackDamageSource(level), (float) damage)) {
                applyFamilyEffect(target);
                level.sendParticles(ParticleTypes.CRIT, target.getX(), target.getY() + 0.8D, target.getZ(),
                        subHitCount * 3, 0.25D, 0.35D, 0.25D, 0.04D);
            }
        } else {
            level.sendParticles(ParticleTypes.POOF, lockedTargetPosition.x, lockedTargetPosition.y,
                    lockedTargetPosition.z, 10, 0.35D, 0.2D, 0.35D, 0.02D);
        }

        level.playSound(null, boss.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.HOSTILE, 0.85F,
                (float) boss.rngConfig().soundPitch().roll(boss.nextRng()));
        cooldownTicks = Math.max(1, boss.rngConfig().attackCooldownTicks().rollInt(boss.nextRng()));
        ticksRemaining = Math.max(1, boss.rngConfig().attackRecoveryTicks().rollInt(boss.nextRng()));
        state = State.RECOVERY;
    }

    private boolean isInsideAttack(Player target) {
        Vec3 origin = boss.position().add(0.0D, boss.getBbHeight() * 0.5D, 0.0D);
        Vec3 targetCenter = target.position().add(0.0D, target.getBbHeight() * 0.5D, 0.0D);
        Vec3 toTarget = targetCenter.subtract(origin);
        double distance = toTarget.length();
        if (distance > attackRange + target.getBbWidth() * 0.5D) return false;
        if (distance < 1.0E-5D) return true;
        Vec3 direction = toTarget.normalize();
        double facing = lockedDirection.dot(direction);

        return switch (pattern) {
            case CONTACT -> distance <= attackRange && boss.hasLineOfSight(target);
            case ARC -> distance <= attackRange && facing >= 0.25D;
            case REFLECTED_LINE -> distanceToSegment(targetCenter, origin,
                    origin.add(lockedDirection.scale(attackRange))) <= target.getBbWidth() + 0.65D;
            case FAN -> distance <= attackRange && facing >= 0.62D;
            case RING -> Math.abs(distance - attackRange * 0.68D) <= 1.35D;
            case DELAYED_POINT -> targetCenter.distanceTo(lockedTargetPosition) <= 2.5D;
        };
    }

    private DamageSource attackDamageSource(ServerLevel level) {
        return switch (damageFamily) {
            case PHYSICAL -> level.damageSources().mobAttack(boss);
            case PROJECTILE -> level.damageSources().source(DamageTypes.MOB_PROJECTILE, boss);
            case ELEMENTAL -> level.damageSources().source(DamageTypes.DRAGON_BREATH, boss);
            case ENVIRONMENTAL -> level.damageSources().source(DamageTypes.STALAGMITE, boss);
            case ARMOR_PIERCING_MAGIC -> level.damageSources().sonicBoom(boss);
        };
    }

    private void applyFamilyEffect(Player target) {
        Vec3 away = target.position().subtract(boss.position()).normalize();
        switch (damageFamily) {
            case PHYSICAL -> target.push(away.x * 0.48D, 0.12D, away.z * 0.48D);
            case PROJECTILE -> target.push(away.x * 0.28D, 0.06D, away.z * 0.28D);
            case ELEMENTAL -> target.igniteForSeconds(2.0F);
            case ENVIRONMENTAL -> target.push(-away.x * 0.35D, 0.08D, -away.z * 0.35D);
            case ARMOR_PIERCING_MAGIC -> target.addEffect(
                    new MobEffectInstance(MobEffects.SLOWNESS,
                            (int) Math.max(1L, Math.round(boss.rngConfig().statusDurationSeconds().roll(boss.nextRng()) * 20.0D)), 0), boss);
        }
    }

    private static double distanceToSegment(Vec3 point, Vec3 start, Vec3 end) {
        Vec3 segment = end.subtract(start);
        double lengthSquared = segment.lengthSqr();
        if (lengthSquared < 1.0E-8D) return point.distanceTo(start);
        double t = Math.max(0.0D, Math.min(1.0D, point.subtract(start).dot(segment) / lengthSquared));
        return point.distanceTo(start.add(segment.scale(t)));
    }
}
