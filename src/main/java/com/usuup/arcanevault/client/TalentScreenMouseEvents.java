package com.usuup.arcanevault.client;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.OathstrikeUnlockPayload;
import com.usuup.arcanevault.RiftvaultUnlockPayload;
import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.mixin.AdvancementTabAccessor;
import com.usuup.arcanevault.mixin.AdvancementsScreenAccessor;
import com.usuup.arcanevault.mixin.ScreenAccessor;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Fabric Screen API entry point for Talent navigation and node unlock clicks.
 *
 * The dedicated interface subclasses AdvancementsScreen so the vanilla tab,
 * widget, hover, and progression implementations remain the source of truth.
 */
public final class TalentScreenMouseEvents {
    private TalentScreenMouseEvents() {
    }

    public static void register() {
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen.getClass() == AdvancementsScreen.class) {
                AdvancementsScreenAccessor advancements = (AdvancementsScreenAccessor) screen;
                int buttonWidth = 72;
                int x = advancements.arcanevault$getLeftPos()
                        + AdvancementScreenLayout.windowWidth() - buttonWidth - 8;
                int y = advancements.arcanevault$getTopPos() + 4;
                ((ScreenAccessor) screen).arcanevault$addRenderableWidget(
                        Button.builder(Component.translatable("gui.arcanevault.talents"), button -> {
                            var connection = client.getConnection();
                            if (connection != null) {
                                client.gui.setScreen(new TalentInterfaceScreen(connection.getAdvancements(), screen));
                            }
                        }).bounds(x, y, buttonWidth, 16).build()
                );
            }

