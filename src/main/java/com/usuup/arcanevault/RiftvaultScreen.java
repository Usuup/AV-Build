package com.usuup.arcanevault;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class RiftvaultScreen extends AbstractContainerScreen<RiftvaultMenu> {
    private static final int BACKGROUND = 0xF0181C28;
    private static final int BORDER = 0xFF68738A;
    private static final int PANEL = 0xFF252B3A;
    private static final int SLOT_EDGE = 0xFF0C1018;
    private static final int SLOT_FILL = 0xFF343C4B;
    private static final int SLOT_BORDER = 0xFF596477;

    public RiftvaultScreen(RiftvaultMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, 176, menu.screenHeight());
        inventoryLabelX = 8;
        inventoryLabelY = menu.inventoryTop() - 10;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, BACKGROUND);
        graphics.outline(leftPos, topPos, imageWidth, imageHeight, BORDER);

        int storageBottom = topPos + 18 + menu.rows() * 18 + 6;
        int inventoryPanelTop = topPos + menu.inventoryTop() - 14;
        graphics.fill(leftPos + 4, topPos + 14, leftPos + imageWidth - 4, storageBottom, PANEL);
        graphics.fill(leftPos + 4, inventoryPanelTop,
                leftPos + imageWidth - 4, topPos + imageHeight - 5, PANEL);

        // Draw an explicit vanilla-style 18x18 cell for every slot. Empty slots
        // must remain visible so the storage grid is distinguishable at a glance.
        for (int row = 0; row < menu.rows(); row++) {
            for (int column = 0; column < 9; column++) {
                drawSlot(graphics, leftPos + 8 + column * 18, topPos + 18 + row * 18);
            }
        }

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                drawSlot(graphics, leftPos + 8 + column * 18,
                        topPos + menu.inventoryTop() + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            drawSlot(graphics, leftPos + 8 + column * 18,
                    topPos + menu.inventoryTop() + 58);
        }

        graphics.fill(leftPos + 7, topPos + menu.inventoryTop() - 14,
                leftPos + imageWidth - 7, topPos + menu.inventoryTop() - 13, BORDER);
    }

    private static void drawSlot(GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, SLOT_EDGE);
        graphics.fill(x, y, x + 16, y + 16, SLOT_FILL);
        graphics.outline(x - 1, y - 1, 18, 18, SLOT_BORDER);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, Component.translatable("gui.arcanevault.riftvault.storage"),
                leftPos + 8, topPos + 5, 0xFFF0D18A, false);
        graphics.text(font, Component.translatable("gui.arcanevault.riftvault.capacity",
                        menu.capacity(), 63),
                leftPos + imageWidth - 62, topPos + 5, 0xFFF0D18A, false);
        graphics.text(font, Component.translatable("gui.arcanevault.riftvault.player_inventory"),
                leftPos + inventoryLabelX, topPos + inventoryLabelY, 0xFFD7DCE8, false);
    }
}
