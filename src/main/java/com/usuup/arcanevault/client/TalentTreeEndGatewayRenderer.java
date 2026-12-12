package com.usuup.arcanevault.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.TextureManager;

/**
 * Submits Minecraft's built-in animated End Gateway shader to the GUI render queue.
 * Callers are responsible for establishing the desired scissor region.
 */
public final class TalentTreeEndGatewayRenderer {
    private TalentTreeEndGatewayRenderer() {
    }

    public static void render(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1) {
        if (x1 <= x0 || y1 <= y0) {
            return;
        }

        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        AbstractTexture skyTexture = textureManager.getTexture(AbstractEndPortalRenderer.END_SKY_LOCATION);
        AbstractTexture portalTexture = textureManager.getTexture(AbstractEndPortalRenderer.END_PORTAL_LOCATION);
        TextureSetup textureSetup = TextureSetup.doubleTexture(
                skyTexture.getTextureView(),
                skyTexture.getSampler(),
                portalTexture.getTextureView(),
                portalTexture.getSampler()
        );

        graphics.fill(RenderPipelines.END_GATEWAY, textureSetup, x0, y0, x1, y1);
    }
}
