package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.client.AdvancementScreenLayout;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Moves vanilla Advancement tabs to the resized window edges and expands their capacity. */
@Mixin(AdvancementTabType.class)
public abstract class AdvancementTabTypeLayoutMixin {
    @ModifyConstant(method = "getX", constant = @Constant(intValue = 248))
    private int arcanevault$moveRightTabs(int original) {
        return AdvancementScreenLayout.windowWidth() - 4;
    }

    @ModifyConstant(method = "getY", constant = @Constant(intValue = 136))
    private int arcanevault$moveBottomTabs(int original) {
        return AdvancementScreenLayout.windowHeight() - 4;
    }

    @Inject(method = "getMax", at = @At("HEAD"), cancellable = true)
    private void arcanevault$dynamicTabCapacity(CallbackInfoReturnable<Integer> cir) {
        AdvancementTabType type = (AdvancementTabType) (Object) this;
        cir.setReturnValue(AdvancementScreenLayout.maxTabs(type));
    }

    @Redirect(
            method = "extractRenderState",
            at = @At(
                    value = "FIELD",
                    target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementTabType;max:I",
                    opcode = Opcodes.GETFIELD
            )
    )
    private int arcanevault$useDynamicLastTabIndex(AdvancementTabType type) {
        return type.getMax();
    }
}
