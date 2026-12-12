package com.usuup.arcanevault.mixin.compat;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.usuup.arcanevault.client.TalentTreeEndGatewayRenderer;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Optional Paginated Advancements adapter for its dynamically-sized advancement viewport. */
@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementTab", remap = false)
public abstract class PaginatedAdvancementTabPortalBackgroundMixin {
    private static final Identifier ARCANEVault_TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");

    @Shadow @Final private AdvancementNode root;

    private int arcanevault$portalWidth;
    private int arcanevault$portalHeight;
    private boolean arcanevault$portalRendered;

    @Inject(method = "render", at = @At("HEAD"), remap = false)
    private void arcanevault$beginRender(
            GuiGraphicsExtractor graphics, int startX, int startY, int endX, int endY, CallbackInfo ci) {
        // Mirror PaginatedAdvancements' own 9px/18px inset and dynamically computed viewport.
        int viewportLeft = startX + 9;
        int viewportTop = startY + 18;
        int scissorRight = endX - viewportLeft + 32;
        int scissorBottom = endY - viewportTop + 61;

        // render() translates the pose by viewportLeft/viewportTop after establishing its clip.
        this.arcanevault$portalWidth = Math.max(0, scissorRight - viewportLeft);
        this.arcanevault$portalHeight = Math.max(0, scissorBottom - viewportTop);
        this.arcanevault$portalRendered = false;
    }

    @Redirect(
            method = "render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
            ),
            remap = false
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
        if (!this.root.holder().id().equals(ARCANEVault_TALENT_ROOT)) {
            graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        if (this.arcanevault$portalRendered) {
            return;
        }
        this.arcanevault$portalRendered = true;

        // The tab's pose is already translated to the viewport origin. Nesting this
        // scissor intersects Paginated Advancements' clip and adapts to its live size.
        graphics.enableScissor(0, 0, this.arcanevault$portalWidth, this.arcanevault$portalHeight);
        TalentTreeEndGatewayRenderer.render(
                graphics, 0, 0, this.arcanevault$portalWidth, this.arcanevault$portalHeight);
        graphics.disableScissor();
    }
}
