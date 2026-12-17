package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathboundService;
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
            OathboundService.captureSoulbound(player);
        }
    }
}
