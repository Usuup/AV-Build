package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonMobService;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Hides only managed UnboundDungeon nameplates when an opaque block obstructs the viewer's sightline. */
@Mixin(MobRenderer.class)
public abstract class DungeonMobNameplateVisibilityMixin {
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void arcanevault$hideDungeonNameplateBehindBlocks(
            Mob mob, double distanceToCameraSq, CallbackInfoReturnable<Boolean> cir) {
        if (!DungeonMobService.isManagedDungeonMob(mob)) return;
        Player viewer = Minecraft.getInstance().player;
        if (viewer == null || !DungeonMobService.canViewerSeeNameplate(viewer, mob)) {
            cir.setReturnValue(false);
        }
    }
}
