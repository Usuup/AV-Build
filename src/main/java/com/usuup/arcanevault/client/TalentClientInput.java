package com.usuup.arcanevault.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.usuup.arcanevault.ArcaneVaultKeyCategories;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public final class TalentClientInput {
    private static KeyMapping openTalentInterface;

    private TalentClientInput() {
    }

    public static void register() {
        openTalentInterface = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.arcanevault.open_talents",
                InputConstants.Type.KEYBOARD,
                InputConstants.KEY_K,
                ArcaneVaultKeyCategories.TALENTS
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openTalentInterface.consumeClick()) {
                if (client.player == null) continue;
                if (client.gui.screen() instanceof TalentInterfaceScreen) {
                    client.gui.setScreen(null);
                } else if (client.gui.screen() == null) {
                    client.gui.setScreen(new TalentInterfaceScreen());
                }
                // Ignore K while another screen or container is open.
            }
        });
    }
}
