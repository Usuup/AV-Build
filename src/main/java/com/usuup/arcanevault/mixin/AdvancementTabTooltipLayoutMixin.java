package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ArcaneVault;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

/**
 * Keeps ArcaneVault Talent descriptions in a predictable upper-left column.
 * The vanilla advancement tree and all non-ArcaneVault tabs retain their layout.
 */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabTooltipLayoutMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/root");

    @Shadow
    @Final
    private AdvancementWidget root;

    @ModifyArgs(
            method = "extractTooltips",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/screens/advancements/AdvancementWidget;extractHover(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIFIII)V"
            )
    )
    private void arcanevault$anchorTalentTooltip(Args args) {
        if (!TALENT_ROOT.equals(root.getAdvancement().id())) {
            return;
        }

        // Anchor the information panel near the upper-left edge and give it a
        // bounded width so long descriptions wrap downward instead of spreading
        // horizontally across the Advancement screen.
        args.set(4, 8);
        args.set(5, 8);
        args.set(6, 220);
    }
}
