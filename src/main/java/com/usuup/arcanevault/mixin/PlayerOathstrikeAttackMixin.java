package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathstrikeService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Records every successful vanilla melee hit for the Oathstrike IV Whirlwind combo.
 */
@Mixin(Player.class)
public abstract class PlayerOathstrikeAttackMixin {
    @Inject(method = "attack(Lnet/minecraft/world/entity/Entity;)V", at = @At("HEAD"), cancellable = true)
    private void arcanevault$resolveCounterAttackBeforeVanillaHit(Entity target, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player && OathstrikeService.tryCounterAttack(player, target)) {
            ci.cancel();
        }
    }

    @Inject(
            method = "attackVisualEffects(Lnet/minecraft/world/entity/Entity;ZZZZF)V",
            at = @At("TAIL")
    )
    private void arcanevault$recordSuccessfulMeleeHit(Entity target, boolean criticalAttack,
                                                   boolean sweepAttack, boolean fullStrengthAttack,
                                                   boolean stabAttack, float magicBoost,
                                                   CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            OathstrikeService.onVanillaAttackVisual(player, target, sweepAttack);
        }
    }
}
