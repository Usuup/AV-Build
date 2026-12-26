package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonDimensions;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Dark green, short-range atmosphere exclusive to ArcaneVault's Dungeon dimension. */
@Mixin(FogRenderer.class)
public abstract class DungeonFogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void arcanevault$applyDungeonFog(Camera camera, int renderDistanceInChunks, DeltaTracker deltaTracker,
                                                float darkenWorldAmount, ClientLevel level,
                                                CallbackInfoReturnable<FogData> cir) {
        if (level == null || !level.dimension().equals(DungeonDimensions.DUNGEON)) return;
        FogData fog = cir.getReturnValue();
        if (fog == null) return;
        fog.color.set(0.035F, 0.105F, 0.065F, 1.0F);
        fog.environmentalStart = 5.0F;
        fog.environmentalEnd = 42.0F;
        fog.renderDistanceStart = 42.0F;
        fog.renderDistanceEnd = 58.0F;
        fog.skyEnd = 42.0F;
        fog.cloudEnd = 42.0F;
    }
}
