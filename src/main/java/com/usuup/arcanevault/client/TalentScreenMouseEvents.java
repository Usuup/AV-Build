package com.usuup.arcanevault.client;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.SelectedTalentNode;
import com.usuup.arcanevault.mixin.AdvancementTabAccessor;
import com.usuup.arcanevault.mixin.AdvancementsScreenAccessor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Fabric Screen API entry point for Talent node clicks.
 *
 * This deliberately does not depend on a Mixin injection into the screen's
 * mouseClicked method. The allow event runs before vanilla processes the click;
 * returning false consumes handled Talent-node clicks and prevents canvas drag.
 */
public final class TalentScreenMouseEvents {
    private TalentScreenMouseEvents() {
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof AdvancementsScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register(
                        TalentScreenMouseEvents::allowMouseClick
                );
                ArcaneVault.LOGGER.info("[Talent input] Fabric mouse-click listener registered");
            }
        });
    }

    private static boolean allowMouseClick(Screen screen, MouseButtonEvent event) {
        if (!(screen instanceof AdvancementsScreen)) {
            return true;
        }
        if (event.button() != 0 && event.button() != 1) {
            return true;
        }

        AdvancementsScreenAccessor advancements = (AdvancementsScreenAccessor) screen;
        AdvancementTab selectedTab = advancements.arcanevault$getSelectedTab();
        if (selectedTab == null) {
            return true;
        }

        AdvancementWidget widget = findWidgetAtClick(
                event, selectedTab,
                advancements.arcanevault$getLeftPos(),
                advancements.arcanevault$getTopPos()
        );

        if (widget == null) {
            if (event.button() == 0 && isInsideCanvas(
                    event, advancements.arcanevault$getLeftPos(), advancements.arcanevault$getTopPos()
            )) {
                showActionbar("Talent click received — no node detected");
            }
            return true;
        }

        Identifier id = widget.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())
                || !id.getPath().startsWith("talent_tree/")) {
            return true;
        }

        if (event.button() == 0) {
            SelectedTalentNode.selectWellspring(id);
            Identifier selected = SelectedTalentNode.getSelectedWellspring();
            if (id.equals(selected)) {
                String level = switch (id.getPath()) {
                    case "talent_tree/passive/resource/wellspring_1" -> "I";
                    case "talent_tree/passive/resource/wellspring_2" -> "II";
                    case "talent_tree/passive/resource/wellspring_3" -> "III";
                    default -> "";
                };
                if (!level.isEmpty()) {
                    showActionbar("Selected: Wellspring " + level
                            + " — Right-click Wellspring Vessel in inventory to unlock");
                }
            } else {
                showActionbar("Talent node click detected");
            }
            return false;
        }

        if ("talent_tree/skill/utility/alveus".equals(id.getPath())) {
            if (ClientPlayNetworking.canSend(AlveusUnlockPayload.TYPE)) {
                SelectedTalentNode.clear();
                ClientPlayNetworking.send(new AlveusUnlockPayload());
                showActionbar("Alveus unlock request sent");
            } else {
                showActionbar("Alveus unlock unavailable: network channel missing");
            }
            return false;
        }

        return true;
    }

    private static AdvancementWidget findWidgetAtClick(
            MouseButtonEvent event, AdvancementTab selectedTab, int leftPos, int topPos) {
        double zoom = AdvancementZoomState.getZoom();
        double canvasX = event.x() - AdvancementScreenLayout.insideLeft(leftPos);
        double canvasY = event.y() - AdvancementScreenLayout.insideTop(topPos);
        if (canvasX < 0.0D || canvasY < 0.0D
                || canvasX >= AdvancementScreenLayout.insideWidth()
                || canvasY >= AdvancementScreenLayout.insideHeight()) {
            return null;
        }

        int treeMouseX = (int) Math.floor(canvasX / zoom);
        int treeMouseY = (int) Math.floor(canvasY / zoom);
        AdvancementTabAccessor tab = (AdvancementTabAccessor) selectedTab;
        int scrollX = (int) tab.arcanevault$getScrollX();
        int scrollY = (int) tab.arcanevault$getScrollY();
        for (AdvancementWidget widget : tab.arcanevault$getWidgets().values()) {
            if (widget.isMouseOver(scrollX, scrollY, treeMouseX, treeMouseY)) {
                return widget;
            }
        }
        return null;
    }

    private static boolean isInsideCanvas(MouseButtonEvent event, int leftPos, int topPos) {
        double canvasX = event.x() - AdvancementScreenLayout.insideLeft(leftPos);
        double canvasY = event.y() - AdvancementScreenLayout.insideTop(topPos);
        return canvasX >= 0.0D && canvasY >= 0.0D
                && canvasX < AdvancementScreenLayout.insideWidth()
                && canvasY < AdvancementScreenLayout.insideHeight();
    }

    private static void showActionbar(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.gui.hud.setOverlayMessage(Component.literal(message), false);
        }
    }
}
