package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.BastionEnchantment;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(LivingEntity.class)
public abstract class LivingEntityBastionMixin {
    @Unique private float arcanevault$pendingBastionHeal;
    @Unique private float arcanevault$pendingBastionPrevented;
    @ModifyVariable(method="actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at=@At(value="STORE",ordinal=1),ordinal=0)
    private float arcanevault$reducePostMitigationDamage(float damage){
        LivingEntity entity=(LivingEntity)(Object)this;
        float reduced=BastionEnchantment.reduceDamage(entity,damage);
        int level=BastionEnchantment.getLevel(entity.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST));
        this.arcanevault$pendingBastionPrevented=Math.max(0.0F,damage-reduced);
        this.arcanevault$pendingBastionHeal=BastionEnchantment.healingFor(damage,reduced,level);
        return reduced;
    }
    @Inject(method="actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",at=@At("RETURN"))
    private void arcanevault$applyBastionFeedback(ServerLevel level,DamageSource source,float damage,CallbackInfo ci){
        float prevented=this.arcanevault$pendingBastionPrevented;
        float healing=this.arcanevault$pendingBastionHeal;
        this.arcanevault$pendingBastionPrevented=0.0F;
        this.arcanevault$pendingBastionHeal=0.0F;
        LivingEntity entity=(LivingEntity)(Object)this;
        if(prevented>0.0F&&entity.isAlive()){
            level.playSound(null,entity.blockPosition(),SoundEvents.SHIELD_BLOCK.value(),SoundSource.PLAYERS,0.55F,1.25F);
            level.sendParticles(ParticleTypes.ENCHANT,entity.getX(),entity.getY()+entity.getBbHeight()*0.55D,entity.getZ(),8,0.32D,0.35D,0.32D,0.02D);
        }
        if(healing>0.0F&&entity.isAlive()){
            float actual=Math.min(healing,entity.getMaxHealth()-entity.getHealth());
            if(actual>0.0F){
                entity.heal(actual);
                level.playSound(null,entity.blockPosition(),SoundEvents.EXPERIENCE_ORB_PICKUP.value(),SoundSource.PLAYERS,0.45F,1.45F);
                level.sendParticles(ParticleTypes.HAPPY_VILLAGER,entity.getX(),entity.getY()+entity.getBbHeight()*0.65D,entity.getZ(),6,0.25D,0.35D,0.25D,0.02D);
            }
        }
    }
}
