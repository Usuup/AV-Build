package com.usuup.arcanevault.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import net.minecraft.client.renderer.RenderPipelines;
import com.usuup.arcanevault.ArcaneVault;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Replaces only the ArcaneVault Talent root tab's background with the vanilla Chiseled Bookshelf texture. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabBookshelfBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static final Identifier BOOKSHELF_TEXTURE =
            Identifier.withDefaultNamespace("textures/block/chiseled_bookshelf_empty.png");
    private static boolean arcanevault$loggedBackgroundReplacement;

    @Shadow @Final private AdvancementWidget root;

    @Redirect(
            method = "extractContents",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
            )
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
        if (this.root.getAdvancement().id().equals(TALENT_ROOT)) {
            if (!arcanevault$loggedBackgroundReplacement) {
                ArcaneVault.LOGGER.info(
                        "[Talent background] AdvancementTab redirect active: root={}, original={}, replacement={}, pipeline=GUI_TEXTURED",
                        this.root.getAdvancement().id(), texture, BOOKSHELF_TEXTURE, RenderPipelines.GUI_TEXTURED);
                arcanevault$loggedBackgroundReplacement = true;
            }
            graphics.blit(RenderPipelines.GUI_TEXTURED, BOOKSHELF_TEXTURE,
                    x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
