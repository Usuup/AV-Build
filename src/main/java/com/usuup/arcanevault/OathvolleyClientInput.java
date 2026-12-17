package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;

public final class OathvolleyClientInput {
    private OathvolleyClientInput() {}

    public static void register() {
        // Mouse input is intercepted by MinecraftOathstrikeLungeMixin.
    }

    public static boolean tryHandleRapidFire(Minecraft client) {
        if (!isChargedOathvolleyCrossbow(client) || !client.hasShiftDown()) {
            return false;
        }
        if (!ClientPlayNetworking.canSend(OathvolleyActivationPayload.TYPE)) {
            return false;
        }
        ClientPlayNetworking.send(new OathvolleyActivationPayload(0));
        return true;
    }

    public static boolean tryHandleDirectionalAbility(Minecraft client) {
        if (!isChargedOathvolleyCrossbow(client) || !client.hasShiftDown()) {
            return false;
        }

        if (ClientPlayNetworking.canSend(OathvolleyActivationPayload.TYPE)) {
            int level = OathvolleyEnchantment.getLevel(client.player.getMainHandItem());
            if (client.player.getXRot() <= -45.0F) {
                if (level >= 2) {
                    ClientPlayNetworking.send(new OathvolleyActivationPayload(1));
                }
            } else if (level >= 3) {
                ClientPlayNetworking.send(new OathvolleyActivationPayload(2));
            }
        }

        // A charged Oathvolley crossbow uses Shift + right-click as an ability
        // input; never also consume its loaded projectile as a vanilla shot.
        return true;
    }

    private static boolean isChargedOathvolleyCrossbow(Minecraft client) {
        if (client.player == null || client.level == null || client.gui == null
                || client.gui.screen() != null) {
            return false;
        }

        ItemStack stack = client.player.getMainHandItem();
        return stack.getItem() instanceof CrossbowItem
                && CrossbowItem.isCharged(stack)
                && OathvolleyEnchantment.getLevel(stack) >= 1;
    }
}
