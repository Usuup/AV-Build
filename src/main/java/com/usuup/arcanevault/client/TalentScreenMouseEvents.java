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
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Fabric Screen API entry point for Talent node clicks.
 *
 * Use the same hovered widget produced by AdvancementTab.tick. Rebuilding a
 * second hit-test from screen coordinates can drift from vanilla's centered,
 * zoomed and scrolled render coordinate space.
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
                ScreenEvents.afterExtract(screen).register(
                        TalentScreenMouseEvents::renderSelectionStatus
                );
                ArcaneVault.LOGGER.info("[Talent input] Fabric mouse-click listener registered");
            }
        });
    }

    private static boolean allowMouseClick(Screen screen, MouseButtonEvent event) {
        if (!(screen instanceof AdvancementsScreen)) {
            return true;
        }

        AdvancementsScreenAccessor advancements = (AdvancementsScreenAccessor) screen;
        AdvancementTab selectedTab = advancements.arcanevault$getSelectedTab();
        logClickDiagnostics(event, selectedTab,
                advancements.arcanevault$getLeftPos(), advancements.arcanevault$getTopPos());

        if (event.button() != 0 && event.button() != 1) {
            return true;
        }

        // Never consume clicks on the frame, Advancement tabs, or other screen
        // controls. Vanilla must receive every click outside the inner canvas.
        if (!isInsideCanvas(event,
                advancements.arcanevault$getLeftPos(), advancements.arcanevault$getTopPos())) {
            return true;
        }

        if (selectedTab == null) {
            return true;
        }

        AdvancementTabAccessor tab = (AdvancementTabAccessor) selectedTab;
        // This is the exact widget vanilla's own tick hit-test resolved. The
        // old working implementation used this same hovered field.
        AdvancementWidget widget = TalentHoverTracker.getHovered(selectedTab);
        if (widget == null) {
            widget = tab.arcanevault$getHovered();
        }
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
            ArcaneVault.LOGGER.info("[Talent click] stored={}", selected);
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

    /**
     * Mirrors AdvancementTabZoomMixin.tick exactly: the screen click is first
     * moved to the inside-canvas origin, then unscaled with floor rounding.
     * AdvancementTab's own centered()/scroll state remains in scrollX/scrollY;
     * do not subtract the viewport center a second time.
     */
    private static void logClickDiagnostics(
            MouseButtonEvent event, AdvancementTab selectedTab, int leftPos, int topPos) {
        double zoom = AdvancementZoomState.getZoom();
        double canvasX = Math.floor(
                (event.x() - AdvancementScreenLayout.insideLeft(leftPos)) / zoom);
        double canvasY = Math.floor(
                (event.y() - AdvancementScreenLayout.insideTop(topPos)) / zoom);

        double scrollX = Double.NaN;
        double scrollY = Double.NaN;
        String wellspringPosition = "MISSING";
        String matchedNode = "NONE";

        if (selectedTab != null) {
            AdvancementTabAccessor tab = (AdvancementTabAccessor) selectedTab;
            scrollX = tab.arcanevault$getScrollX();
            scrollY = tab.arcanevault$getScrollY();

            for (AdvancementWidget candidate : tab.arcanevault$getWidgets().values()) {
                if ("talent_tree/passive/resource/wellspring_1"
                        .equals(candidate.getAdvancement().id().getPath())) {
                    wellspringPosition = "(" + candidate.getX() + ", " + candidate.getY() + ")";
                    break;
                }
            }

            AdvancementWidget hovered = TalentHoverTracker.getHovered(selectedTab);
            if (hovered == null) {
                hovered = tab.arcanevault$getHovered();
            }
            if (hovered != null) {
                matchedNode = hovered.getAdvancement().id().toString();
            }
        }

        ArcaneVault.LOGGER.info(
                "[Talent click] screen=({}, {}) canvas=({}, {}) scroll=({}, {}) zoom={} "
                        + "wellspring_1={} match={}",
                event.x(), event.y(), canvasX, canvasY, scrollX, scrollY, zoom,
                wellspringPosition, matchedNode
        );
    }

    private static boolean isInsideCanvas(MouseButtonEvent event, int leftPos, int topPos) {
        double canvasX = event.x() - AdvancementScreenLayout.insideLeft(leftPos);
        double canvasY = event.y() - AdvancementScreenLayout.insideTop(topPos);
        return canvasX >= 0.0D && canvasY >= 0.0D
                && canvasX < AdvancementScreenLayout.insideWidth()
                && canvasY < AdvancementScreenLayout.insideHeight();
    }

    private static void renderSelectionStatus(
            Screen screen, GuiGraphicsExtractor graphics, int mouseX, int mouseY, float tickProgress) {
        if (!(screen instanceof AdvancementsScreen)) {
            return;
        }

        Identifier selected = SelectedTalentNode.getSelectedWellspring();
        if (selected == null) {
            return;
        }

        String level = switch (selected.getPath()) {
            case "talent_tree/passive/resource/wellspring_1" -> "I";
            case "talent_tree/passive/resource/wellspring_2" -> "II";
            case "talent_tree/passive/resource/wellspring_3" -> "III";
            default -> null;
        };
        if (level == null) {
            return;
        }

        AdvancementsScreenAccessor advancements = (AdvancementsScreenAccessor) screen;
        int left = AdvancementScreenLayout.insideLeft(advancements.arcanevault$getLeftPos()) + 6;
        int top = AdvancementScreenLayout.insideTop(advancements.arcanevault$getTopPos());
        int width = Math.max(1, AdvancementScreenLayout.insideWidth() - 12);
        int panelHeight = 27;
        int y = top + AdvancementScreenLayout.insideHeight() - panelHeight - 4;

        String message = "Selected: Wellspring " + level
                + " — Right-click Wellspring Vessel in inventory";
        graphics.fill(left - 1, y - 1, left + width + 1, y + panelHeight + 1, 0xFF000000);
        graphics.fill(left, y, left + width, y + panelHeight, 0xE51A1208);
        graphics.fill(left, y, left + width, y + 1, 0xFFFFC45C);
        graphics.textWithWordWrap(
                Minecraft.getInstance().font,
                Component.literal(message),
                left + 5,
                y + 4,
                Math.max(1, width - 10),
                0xFFFFD27A
        );
    }

    private static void showActionbar(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.gui.hud.setOverlayMessage(Component.literal(message), false);
        }
    }
}
