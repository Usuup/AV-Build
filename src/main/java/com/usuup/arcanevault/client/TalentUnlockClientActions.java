package com.usuup.arcanevault.client;

import com.usuup.arcanevault.AlveusUnlockPayload;
import com.usuup.arcanevault.MagnetismUnlockPayload;
import com.usuup.arcanevault.OathstrikeUnlockPayload;
import com.usuup.arcanevault.RiftvaultUnlockPayload;
import com.usuup.arcanevault.WellspringUnlockPayload;
import com.usuup.arcanevault.WellspringVesselItem;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

public final class TalentUnlockClientActions {
    private TalentUnlockClientActions() {
    }

    public static boolean isManualUnlockNode(Identifier id) {
        String path = id.getPath();
        return path.matches("talent_tree/skill/utility/riftvault_[1-7]")
                || path.matches("talent_tree/passive/resource/wellspring_[1-3]")
                || path.matches("talent_tree/skill/offensive/oathstrike_[1-4]")
                || path.equals("talent_tree/skill/utility/magnetism")
                || path.equals("talent_tree/skill/utility/alveus");
    }

    public static void request(net.minecraft.advancements.AdvancementHolder holder) {
        if (holder == null || !isManualUnlockNode(holder.id())) return;
        Identifier id = holder.id();
        String path = id.getPath();

        if (path.startsWith("talent_tree/skill/utility/riftvault_")) {
            int level = Integer.parseInt(path.substring(path.lastIndexOf('_') + 1));
            send(new RiftvaultUnlockPayload(level), RiftvaultUnlockPayload.TYPE, "Riftvault unlock request sent");
            return;
        }

        if (path.startsWith("talent_tree/passive/resource/wellspring_")) {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player == null || !hasWellspringVessel(minecraft)) {
                message("Wellspring Vessel was not found in your inventory.");
                return;
            }
            if (!ClientPlayNetworking.canSend(WellspringUnlockPayload.TYPE)) {
                message("Wellspring unlock channel is unavailable.");
                return;
            }
            ClientPlayNetworking.send(new WellspringUnlockPayload(id.toString()));
            message("Wellspring unlock request sent.");
            return;
        }

        if (path.startsWith("talent_tree/skill/offensive/oathstrike_")) {
            if (!ClientPlayNetworking.canSend(OathstrikeUnlockPayload.TYPE)) {
                message("Oathstrike unlock channel is unavailable.");
                return;
            }
            ClientPlayNetworking.send(new OathstrikeUnlockPayload(id.toString()));
            message("Oathstrike mastery unlock request sent.");
            return;
        }

        if (path.equals("talent_tree/skill/utility/magnetism")) {
            if (!ClientPlayNetworking.canSend(MagnetismUnlockPayload.TYPE)) {
                message("Magnetism unlock channel is unavailable.");
                return;
            }
            ClientPlayNetworking.send(new MagnetismUnlockPayload());
            message("Magnetism unlock request sent.");
            return;
        }

        if (path.equals("talent_tree/skill/utility/alveus")) {
            if (!ClientPlayNetworking.canSend(AlveusUnlockPayload.TYPE)) {
                message("Alveus unlock channel is unavailable.");
                return;
            }
            ClientPlayNetworking.send(new AlveusUnlockPayload());
            message("Alveus unlock request sent.");
        }
    }

    private static boolean hasWellspringVessel(Minecraft minecraft) {
        if (minecraft.player == null) return false;
        for (int slot = 0; slot < minecraft.player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = minecraft.player.getInventory().getItem(slot);
            if (stack.is(WellspringVesselItem.INSTANCE)) return true;
        }
        return false;
    }

    private static <T extends net.minecraft.network.protocol.common.custom.CustomPacketPayload>
    void send(T payload, net.minecraft.network.protocol.common.custom.CustomPacketPayload.Type<T> type,
              String successMessage) {
        if (!ClientPlayNetworking.canSend(type)) {
            message("Talent unlock channel is unavailable.");
            return;
        }
        ClientPlayNetworking.send(payload);
        message(successMessage);
    }

    private static void message(String value) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player != null) {
            minecraft.gui.hud.setOverlayMessage(Component.literal(value), false);
        }
    }
}
