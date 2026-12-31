package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.CombatEnchantmentKeys;
import com.usuup.arcanevault.CombatEnchantmentLevels;
import com.usuup.arcanevault.OathstrikeClientInput;
import com.usuup.arcanevault.OathstrikeService;
import com.usuup.arcanevault.OathvolleyClientInput;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public abstract class MinecraftOathstrikeLungeMixin {
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void arcanevault$handleOathvolleyOrLunge(CallbackInfoReturnable<Boolean> cir) {
        Minecraft client = (Minecraft) (Object) this;

        // Oathvolley has priority over the Iaido left-click binding.
        if (OathvolleyClientInput.tryHandleRapidFire(client)) {
            cir.setReturnValue(false);
            return;
        }

        if (client.player != null && client.hitResult != null
                && (client.hitResult.getType() == HitResult.Type.MISS
                || client.hitResult.getType() == HitResult.Type.ENTITY)
                && OathstrikeClientInput.isLungeBoundToLeftClick()
                && !client.player.isFallFlying()
                && CombatEnchantmentLevels.getLevel(client.player.getMainHandItem(), CombatEnchantmentKeys.IAIDO) > 0
                && !arcanevault$isCloseEntityTarget(client)) {
            OathstrikeClientInput.requestLungeFromLeftClick();
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "startUseItem", at = @At("HEAD"), cancellable = true)
    private void arcanevault$handleOathvolleyDirectionalAbility(CallbackInfo ci) {
        Minecraft client = (Minecraft) (Object) this;
        if (OathvolleyClientInput.tryHandleDirectionalAbility(client)) {
            ci.cancel();
        }
    }

    private static boolean arcanevault$isCloseEntityTarget(Minecraft client) {
        if (!(client.hitResult instanceof EntityHitResult hit) || client.player == null) {
            return false;
        }
        net.minecraft.world.entity.Entity target = hit.getEntity();
        double surfaceGap = target.distanceTo(client.player)
                - (target.getBbWidth() + client.player.getBbWidth()) * 0.5D;
        return OathstrikeService.isLungeTargetTooClose(surfaceGap);
    }
}
