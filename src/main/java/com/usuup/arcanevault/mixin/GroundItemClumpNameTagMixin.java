package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.GroundItemClumpLabelFormatter;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.EntityHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderer.class)
public abstract class GroundItemClumpNameTagMixin<T extends Entity, S extends EntityRenderState> {
    @Inject(method = "shouldShowName", at = @At("HEAD"), cancellable = true)
    private void arcanevault$showTargetedClumpName(T entity, double distanceToCameraSq,
                                                   CallbackInfoReturnable<Boolean> cir) {
        if (entity instanceof ItemEntity item
                && GroundItemClumpLabelFormatter.shouldDisplay(item, isCrosshairTarget(item), distanceToCameraSq)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getNameTag", at = @At("HEAD"), cancellable = true)
    private void arcanevault$formatTargetedClumpName(T entity, CallbackInfoReturnable<Component> cir) {
        if (entity instanceof ItemEntity item && isCrosshairTarget(item)) {
            Component label = GroundItemClumpLabelFormatter.format(item);
            if (label != null) cir.setReturnValue(label);
        }
    }

    private static boolean isCrosshairTarget(ItemEntity entity) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.hitResult instanceof EntityHitResult hit && hit.getEntity() == entity;
    }
}
