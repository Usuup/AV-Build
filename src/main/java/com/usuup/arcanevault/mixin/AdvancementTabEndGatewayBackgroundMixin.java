package com.usuup.arcanevault.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.usuup.arcanevault.ArcaneVault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Renders the animated vanilla End Gateway shader only behind the ArcaneVault Talent root tab. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabEndGatewayBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static boolean arcanevault$loggedBackgroundReplacement;

    @Shadow @Final private AdvancementWidget root;

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
            )
    )
    private void arcanevault$useEndGatewayBackground(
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
        if (this.root.getAdvancement().id().equals(TALENT_ROOT)) {
            var textureManager = Minecraft.getInstance().getTextureManager();
            var skyTexture = textureManager.getTexture(AbstractEndPortalRenderer.END_SKY_LOCATION);
            var portalTexture = textureManager.getTexture(AbstractEndPortalRenderer.END_PORTAL_LOCATION);
            var textureSetup = TextureSetup.doubleTexture(
                    skyTexture.getTextureView(),
                    skyTexture.getSampler(),
                    portalTexture.getTextureView(),
                    portalTexture.getSampler()
            );

            if (!arcanevault$loggedBackgroundReplacement) {
                ArcaneVault.LOGGER.info(
                        "[Talent background] AdvancementTab End Gateway shader active: root={}, pipeline={}, sky={}, portal={}",
                        this.root.getAdvancement().id(),
                        RenderPipelines.END_GATEWAY,
                        AbstractEndPortalRenderer.END_SKY_LOCATION,
                        AbstractEndPortalRenderer.END_PORTAL_LOCATION
                );
                arcanevault$loggedBackgroundReplacement = true;
            }

            // Keep the original panel rectangle and the extractor's active scissor.
            // END_GATEWAY uses the same two vanilla texture inputs as the block renderer.
            graphics.fill(RenderPipelines.END_GATEWAY, textureSetup, x, y, x + width, y + height);
            return;
        }

        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
