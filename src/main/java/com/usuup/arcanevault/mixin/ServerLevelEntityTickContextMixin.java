package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonMobGriefingService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Tracks the entity currently being ticked so mob-griefing checks can be dimension-scoped. */
@Mixin(ServerLevel.class)
public abstract class ServerLevelEntityTickContextMixin {
    @Inject(method = "tickNonPassenger", at = @At("HEAD"))
    private void arcanevault$beginNonPassengerTick(Entity entity, CallbackInfo ci) {
        DungeonMobGriefingService.beginEntityTick(entity);
    }

    @Inject(method = "tickNonPassenger", at = @At("RETURN"))
    private void arcanevault$endNonPassengerTick(Entity entity, CallbackInfo ci) {
        DungeonMobGriefingService.endEntityTick(entity);
    }

    @Inject(method = "tickPassenger", at = @At("HEAD"))
    private void arcanevault$beginPassengerTick(Entity vehicle, Entity passenger, CallbackInfo ci) {
        DungeonMobGriefingService.beginEntityTick(passenger);
    }

    @Inject(method = "tickPassenger", at = @At("RETURN"))
    private void arcanevault$endPassengerTick(Entity vehicle, Entity passenger, CallbackInfo ci) {
        DungeonMobGriefingService.endEntityTick(passenger);
    }
}
