package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ElsewhereContent;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Applies the restrained charcoal-green Ashen Reflection fog only in Elsewhere. */
@Mixin(FogRenderer.class)
public abstract class ElsewhereFogMixin {
    @Inject(method = "setupFog", at = @At("RETURN"))
    private void arcanevault$applyAshenReflectionFog(
            Camera camera,
            int renderDistanceInChunks,
            DeltaTracker deltaTracker,
            float darkenWorldAmount,
            ClientLevel level,
            CallbackInfoReturnable<FogData> cir
    ) {
        if (!level.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) return;

        FogData fog = cir.getReturnValue();
        if (fog == null) return;

        float renderDistance = Math.max(32.0F, renderDistanceInChunks * 16.0F);
        fog.environmentalStart = Math.min(fog.environmentalStart, renderDistance * 0.18F);
        fog.environmentalEnd = Math.min(fog.environmentalEnd, renderDistance * 0.68F);
        fog.renderDistanceStart = Math.min(fog.renderDistanceStart, renderDistance * 0.42F);
        fog.renderDistanceEnd = Math.min(fog.renderDistanceEnd, renderDistance * 0.78F);
        fog.skyEnd = Math.min(fog.skyEnd, renderDistance * 0.82F);
        fog.cloudEnd = Math.min(fog.cloudEnd, renderDistance * 0.82F);
        fog.color.set(0.105F, 0.125F, 0.115F, 1.0F);
    }
}
