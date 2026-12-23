package com.usuup.arcanevault;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.resources.Identifier;

public final class SmartMineSelectorClientInput {
    private static final KeyMapping.Category CATEGORY = KeyMapping.Category.register(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "smart_mine_selector"));
    private static KeyMapping toggleKey;

    private SmartMineSelectorClientInput() {}

    public static void register() {
        // InputConstants.KEY_V is Minecraft's mapped GLFW.GLFW_KEY_V key code.
        toggleKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.arcanevault.smart_mine_selector_toggle",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_V,
                CATEGORY));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (toggleKey.consumeClick()) {
                if (client.player != null && client.level != null
                        && client.gui != null && client.gui.screen() == null
                        && ClientPlayNetworking.canSend(SmartMineSelectorTogglePayload.TYPE)) {
                    ClientPlayNetworking.send(new SmartMineSelectorTogglePayload());
                }
            }
        });
    }
}
