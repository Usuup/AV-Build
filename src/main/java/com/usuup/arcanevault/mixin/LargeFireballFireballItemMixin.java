package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.FireballItem;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces vanilla block-damaging LargeFireball behavior only for ArcaneVault's loot Fireball. */
@Mixin(LargeFireball.class)
public abstract class LargeFireballFireballItemMixin {
    @Inject(method = "onHitEntity", at = @At("HEAD"), cancellable = true)
    private void arcanevault$cancelDirectVanillaDamage(EntityHitResult hitResult, CallbackInfo ci) {
        if (((LargeFireball) (Object) this).getItem().is(FireballItem.INSTANCE)) ci.cancel();
    }

    @Inject(method = "onHit", at = @At("HEAD"), cancellable = true)
    private void arcanevault$detonateWhitelistedFireball(HitResult hitResult, CallbackInfo ci) {
        LargeFireball projectile = (LargeFireball) (Object) this;
        if (!projectile.getItem().is(FireballItem.INSTANCE)) return;
        FireballItem.detonate(projectile, hitResult);
        ci.cancel();
    }
}
