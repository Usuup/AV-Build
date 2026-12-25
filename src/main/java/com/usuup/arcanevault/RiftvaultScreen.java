package com.usuup.arcanevault;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class RiftvaultScreen extends AbstractContainerScreen<RiftvaultMenu> {
    private static final int BACKGROUND = 0xF0181C28;
    private static final int BORDER = 0xFF68738A;
    private static final int PANEL = 0xFF252B3A;

    public RiftvaultScreen(RiftvaultMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        imageWidth = 176;
        imageHeight = menu.screenHeight();
        inventoryLabelX = 8;
        inventoryLabelY = menu.inventoryTop() - 10;
    }

    @Override
    protected void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        graphics.fill(leftPos, topPos, leftPos + imageWidth, topPos + imageHeight, BACKGROUND);
        graphics.outline(leftPos, topPos, imageWidth, imageHeight, BORDER);
        int storageBottom = topPos + 18 + menu.rows() * 18 + 6;
        graphics.fill(leftPos + 4, topPos + 14, leftPos + imageWidth - 4, storageBottom, PANEL);
        graphics.fill(leftPos + 4, topPos + menu.inventoryTop() - 14,
                leftPos + imageWidth - 4, topPos + imageHeight - 5, PANEL);
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        graphics.text(font, Component.literal("Riftvault  •  " + menu.capacity() + "/63 slots"),
                leftPos + 8, topPos + 5, 0xFFF0D18A, false);
        graphics.text(font, Component.translatable("container.inventory"),
                leftPos + inventoryLabelX, topPos + inventoryLabelY, 0xFFD7DCE8, false);
    }
}
