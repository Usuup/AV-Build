package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.HoardholdService;

import com.usuup.arcanevault.OathboundService;
import com.usuup.arcanevault.OathkeeperStage3Service;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityOathboundDeathMixin {
    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"))
    private void arcanevault$stashOathboundBeforeVanillaDeathDrops(ServerLevel level, DamageSource source,
                                                                  CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            // Void Arena snapshots every slot first; otherwise Soulbound would remove the Oathbound blade
            // from the inventory before the all-slot death snapshot can capture it.
            OathkeeperStage3Service.captureVoidArenaDeathInventory(player);
            OathboundService.captureSoulbound(player);
            HoardholdService.onDeath(player);
        }
    }

    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void arcanevault$awakenSamsaraBeforeFinalDeath(DamageSource source, CallbackInfo ci) {
        LivingEntity entity = (LivingEntity) (Object) this;
        if (entity.level().isClientSide()) return;
        if (OathkeeperStage3Service.interceptBossDeathForSamsara(entity)) {
            ci.cancel();
        }
    }
}
