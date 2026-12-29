package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonMobNameplateRenderer;
import com.usuup.arcanevault.DungeonMobService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Keeps the custom label primary while allowing vanilla mob-name text only on crosshair targeting. */
@Mixin(EntityRenderer.class)
public abstract class DungeonMobNameplateVisibilityMixin {
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void arcanevault$hideDungeonNameplateBehindBlocks(
            Entity entity, double distanceToCameraSq, CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof Mob mob && DungeonMobNameplateRenderer.hasDungeonNameplate(mob)) {
            cir.setReturnValue(DungeonMobService.shouldShowVanillaNameplateForDungeonMob(
                    mob, Minecraft.getInstance().crosshairPickEntity == entity));
        }
    }
}
