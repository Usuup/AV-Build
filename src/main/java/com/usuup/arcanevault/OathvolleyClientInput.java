package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.world.item.ItemStack;

public final class OathvolleyClientInput {
    private OathvolleyClientInput() {}

    public static void register() {
        // Mouse input is intercepted by MinecraftOathstrikeLungeMixin.
    }

    public static boolean tryHandleRapidFire(Minecraft client) {
        if (!isChargedOathvolleyCrossbow(client) || !client.player.isShiftKeyDown()) {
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
        ChargedProjectiles charged = stack.get(DataComponents.CHARGED_PROJECTILES);
        boolean isCharged = charged != null && !charged.isEmpty();
        return stack.getItem() instanceof net.minecraft.world.item.CrossbowItem
                && isCharged
                && OathvolleyEnchantment.getLevel(stack) >= 1;
    }
}
