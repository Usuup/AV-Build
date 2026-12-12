package com.usuup.arcanevault.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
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

/** Replaces only the ArcaneVault Talent root tab's background with the vanilla bookshelf side texture. */
@Mixin(AdvancementTab.class)
public abstract class AdvancementTabBookshelfBackgroundMixin {
    private static final Identifier TALENT_ROOT =
            Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
    private static final Identifier BOOKSHELF_SIDE_TEXTURE =
            Identifier.fromNamespaceAndPath("minecraft", "block/chiseled_bookshelf_side");
    private static boolean arcanevault$loggedBackgroundReplacement;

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
        if (this.root.getAdvancement().id().equals(TALENT_ROOT)) {
            if (!arcanevault$loggedBackgroundReplacement) {
                ArcaneVault.LOGGER.info(
                        "[Talent background] AdvancementTab redirect active: root={}, original={}, replacement={}",
                        this.root.getAdvancement().id(), texture, BOOKSHELF_SIDE_TEXTURE);
                arcanevault$loggedBackgroundReplacement = true;
            }
            graphics.blit(pipeline, BOOKSHELF_SIDE_TEXTURE,
                    x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
    }
}
