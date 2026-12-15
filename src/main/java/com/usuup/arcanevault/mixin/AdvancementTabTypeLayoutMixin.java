package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.client.AdvancementScreenLayout;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Moves vanilla Advancement tabs to the resized window edges and keeps hitboxes on the rendered geometry. */
@Mixin(AdvancementTabType.class)
public abstract class AdvancementTabTypeLayoutMixin {
    @Shadow @Final private int width;
    @Shadow @Final private int height;

    @Shadow public abstract int getX(int index);
    @Shadow public abstract int getY(int index);

    @ModifyConstant(method = "getX", constant = @Constant(intValue = 248))
    private int arcanevault$moveRightTabs(int original) {
        return AdvancementScreenLayout.windowWidth() - 4;
    }

    @ModifyConstant(method = "getY", constant = @Constant(intValue = 136))
    private int arcanevault$moveBottomTabs(int original) {
        return AdvancementScreenLayout.windowHeight() - 4;
    }

    /**
     * Vanilla's mouseClicked path can pass an origin that is offset from the
     * frame origin. Rebuild the test from the active screen's exact left/top
     * and the same dynamic getX/getY values used by extractTab.
     */
    @Inject(method = "isMouseOver(IIIDD)Z", at = @At("HEAD"), cancellable = true)
    private void arcanevault$hitTestRenderedTabBounds(
            int ignoredX,
            int ignoredY,
            int index,
            double mouseX,
            double mouseY,
            CallbackInfoReturnable<Boolean> cir
    ) {
        if (Minecraft.getInstance().gui.screen() instanceof AdvancementsScreen screen) {
            AdvancementsScreenAccessor accessor = (AdvancementsScreenAccessor) screen;
            int tabLeft = accessor.arcanevault$getLeftPos() + this.getX(index);
            int tabTop = accessor.arcanevault$getTopPos() + this.getY(index);
            cir.setReturnValue(
                    mouseX >= tabLeft && mouseX < tabLeft + this.width
                            && mouseY >= tabTop && mouseY < tabTop + this.height
            );
        }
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
