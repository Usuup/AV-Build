package com.usuup.arcanevault;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

public final class RiftvaultScreen extends AbstractContainerScreen<RiftvaultMenu> {
    private static final Identifier CONTAINER_BACKGROUND =
            Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Identifier SLOT_SPRITE =
            Identifier.withDefaultNamespace("container/slot");

    public RiftvaultScreen(RiftvaultMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, Component.empty(), 176, menu.screenHeight());
        inventoryLabelX = 8;
        inventoryLabelY = menu.inventoryTop() - 10;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(graphics, mouseX, mouseY, partialTick);

        // Reuse the vanilla generic chest texture so compatible resource packs
        // can reskin the Riftvault without ArcaneVault shipping a duplicate GUI.
        int storageBackgroundHeight = Math.min(menu.rows(), 6) * 18 + 17;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND,
                leftPos, topPos, 0.0F, 0.0F, imageWidth, storageBackgroundHeight, 256, 256);

        // Vanilla generic_54 contains six storage rows and the player inventory.
        // Keep its lower inventory section at the correct dynamic position.
        int lowerSectionY = menu.rows() * 18 + 17;
        graphics.blit(RenderPipelines.GUI_TEXTURED, CONTAINER_BACKGROUND,
                leftPos, topPos + lowerSectionY, 0.0F, 126.0F,
                imageWidth, 96, 256, 256);

        // Riftvault VII has a seventh row, beyond the six rows in generic_54.
        // Draw only that extra row with the vanilla GUI slot sprite.
        if (menu.rows() > 6) {
            int extraRowY = topPos + 18 + 6 * 18;
            for (int column = 0; column < 9; column++) {
                graphics.blitSprite(RenderPipelines.GUI_TEXTURED, SLOT_SPRITE,
                        leftPos + 8 + column * 18, extraRowY, 18, 18);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        // Keep only a compact capacity indicator; omit both section headings.
        graphics.text(font, Component.literal(menu.capacity() + "/63"),
                leftPos + imageWidth - 38, topPos + 6, 0x404040, false);
    }

    @Override
    public void onClose() {
        if (minecraft.player != null) {
            // Close the server-side Riftvault menu, then return to the player's
            // ordinary inventory instead of dismissing the entire GUI stack.
            minecraft.player.closeContainer();
            minecraft.gui.setScreen(new InventoryScreen(minecraft.player));
            return;
        }
        super.onClose();
    }
}
