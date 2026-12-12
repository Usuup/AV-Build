package com.usuup.arcanevault.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Uses the vanilla Bookshelf block's side texture only for the ArcaneVault Talent tab. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabBookshelfBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static final Identifier TALENT_BACKGROUND =
            Identifier.fromNamespaceAndPath("arcanevault", "gui/advancements/talent_tree");
    private static final Identifier BOOKSHELF_SIDE_TEXTURE =
            Identifier.fromNamespaceAndPath("minecraft", "block/chiseled_bookshelf_empty");

    @Shadow @Final private Identifier background;
    @Shadow @Final private AdvancementWidget root;

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
            )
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
        if (this.root.getAdvancement().id().equals(TALENT_ROOT)
                && this.background.equals(TALENT_BACKGROUND)
                && texture.equals(this.background)) {
            graphics.blit(pipeline, BOOKSHELF_SIDE_TEXTURE,
                    x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
