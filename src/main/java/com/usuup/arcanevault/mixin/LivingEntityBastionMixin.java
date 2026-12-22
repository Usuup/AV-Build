package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.BastionEnchantment;
import net.minecraft.server.level.ServerLevel;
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
    @ModifyVariable(method="actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",
            at=@At(value="STORE",ordinal=1),ordinal=0)
    private float arcanevault$reducePostMitigationDamage(float damage){
        LivingEntity entity=(LivingEntity)(Object)this;
        float reduced=BastionEnchantment.reduceDamage(entity,damage);
        this.arcanevault$pendingBastionHeal=BastionEnchantment.healingFor(damage,reduced);
        return reduced;
    }
    @Inject(method="actuallyHurt(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;F)V",at=@At("RETURN"))
    private void arcanevault$applyBastionHealing(ServerLevel level,DamageSource source,float damage,CallbackInfo ci){
        float healing=this.arcanevault$pendingBastionHeal;this.arcanevault$pendingBastionHeal=0.0F;
        LivingEntity entity=(LivingEntity)(Object)this;
        if(healing>0.0F&&entity.isAlive())entity.heal(healing);
    }
}
