package com.usuup.arcanevault.client.gui;

import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import com.usuup.arcanevault.mixin.AbstractContainerScreenAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;

import java.time.Duration;

/**
 * Adds the Talent entry point beside the upper-left edge of the player inventory.
 */
public final class ArcaneVaultInventoryButton {
    private static boolean registered;

    private ArcaneVaultInventoryButton() {
    }

    public static void register() {
        if (registered) {
            return;
        }
        registered = true;

        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (!(screen instanceof InventoryScreen inventory)) {
                return;
            }

            AbstractContainerScreenAccessor panel = (AbstractContainerScreenAccessor) inventory;
            int buttonX = panel.arcanevault$getLeftPos() - 22;
            int buttonY = panel.arcanevault$getTopPos() + 2;
            buttonX = Math.max(4, Math.min(Math.max(4, scaledWidth - 24), buttonX));
            buttonY = Math.max(4, Math.min(Math.max(4, scaledHeight - 24), buttonY));

            Screens.getWidgets(screen).add(new TalentButton(buttonX, buttonY,
                    () -> client.gui.setScreen(new ArcaneVaultScreen(screen))));
        });
    }

    private static final class TalentButton extends AbstractWidget {
        private final Runnable action;

        private TalentButton(int x, int y, Runnable action) {
            super(x, y, 20, 20, Component.literal("Talent"));
            this.action = action;
            setTooltip(Tooltip.create(Component.literal("Talent")));
            setTooltipDelay(Duration.ofMillis(500));
        }

        @Override
        protected void extractWidgetRenderState(
                GuiGraphicsExtractor graphics,
                int mouseX,
                int mouseY,
                float partialTick
        ) {
            boolean highlighted = isHoveredOrFocused();
            int x = getX();
            int y = getY();
            graphics.fill(x + 2, y + 3, x + 20, y + 20, 0xFF050505);
            graphics.fill(x, y, x + 20, y + 19, highlighted ? 0xFF756346 : 0xFF3D3A35);
            graphics.fill(x + 2, y + 2, x + 18, y + 17, 0xFF171717);
            graphics.outline(x, y, 20, 19, highlighted ? 0xFFFFD58A : 0xFF090909);
            if (highlighted) {
                graphics.fill(x + 1, y + 1, x + 19, y + 2, 0xFFFFE2A6);
            }
            graphics.item(new ItemStack(Items.ENDER_CHEST), x + 2, y + 1);
        }

        private void activate() {
            ArcaneVaultUiFeedback.playOpen();
            action.run();
        }

        @Override
        public void onClick(MouseButtonEvent event, boolean doubleClick) {
            activate();
        }

        @Override
        public boolean keyPressed(KeyEvent event) {
            if (!isActive()) {
                return false;
            }
            if (event.isSelection()) {
                activate();
                return true;
            }
            return false;
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }
}
