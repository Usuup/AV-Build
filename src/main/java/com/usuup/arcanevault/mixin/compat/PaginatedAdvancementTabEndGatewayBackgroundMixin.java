package com.usuup.arcanevault.mixin.compat;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.usuup.arcanevault.ArcaneVault;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.blockentity.AbstractEndPortalRenderer;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Optional Paginated Advancements adapter for the Talent tab End Gateway background. */
@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementTab", remap = false)
public abstract class PaginatedAdvancementTabEndGatewayBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static boolean arcanevault$loggedBackgroundReplacement;

    @Shadow @Final private AdvancementNode root;

    @Redirect(
            method = "render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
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
            int textureHeight) {
        if (this.root.holder().id().equals(TALENT_ROOT)) {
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
                        "[Talent background] Paginated Advancements End Gateway shader active: root={}, pipeline={}, sky={}, portal={}",
                        this.root.holder().id(),
                        RenderPipelines.END_GATEWAY,
                        AbstractEndPortalRenderer.END_SKY_LOCATION,
                        AbstractEndPortalRenderer.END_PORTAL_LOCATION
                );
                arcanevault$loggedBackgroundReplacement = true;
            }

            graphics.fill(RenderPipelines.END_GATEWAY, textureSetup, x, y, x + width, y + height);
            return;
        }

        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
