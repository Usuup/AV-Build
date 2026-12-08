package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.LeylineXpAccounting;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Counts orb XP before Mending repairs eligible equipment.
 * Only the remaining XP that vanilla later awards to the player is deduplicated.
 */
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbLeylineMixin {
    @Inject(method = "repairPlayerItems", at = @At("HEAD"))
    private void arcanevault$beforeMending(ServerPlayer player, int amount,
                                           CallbackInfoReturnable<Integer> cir) {
        LeylineXpAccounting.onExperienceOrbPickup(player, amount);
    }

    @Inject(method = "repairPlayerItems", at = @At("RETURN"))
    private void arcanevault$captureMendingRemainder(ServerPlayer player, int amount,
                                                      CallbackInfoReturnable<Integer> cir) {
        LeylineXpAccounting.captureOrbRemainder(player, cir.getReturnValueI());
    }

    @Inject(method = "playerTouch", at = @At("RETURN"))
    private void arcanevault$clearOrbState(Player player, CallbackInfo ci) {
        LeylineXpAccounting.clearOrbPickup(player);
    }
}
