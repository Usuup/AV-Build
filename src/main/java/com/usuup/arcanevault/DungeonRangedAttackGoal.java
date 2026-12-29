package com.usuup.arcanevault;

import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.phys.Vec3;

import java.util.EnumSet;
import java.util.List;

/** Vanilla-style ranged combat for any managed UnboundDungeon mob species. */
public final class DungeonRangedAttackGoal extends Goal {
    private final Mob mob;
    private LivingEntity target;
    private int chargeTicks;
    private int attackCooldown;

    public DungeonRangedAttackGoal(Mob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    @Override
    public boolean canUse() {
        target = mob.getTarget();
        return hasRangedWeapon() && target != null && target.isAlive()
                && mob.distanceToSqr(target) > 20.25D;
    }

    @Override
    public boolean canContinueToUse() {
        return hasRangedWeapon() && target != null && target.isAlive()
                && target == mob.getTarget() && mob.distanceToSqr(target) > 9.0D;
    }

    @Override
    public void start() {
        chargeTicks = 0;
        attackCooldown = 0;
    }

    @Override
    public void stop() {
        target = null;
        chargeTicks = 0;
        mob.getNavigation().stop();
    }

    @Override
    public void tick() {
        if (target == null || !target.isAlive()) return;
        mob.getLookControl().setLookAt(target, 30.0F, 30.0F);
        boolean hasLineOfSight = mob.getSensing().hasLineOfSight(target);
        double distance = mob.distanceToSqr(target);
        if (distance > 225.0D || !hasLineOfSight) mob.getNavigation().moveTo(target, 1.0D);
        else mob.getNavigation().stop();

        if (attackCooldown > 0) {
            attackCooldown--;
            return;
        }
        if (!hasLineOfSight) {
            chargeTicks = 0;
            return;
        }

        ItemStack weapon = mob.getMainHandItem();
        boolean crossbow = weapon.is(Items.CROSSBOW);
        int drawDuration = crossbow ? CrossbowItem.getChargeDuration(weapon, mob) : 20;
        if (crossbow && CrossbowItem.isCharged(weapon)) drawDuration = 0;
        chargeTicks++;
        if (chargeTicks >= drawDuration) {
            fire(mob, target);
            chargeTicks = 0;
            attackCooldown = crossbow ? 40 : 20;
        }
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    private boolean hasRangedWeapon() {
        ItemStack weapon = mob.getMainHandItem();
        return weapon.is(Items.BOW) || weapon.is(Items.CROSSBOW);
    }

    static boolean fireForGameTest(Mob shooter, LivingEntity target) {
        return fire(shooter, target);
    }

    private static boolean fire(Mob shooter, LivingEntity target) {
        if (!(shooter.level() instanceof ServerLevel level) || target == null || !target.isAlive()) return false;
        ItemStack weapon = shooter.getMainHandItem();
        if (weapon.is(Items.BOW)) {
            AbstractArrow arrow = ProjectileUtil.getMobArrow(shooter, new ItemStack(Items.ARROW), 1.0F, weapon);
            Vec3 direction = target.getEyePosition().subtract(shooter.getEyePosition());
            double horizontal = direction.horizontalDistance();
            arrow.setPos(shooter.getX(), shooter.getEyeY() - 0.1D, shooter.getZ());
            // Reduce long-range hits like a laser while preserving a useful ranged threat.
            arrow.shoot(direction.x, direction.y + horizontal * 0.2D, direction.z, 1.6F, 8.0F);
            return level.addFreshEntity(arrow);
        }
        if (weapon.is(Items.CROSSBOW)) {
            if (!CrossbowItem.isCharged(weapon)) {
                weapon.set(DataComponents.CHARGED_PROJECTILES,
                        ChargedProjectiles.ofNonEmpty(List.of(new ItemStack(Items.ARROW))));
            }
            ((CrossbowItem) weapon.getItem()).performShooting(level, shooter, InteractionHand.MAIN_HAND,
                    weapon, 3.15F, 3.0F, target);
            return true;
        }
        return false;
    }
}
