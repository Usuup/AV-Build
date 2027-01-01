package com.usuup.arcanevault;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.zombie.Zombie;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * Dedicated Stranger boss. Zombie is only the humanoid base and renderer-compatible
 * model; the vanilla zombie goals are replaced by this entity's own combat goals.
 */
public final class StrangerEntity extends Zombie {
    private int adaptationCooldown;

    public StrangerEntity(EntityType<? extends Zombie> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.12D, false));
        goalSelector.addGoal(7, new LookAtPlayerGoal(this, Player.class, 24.0F));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Copy the encounter-start equipment snapshot without mutating player stacks. */
    public void captureEquipment(Player player) {
        copySlot(player, EquipmentSlot.HEAD);
        copySlot(player, EquipmentSlot.CHEST);
        copySlot(player, EquipmentSlot.LEGS);
        copySlot(player, EquipmentSlot.FEET);
        copySlot(player, EquipmentSlot.MAINHAND);
        copySlot(player, EquipmentSlot.OFFHAND);
    }

    private void copySlot(Player player, EquipmentSlot slot) {
        ItemStack snapshot = player.getItemBySlot(slot).copy();
        setItemSlot(slot, snapshot);
        setDropChance(slot, 0.0F);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel serverLevel)) return;

        if (!serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            discard();
            return;
        }

        if (++adaptationCooldown < 100 || !(getTarget() instanceof Player target)) return;
        adaptationCooldown = 0;

        StrangerLearningSavedData.Profile profile =
                StrangerLearningSavedData.get(serverLevel.getServer()).profile(target.getUUID());

        // Adaptation is bounded and based only on combat behavior actually observed.
        double speed = 0.30D;
        double damage = 10.0D;
        double knockbackResistance = 0.65D;
        if (profile.rangedObservations() >= 8
                && profile.rangedObservations() > profile.meleeObservations() * 1.25D) {
            speed = 0.36D; // Close distance against a ranged-focused player.
        }
        if (profile.meleeObservations() >= 12
                && profile.meleeObservations() > profile.rangedObservations()) {
            damage = 11.0D; // Modest pressure increase against sustained melee.
        }
        if (profile.jumpObservations() >= 8) {
            knockbackResistance = 0.80D; // Reduce repeated jump knockback loops.
        }
        if (profile.parryObservations() >= 5) {
            speed = Math.min(speed, 0.32D); // More deliberate approach after repeated parries.
        }

        if (getAttribute(Attributes.MOVEMENT_SPEED) != null) {
            getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(speed);
        }
        if (getAttribute(Attributes.ATTACK_DAMAGE) != null) {
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(damage);
        }
        if (getAttribute(Attributes.KNOCKBACK_RESISTANCE) != null) {
            getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(knockbackResistance);
        }
    }

    @Override
    public boolean canPickUpLoot() {
        return false;
    }
}
