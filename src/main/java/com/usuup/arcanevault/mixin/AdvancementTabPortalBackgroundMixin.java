package com.usuup.arcanevault.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.usuup.arcanevault.client.TalentTreeEndGatewayRenderer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces only the Talent tree's tiled PNG background with the vanilla End Gateway pipeline. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabPortalBackgroundMixin {
    private static final Identifier ARCANEVault_TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static final Identifier ARCANEVault_TALENT_BACKGROUND =
            Identifier.fromNamespaceAndPath("arcanevault", "gui/advancements/talent_tree");

    @Shadow @Final private Identifier background;
    @Shadow @Final private AdvancementWidget root;

    private int arcanevault$windowLeft;
    private int arcanevault$windowTop;
    private boolean arcanevault$portalRendered;

    @Inject(method = "extractContents", at = @At("HEAD"))
    private void arcanevault$beginContents(
            GuiGraphicsExtractor graphics, int windowLeft, int windowTop, CallbackInfo ci) {
        this.arcanevault$windowLeft = windowLeft;
        this.arcanevault$windowTop = windowTop;
        this.arcanevault$portalRendered = false;
    }

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
            )
    )
    private void arcanevault$replaceTalentBackground(
            GuiGraphicsExtractor graphics,
            RenderPipeline pipeline,
            Identifier texture,
            int x,
            int y,
            float u,
            float v,
            int width,
            int height,
            int textureWidth,
            int textureHeight) {
        boolean isTalentBackground = this.root.getAdvancement().id().equals(ARCANEVault_TALENT_ROOT)
                && this.background.equals(ARCANEVault_TALENT_BACKGROUND)
                && texture.equals(this.background);

        if (!isTalentBackground) {
            graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        if (this.arcanevault$portalRendered) {
            return;
        }
        this.arcanevault$portalRendered = true;

        // Vanilla's Advancement window has a 234x113 content viewport inside its 252x140 frame.
        int left = this.arcanevault$windowLeft + 9;
        int top = this.arcanevault$windowTop + 18;
        int right = left + 234;
        int bottom = top + 113;

        // A nested scissor intersects the caller's clip and is restored immediately afterwards.
        graphics.enableScissor(left, top, right, bottom);
        TalentTreeEndGatewayRenderer.render(graphics, left, top, right, bottom);
        graphics.disableScissor();
    }
}
