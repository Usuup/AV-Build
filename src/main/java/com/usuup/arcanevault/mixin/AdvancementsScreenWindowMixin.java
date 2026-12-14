package com.usuup.arcanevault.mixin;

import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.usuup.arcanevault.client.AdvancementScreenLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Expands the vanilla Advancement window and tiles its frame without stretching the corners. */
@Mixin(AdvancementsScreen.class)
public abstract class AdvancementsScreenWindowMixin {
    @ModifyConstant(method = "repositionElements", constant = @Constant(intValue = 252))
    private int arcanevault$dynamicWindowWidth(int original) {
        return AdvancementScreenLayout.windowWidth();
    }

    @ModifyConstant(method = "repositionElements", constant = @Constant(intValue = 140))
    private int arcanevault$dynamicWindowHeight(int original) {
        return AdvancementScreenLayout.windowHeight();
    }

    @ModifyConstant(method = "mouseClicked", constant = @Constant(intValue = 252))
    private int arcanevault$dynamicClickWindowWidth(int original) {
        return AdvancementScreenLayout.windowWidth();
    }

    @ModifyConstant(method = "mouseClicked", constant = @Constant(intValue = 140))
    private int arcanevault$dynamicClickWindowHeight(int original) {
        return AdvancementScreenLayout.windowHeight();
    }

    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 234))
    private int arcanevault$dynamicEmptyInsideWidth(int original) {
        return AdvancementScreenLayout.insideWidth();
    }

    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 113))
    private int arcanevault$dynamicEmptyInsideHeight(int original) {
        return AdvancementScreenLayout.insideHeight();
    }

    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 117))
    private int arcanevault$dynamicEmptyCenterX(int original) {
        return AdvancementScreenLayout.insideWidth() / 2;
    }

    @ModifyConstant(method = "extractInside", constant = @Constant(intValue = 56))
    private int arcanevault$dynamicEmptyCenterY(int original) {
        return AdvancementScreenLayout.insideHeight() / 2;
    }

    @Redirect(
            method = "extractWindow",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;blit(Lcom/mojang/renderpearl/api/pipeline/RenderPipeline;Lnet/minecraft/resources/Identifier;IIFFIIII)V"
            )
    )
    private void arcanevault$drawNineSliceWindow(
            GuiGraphicsExtractor graphics,
            RenderPipeline pipeline,
            Identifier texture,
            int x,
            int y,
            float u,
            float v,
            int vanillaWidth,
            int vanillaHeight,
            int textureWidth,
            int textureHeight
    ) {
        int width = AdvancementScreenLayout.windowWidth();
        int height = AdvancementScreenLayout.windowHeight();
        int corner = AdvancementScreenLayout.FRAME_CORNER_SIZE;
        // The source frame is always the vanilla 252x140 region in a 256x256 atlas.
        // Destination dimensions may grow, but source UVs must never grow with them.
        final float rightU = u + 252 - corner;
        final float bottomV = v + 140 - corner;
        int edgeTile = AdvancementScreenLayout.BACKGROUND_TILE_SIZE;

        if (width < corner * 2 || height < corner * 2) {
            graphics.blit(pipeline, texture, x, y, u, v, width, height, textureWidth, textureHeight);
            return;
        }

        // Four fixed-size corners.
        graphics.blit(pipeline, texture, x, y, u, v, corner, corner, textureWidth, textureHeight);
        graphics.blit(pipeline, texture, x + width - corner, y, rightU, v,
                corner, corner, textureWidth, textureHeight);
        graphics.blit(pipeline, texture, x, y + height - corner, u, bottomV,
                corner, corner, textureWidth, textureHeight);
        graphics.blit(pipeline, texture, x + width - corner, y + height - corner,
                rightU, bottomV, corner, corner, textureWidth, textureHeight);

        // Tile the top and bottom strips; never stretch the pixel-art border.
        for (int dx = 0; dx < width - corner * 2; dx += edgeTile) {
            int tileWidth = Math.min(edgeTile, width - corner * 2 - dx);
            graphics.blit(pipeline, texture, x + corner + dx, y, u + corner, v,
                    tileWidth, corner, textureWidth, textureHeight);
            graphics.blit(pipeline, texture, x + corner + dx, y + height - corner,
                    u + corner, bottomV, tileWidth, corner, textureWidth, textureHeight);
        }

        // Tile the left and right strips. The transparent center is left untouched
        // so the Advancement tree and its background remain visible underneath.
        for (int dy = 0; dy < height - corner * 2; dy += edgeTile) {
            int tileHeight = Math.min(edgeTile, height - corner * 2 - dy);
            graphics.blit(pipeline, texture, x, y + corner + dy, u, v + corner,
                    corner, tileHeight, textureWidth, textureHeight);
            graphics.blit(pipeline, texture, x + width - corner, y + corner + dy,
                    rightU, v + corner, corner, tileHeight, textureWidth, textureHeight);
        }
    }
}
