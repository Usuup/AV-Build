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

/** Fabric Screen API entry point for Talent node clicks. */
public final class TalentScreenMouseEvents {
    private TalentScreenMouseEvents() {}

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof AdvancementsScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register(TalentScreenMouseEvents::allowMouseClick);
                ArcaneVault.LOGGER.info("[Talent input] Fabric mouse-click listener registered");
            }
        });
    }

    private static boolean allowMouseClick(Screen screen, MouseButtonEvent event) {
        if (!(screen instanceof AdvancementsScreen) || (event.button() != 0 && event.button() != 1)) return true;
        AdvancementsScreenAccessor advancements = (AdvancementsScreenAccessor) screen;
        AdvancementTab selectedTab = advancements.arcanevault$getSelectedTab();
        if (selectedTab == null) return true;
        int left = advancements.arcanevault$getLeftPos();
        int top = advancements.arcanevault$getTopPos();
        AdvancementWidget widget = findWidgetAtClick(event, selectedTab, left, top);
        if (widget == null) {
            if (event.button() == 0 && isInsideCanvas(event, left, top)) showActionbar("Talent click received — no node detected");
            return true;
        }
        Identifier id = widget.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace()) || !id.getPath().startsWith("talent_tree/")) return true;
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
                if (!level.isEmpty()) showActionbar("Selected: Wellspring " + level + " — Right-click Wellspring Vessel in inventory to unlock");
            } else showActionbar("Talent node click detected");
            return false;
        }
        if ("talent_tree/skill/utility/alveus".equals(id.getPath())) {
            if (ClientPlayNetworking.canSend(AlveusUnlockPayload.TYPE)) {
                SelectedTalentNode.clear();
                ClientPlayNetworking.send(new AlveusUnlockPayload());
                showActionbar("Alveus unlock request sent");
            } else showActionbar("Alveus unlock unavailable: network channel missing");
            return false;
        }
        return true;
    }

    private static AdvancementWidget findWidgetAtClick(MouseButtonEvent event, AdvancementTab selectedTab, int left, int top) {
        double zoom = AdvancementZoomState.getZoom();
        double canvasX = event.x() - AdvancementScreenLayout.insideLeft(left);
        double canvasY = event.y() - AdvancementScreenLayout.insideTop(top);
        if (canvasX < 0 || canvasY < 0 || canvasX >= AdvancementScreenLayout.insideWidth() || canvasY >= AdvancementScreenLayout.insideHeight()) return null;
        int mouseX = (int) Math.floor(canvasX / zoom);
        int mouseY = (int) Math.floor(canvasY / zoom);
        AdvancementTabAccessor tab = (AdvancementTabAccessor) selectedTab;
        int scrollX = (int) tab.arcanevault$getScrollX();
        int scrollY = (int) tab.arcanevault$getScrollY();
        for (AdvancementWidget widget : tab.arcanevault$getWidgets().values()) {
            if (widget.isMouseOver(scrollX, scrollY, mouseX, mouseY)) return widget;
        }
        return null;
    }

    private static boolean isInsideCanvas(MouseButtonEvent event, int left, int top) {
        double x = event.x() - AdvancementScreenLayout.insideLeft(left);
        double y = event.y() - AdvancementScreenLayout.insideTop(top);
        return x >= 0 && y >= 0 && x < AdvancementScreenLayout.insideWidth() && y < AdvancementScreenLayout.insideHeight();
    }

    private static void showActionbar(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) minecraft.gui.hud.setOverlayMessage(Component.literal(message), false);
    }
}
