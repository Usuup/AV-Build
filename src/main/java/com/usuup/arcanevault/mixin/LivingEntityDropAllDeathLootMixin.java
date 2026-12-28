package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonRecoveryService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures player inventory immediately before vanilla enters its committed death-drop routine. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDropAllDeathLootMixin {
    @Inject(
            method = "die",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/entity/LivingEntity;dropAllDeathLoot(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/world/damagesource/DamageSource;)V",
                    shift = At.Shift.BEFORE
            )
    )
    private void arcanevault$captureDungeonDeath(DamageSource source, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            DungeonRecoveryService.captureDeathInventory(player, player.level());
        }
    }
}
