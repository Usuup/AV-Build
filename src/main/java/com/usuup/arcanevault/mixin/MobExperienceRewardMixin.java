package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonMobService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Scales only the base reward of mobs marked as ArcaneVault Dungeon mobs. */
@Mixin(Mob.class)
public abstract class MobExperienceRewardMixin {
    @Inject(method = "getBaseExperienceReward", at = @At("RETURN"), cancellable = true)
    private void arcanevault$scaleDungeonMobExperience(ServerLevel level, CallbackInfoReturnable<Integer> cir) {
        Mob mob = (Mob) (Object) this;
        if (!DungeonMobService.isDungeonMobForExperienceMixin(mob)) return;
        int vanillaBase = cir.getReturnValueI();
        DungeonMobService.captureBaseExperienceForGameTest(vanillaBase);
        cir.setReturnValue(DungeonMobService.scaleDungeonExperienceForMixin(mob, vanillaBase));
    }
}
