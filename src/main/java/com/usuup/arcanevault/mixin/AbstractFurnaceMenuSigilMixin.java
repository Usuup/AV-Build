package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathkeeperFinalForgingService;
import net.minecraft.world.inventory.AbstractFurnaceMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Registers vanilla furnace input containers so only their ingredient slot is guarded. */
@Mixin(AbstractFurnaceMenu.class)
public abstract class AbstractFurnaceMenuSigilMixin {
    @Inject(method = "<init>", at = @At("RETURN"))
    private void arcanevault$registerInputContainer(CallbackInfo ci) {
        OathkeeperFinalForgingService.registerFurnaceContainer(
                ((AbstractFurnaceMenuAccessor) this).arcanevault$getContainer());
    }
}
