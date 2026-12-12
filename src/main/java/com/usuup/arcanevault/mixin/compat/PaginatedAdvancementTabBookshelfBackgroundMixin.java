package com.usuup.arcanevault.mixin.compat;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import com.usuup.arcanevault.ArcaneVault;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Optional Paginated Advancements adapter for the Talent tab Chiseled Bookshelf background. */
@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementTab", remap = false)
public abstract class PaginatedAdvancementTabBookshelfBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static final Identifier BOOKSHELF_TEXTURE =
            Identifier.withDefaultNamespace("textures/block/chiseled_bookshelf_empty.png");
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
    private void arcanevault$useBookshelfTexture(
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
            if (!arcanevault$loggedBackgroundReplacement) {
                ArcaneVault.LOGGER.info(
                        "[Talent background] Paginated Advancements redirect active: root={}, original={}, replacement={}, pipeline=GUI_TEXTURED",
                        this.root.holder().id(), texture, BOOKSHELF_TEXTURE, RenderPipelines.GUI_TEXTURED);
                arcanevault$loggedBackgroundReplacement = true;
            }
            graphics.blit(RenderPipelines.GUI_TEXTURED, BOOKSHELF_TEXTURE,
                    x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
