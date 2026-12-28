package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonAtmosphereConfig;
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
        fog.color.set(DungeonAtmosphereConfig.FOG_COLOR_RED, DungeonAtmosphereConfig.FOG_COLOR_GREEN,
                DungeonAtmosphereConfig.FOG_COLOR_BLUE, 1.0F);
        fog.environmentalStart = DungeonAtmosphereConfig.ENVIRONMENTAL_FOG_START;
        fog.environmentalEnd = DungeonAtmosphereConfig.ENVIRONMENTAL_FOG_END;
        fog.renderDistanceStart = DungeonAtmosphereConfig.RENDER_DISTANCE_START;
        fog.renderDistanceEnd = DungeonAtmosphereConfig.RENDER_DISTANCE_END;
        fog.skyEnd = DungeonAtmosphereConfig.SKY_END;
        fog.cloudEnd = DungeonAtmosphereConfig.CLOUD_END;
    }
}
