package com.usuup.arcanevault.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.client.AdvancementScreenLayout;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Fills the complete ArcaneVault Talent canvas with the vanilla End Gateway shader. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabEndGatewayBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/root");

    private static boolean arcanevault$loggedBackgroundReplacement;

    @Unique
    private boolean arcanevault$renderedFullTalentBackground;

    @Shadow
    @Final
    private AdvancementWidget root;

    @Inject(method = "extractContents", at = @At("HEAD"))
    private void arcanevault$resetTalentBackground(
            GuiGraphicsExtractor graphics, int windowLeft, int windowTop, CallbackInfo ci) {
        arcanevault$renderedFullTalentBackground = false;
    }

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
            int textureHeight
    ) {
        AdvancementHolder rootAdvancement = root.getAdvancement();
        if (!TALENT_ROOT.equals(rootAdvancement.id())) {
            graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        // Vanilla tiles the background many times; replace that loop with one full-canvas fill.
        if (arcanevault$renderedFullTalentBackground) {
            return;
        }
        arcanevault$renderedFullTalentBackground = true;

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
            Logger logger = ArcaneVault.LOGGER;
            logger.info(
                    "[Talent background] End Gateway shader active: root={}, pipeline={}, sky={}, portal={}",
                    rootAdvancement.id(),
                    RenderPipelines.END_GATEWAY,
                    AbstractEndPortalRenderer.END_SKY_LOCATION,
                    AbstractEndPortalRenderer.END_PORTAL_LOCATION
            );
            arcanevault$loggedBackgroundReplacement = true;
        }

        graphics.fill(
                RenderPipelines.END_GATEWAY,
                textureSetup,
                0,
                0,
                AdvancementScreenLayout.insideWidth(),
                AdvancementScreenLayout.insideHeight()
        );
    }
}
