package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonRecoveryService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures player inventory only after vanilla has committed to the actual death-drop path. */
@Mixin(LivingEntity.class)
public abstract class LivingEntityDropAllDeathLootMixin {
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void arcanevault$captureDungeonDeath(ServerLevel level, DamageSource source, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            DungeonRecoveryService.captureDeathInventory(player, level);
        }
    }
}
