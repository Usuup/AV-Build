package com.usuup.arcanevault.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/**
 * Transparent interaction surface for custom-drawn Talent controls.
 * Avoids the vanilla widget/button sprite being rendered over ArcaneVault's own artwork.
 */
final class ArcaneVaultHitbox extends AbstractWidget {
    private final Runnable action;

    ArcaneVaultHitbox(int x, int y, int width, int height, Component narration, Runnable action) {
        super(x, y, width, height, narration);
        this.action = action;
    }

    @Override
    protected void extractWidgetRenderState(
            GuiGraphicsExtractor graphics,
            int mouseX,
            int mouseY,
            float partialTick
    ) {
        if (isFocused()) {
            graphics.outline(getX() - 1, getY() - 1, getWidth() + 2, getHeight() + 2, 0xFFFFD58A);
        }
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        action.run();
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (!isActive()) {
            return false;
        }
        if (event.isSelection()) {
            action.run();
            return true;
        }
        return false;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
