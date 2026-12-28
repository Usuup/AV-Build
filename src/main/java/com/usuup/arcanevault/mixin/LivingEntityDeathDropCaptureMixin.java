package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonRecoveryService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Captures inventory only after vanilla confirms that a totem did not prevent the death. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDeathDropCaptureMixin {
    @Inject(method = "checkTotemDeathProtection", at = @At("RETURN"))
    private void arcanevault$captureAfterTotemCheck(DamageSource killingDamage, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() && (Object) this instanceof ServerPlayer player) {
            DungeonRecoveryService.captureDeathInventory(player, player.level());
        }
    }
}
