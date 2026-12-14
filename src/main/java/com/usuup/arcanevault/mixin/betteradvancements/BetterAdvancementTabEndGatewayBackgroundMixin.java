package com.usuup.arcanevault.mixin.betteradvancements;

import betteradvancements.common.gui.BetterAdvancementTab;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.usuup.arcanevault.ArcaneVault;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Retains the Talent tree's End Gateway background in Better Advancements. */
@Mixin(value = BetterAdvancementTab.class, remap = false)
public abstract class BetterAdvancementTabEndGatewayBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/root");
    private static boolean arcanevault$loggedBackgroundReplacement;

    @Shadow
    @Final
    private AdvancementNode rootNode;

    @Redirect(
            method = "drawContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V",
                    remap = false
            ),
            remap = false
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
            int textureHeight
    ) {
        if (!TALENT_ROOT.equals(rootNode.holder().id())) {
            graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        AbstractTexture skyTexture =
                textureManager.getTexture(AbstractEndPortalRenderer.END_SKY_LOCATION);
        AbstractTexture portalTexture =
                textureManager.getTexture(AbstractEndPortalRenderer.END_PORTAL_LOCATION);
        TextureSetup textureSetup = TextureSetup.doubleTexture(
                skyTexture.getTextureView(),
                skyTexture.getSampler(),
                portalTexture.getTextureView(),
                portalTexture.getSampler()
        );

        if (!arcanevault$loggedBackgroundReplacement) {
            ArcaneVault.LOGGER.info(
                    "[Talent background] Better Advancements End Gateway shader active: root={}, pipeline={}, sky={}, portal={}",
                    rootNode.holder().id(),
                    RenderPipelines.END_GATEWAY,
                    AbstractEndPortalRenderer.END_SKY_LOCATION,
                    AbstractEndPortalRenderer.END_PORTAL_LOCATION
            );
            arcanevault$loggedBackgroundReplacement = true;
        }

        graphics.fill(
                RenderPipelines.END_GATEWAY,
                textureSetup,
                x,
                y,
                x + width,
                y + height
        );
    }
}
