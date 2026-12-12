package com.usuup.arcanevault.mixin.compat;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Optional Paginated Advancements adapter for the Talent tab's bookshelf-side background. */
@Mixin(targets = "de.dafuqs.paginatedadvancements.client.PaginatedAdvancementTab", remap = false)
public abstract class PaginatedAdvancementTabBookshelfBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static final Identifier TALENT_BACKGROUND =
            Identifier.fromNamespaceAndPath("arcanevault", "gui/advancements/talent_tree");
    private static final Identifier BOOKSHELF_SIDE_TEXTURE =
            Identifier.fromNamespaceAndPath("minecraft", "block/chiseled_bookshelf_empty");

    @Shadow @Final private AdvancementNode root;

    @Redirect(
            method = "render(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
            ),
            remap = false
    )
    private void arcanevault$useBookshelfSideTexture(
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
        if (this.root.holder().id().equals(TALENT_ROOT) && texture.equals(TALENT_BACKGROUND)) {
            graphics.blit(pipeline, BOOKSHELF_SIDE_TEXTURE,
                    x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
