package com.usuup.arcanevault.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.advancements.AdvancementTabType;

/** Shared responsive geometry for the vanilla Advancement screen and Talent canvas. */
public final class AdvancementScreenLayout {
    public static final int VANILLA_WINDOW_WIDTH = 252;
    public static final int VANILLA_WINDOW_HEIGHT = 140;
    public static final int INSIDE_LEFT_OFFSET = 9;
    public static final int INSIDE_TOP_OFFSET = 18;
    public static final int INSIDE_HORIZONTAL_MARGIN = 18;
    public static final int INSIDE_VERTICAL_MARGIN = 27;
    public static final int BACKGROUND_TILE_SIZE = 16;
    public static final int FRAME_CORNER_SIZE = 24;

    private AdvancementScreenLayout() {
    }

    public static int guiWidth() {
        return Minecraft.getInstance().getWindow().getGuiScaledWidth();
    }

    public static int guiHeight() {
        return Minecraft.getInstance().getWindow().getGuiScaledHeight();
    }

    public static int windowWidth() {
        return windowWidth(guiWidth());
    }

    public static int windowHeight() {
        return windowHeight(guiHeight());
    }

    public static int windowWidth(int screenWidth) {
        if (screenWidth <= 0) {
            return VANILLA_WINDOW_WIDTH;
        }
        int preferred = Math.max(VANILLA_WINDOW_WIDTH, (int) (screenWidth * 0.85F));
        return Math.min(screenWidth, preferred);
    }

    public static int windowHeight(int screenHeight) {
        if (screenHeight <= 0) {
            return VANILLA_WINDOW_HEIGHT;
        }
        int preferred = Math.max(VANILLA_WINDOW_HEIGHT, (int) (screenHeight * 0.85F));
        return Math.min(screenHeight, preferred);
    }

    /** Actual screen-space left edge of the inside Talent canvas. */
    public static int insideLeft(int windowLeft) {
        return windowLeft + INSIDE_LEFT_OFFSET;
    }

    /** Actual screen-space top edge of the inside Talent canvas. */
    public static int insideTop(int windowTop) {
        return windowTop + INSIDE_TOP_OFFSET;
    }

    public static int insideWidth() {
        return Math.max(1, windowWidth() - INSIDE_HORIZONTAL_MARGIN);
    }

    public static int insideHeight() {
        return Math.max(1, windowHeight() - INSIDE_VERTICAL_MARGIN);
    }

    /** Visible canvas size expressed in the unscaled Advancement tree coordinate space. */
    public static int visibleWidth() {
        return Math.max(1, (int) Math.ceil(insideWidth() / (double) AdvancementZoomState.getZoom()));
    }

    public static int visibleHeight() {
        return Math.max(1, (int) Math.ceil(insideHeight() / (double) AdvancementZoomState.getZoom()));
    }

    public static int backgroundTileCountX() {
        return (insideWidth() + BACKGROUND_TILE_SIZE - 1) / BACKGROUND_TILE_SIZE;
    }

    public static int backgroundTileCountY() {
        return (insideHeight() + BACKGROUND_TILE_SIZE - 1) / BACKGROUND_TILE_SIZE;
    }

    public static int maxTabs(AdvancementTabType type) {
        if (type == AdvancementTabType.ABOVE || type == AdvancementTabType.BELOW) {
            return Math.max(1, (windowWidth() + 4) / (type.getWidth() + 4));
        }
        return Math.max(1, windowHeight() / type.getHeight());
    }
}