            if (screen instanceof AdvancementsScreen) {
                ScreenMouseEvents.allowMouseClick(screen).register(
                        TalentScreenMouseEvents::allowMouseClick
                );
            }
        });
    }

    private static boolean allowMouseClick(Screen screen, MouseButtonEvent event) {
        if (!(screen instanceof AdvancementsScreen)) {
            return true;
        }

        AdvancementsScreenAccessor advancements = (AdvancementsScreenAccessor) screen;
        AdvancementTab selectedTab = advancements.arcanevault$getSelectedTab();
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
        // This is the exact widget vanilla's own tick hit-test resolved.
        AdvancementWidget widget = TalentHoverTracker.getHovered(selectedTab);
        if (widget == null) {
            widget = tab.arcanevault$getHovered();
        }
        if (widget == null) {
            return true;
        }

        Identifier id = widget.getAdvancement().id();
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())
                || !id.getPath().startsWith("talent_tree/")) {
            return true;
        }

        if (event.button() == 0) {
            if (TalentInterfaceScreen.isActive()) {
                TalentNodeInfoPanel.selectNode(selectedTab, widget.getAdvancement());
            }
            // Vanilla still receives the click; only the detail selection is added.
            return true;
        }

        int riftvaultLevel = riftvaultNodeLevel(id);
        if (event.button() == 1 && riftvaultLevel > 0) {
            if (ClientPlayNetworking.canSend(RiftvaultUnlockPayload.TYPE)) {
                ClientPlayNetworking.send(new RiftvaultUnlockPayload(riftvaultLevel));
                showActionbar("Riftvault Level " + riftvaultLevel + " unlock request sent");
            } else showActionbar("Riftvault unlock unavailable: network channel missing");
            return false;
        }

        if (event.button() == 1 && isWellspringNode(id)) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || !arcanevault$hasWellspringVessel(minecraft)) {
                showActionbar("Wellspring Vessel not found in inventory");
                return false;
            }
            if (!ClientPlayNetworking.canSend(
                    com.usuup.arcanevault.WellspringUnlockPayload.TYPE)) {
                showActionbar("Wellspring unlock unavailable: network channel missing");
                return false;
            }

            ClientPlayNetworking.send(
                    new com.usuup.arcanevault.WellspringUnlockPayload(id.toString()));
            showActionbar("Wellspring unlock request sent: " + arcanevault$roman(wellspringLevel(id)));
            return false;
        }

        if (event.button() == 1 && oathstrikeMasteryLevel(id) > 0) {
            if (ClientPlayNetworking.canSend(OathstrikeUnlockPayload.TYPE)) {
                ClientPlayNetworking.send(new OathstrikeUnlockPayload(id.toString()));
                showActionbar("Sword Oathstrike mastery unlock request sent");
            } else {
                showActionbar("Sword Oathstrike unlock unavailable: network channel missing");
            }
            return false;
        }

        if (event.button() == 1 && "talent_tree/skill/utility/magnetism".equals(id.getPath())) {
            if (ClientPlayNetworking.canSend(com.usuup.arcanevault.MagnetismUnlockPayload.TYPE)) {
                ClientPlayNetworking.send(new com.usuup.arcanevault.MagnetismUnlockPayload());
            }
            return false;
        }

        if (event.button() == 1 && "talent_tree/skill/utility/alveus".equals(id.getPath())) {
            if (ClientPlayNetworking.canSend(AlveusUnlockPayload.TYPE)) {
                ClientPlayNetworking.send(new AlveusUnlockPayload());
                showActionbar("Alveus unlock request sent");
            } else {
                showActionbar("Alveus unlock unavailable: network channel missing");
            }
            return false;
        }

        return true;
    }

    private static int riftvaultNodeLevel(Identifier id) {
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())) return 0;
        String prefix = "talent_tree/skill/utility/riftvault_";
        if (!id.getPath().startsWith(prefix)) return 0;
        try {
            int level = Integer.parseInt(id.getPath().substring(prefix.length()));
            return level >= 1 && level <= 7 ? level : 0;
        } catch (NumberFormatException ignored) { return 0; }
    }

    private static int oathstrikeMasteryLevel(Identifier id) {
        if (!ArcaneVault.MOD_ID.equals(id.getNamespace())) return 0;
        return switch (id.getPath()) {
            case "talent_tree/skill/offensive/oathstrike_1" -> 1;
            case "talent_tree/skill/offensive/oathstrike_2" -> 2;
            case "talent_tree/skill/offensive/oathstrike_3" -> 3;
            case "talent_tree/skill/offensive/oathstrike_4" -> 4;
            default -> 0;
        };
    }

    private static boolean isInsideCanvas(MouseButtonEvent event, int leftPos, int topPos) {
        double canvasX = event.x() - AdvancementScreenLayout.insideLeft(leftPos);
        double canvasY = event.y() - AdvancementScreenLayout.insideTop(topPos);
        return canvasX >= 0.0D && canvasY >= 0.0D
                && canvasX < AdvancementScreenLayout.insideWidth()
                && canvasY < AdvancementScreenLayout.insideHeight();
    }

    private static boolean isWellspringNode(Identifier id) {
        return ArcaneVault.MOD_ID.equals(id.getNamespace())
                && wellspringLevel(id) > 0;
    }

    private static int wellspringLevel(Identifier id) {
        return switch (id.getPath()) {
            case "talent_tree/passive/resource/wellspring_1" -> 1;
            case "talent_tree/passive/resource/wellspring_2" -> 2;
            case "talent_tree/passive/resource/wellspring_3" -> 3;
            default -> 0;
        };
    }

    private static boolean arcanevault$hasWellspringVessel(Minecraft minecraft) {
        if (minecraft.player == null) return false;
        for (int slot = 0; slot < minecraft.player.getInventory().getContainerSize(); slot++) {
            if (minecraft.player.getInventory().getItem(slot)
                    .is(com.usuup.arcanevault.WellspringVesselItem.INSTANCE)) {
                return true;
            }
        }
        return false;
    }

    private static String arcanevault$roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> "?";
        };
    }

    private static void showActionbar(String message) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.gui.hud.setOverlayMessage(Component.literal(message), false);
        }
    }
}
