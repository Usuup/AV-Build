package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonMobNameplateRenderer;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Prevents the vanilla targeted-name fallback from duplicating the custom Dungeon floating label. */
@Mixin(MobRenderer.class)
public abstract class DungeonMobNameplateVisibilityMixin {
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void arcanevault$hideDungeonNameplateBehindBlocks(
            Mob mob, double distanceToCameraSq, CallbackInfoReturnable<Boolean> cir) {
        if (DungeonMobNameplateRenderer.hasDungeonNameplate(mob)) cir.setReturnValue(false);
    }
}
