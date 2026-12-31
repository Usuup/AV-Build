package com.usuup.arcanevault;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

public final class EnchantmentUpgradeClientInput {
    private static final KeyMapping.Category CATEGORY = ArcaneVaultKeyCategories.UTILITY;
    private static KeyMapping openKey;

    private EnchantmentUpgradeClientInput() { }

    public static void register() {
        openKey = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.arcanevault.open_enchantment_upgrade",
                InputConstants.Type.KEYBOARD, InputConstants.KEY_U, CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.player != null && ClientPlayNetworking.canSend(EnchantmentUpgradeOpenPayload.TYPE)) {
                    ClientPlayNetworking.send(new EnchantmentUpgradeOpenPayload());
                }
            }
        });
    }
}
