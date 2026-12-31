package com.usuup.arcanevault;

import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.enchantment.Enchantment;

public final class EnchantmentUpgradeNetworking {
    private EnchantmentUpgradeNetworking() { }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(EnchantmentUpgradeOpenPayload.TYPE,
                EnchantmentUpgradeOpenPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(EnchantmentUpgradeRequestPayload.TYPE,
                EnchantmentUpgradeRequestPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(EnchantmentUpgradeOpenPayload.TYPE,
                (payload, context) -> open(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(EnchantmentUpgradeRequestPayload.TYPE,
                (payload, context) -> upgrade(context.player(), payload));
    }

    private static void open(ServerPlayer player) {
        if (player == null || player.isRemoved()) return;
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, owner) ->
                        new EnchantmentUpgradeMenu(containerId, inventory, new net.minecraft.world.SimpleContainer(4)),
                Component.translatable("gui.arcanevault.enchantment_upgrade")));
    }

    private static void upgrade(ServerPlayer player, EnchantmentUpgradeRequestPayload payload) {
        if (player == null || player.isRemoved() || payload == null
                || !(player.containerMenu instanceof EnchantmentUpgradeMenu menu)
                || menu.containerId != payload.menuId()) return;
        if (payload.xpSource() < 0 || payload.xpSource() >= EnchantmentUpgradeService.XpSource.values().length) {
            player.sendSystemMessage(Component.translatable("message.arcanevault.enchantment_upgrade.failed"), true);
            return;
        }

        try {
            Identifier id = Identifier.fromNamespaceAndPath(payload.namespace(), payload.path());
            ResourceKey<Enchantment> key = ResourceKey.create(net.minecraft.core.registries.Registries.ENCHANTMENT, id);
            EnchantmentUpgradeService.XpSource source =
                    EnchantmentUpgradeService.XpSource.values()[payload.xpSource()];
            boolean success = EnchantmentUpgradeService.tryUpgrade(player, menu.inputs(), key, source);
            player.sendSystemMessage(Component.translatable(success
                    ? "message.arcanevault.enchantment_upgrade.success"
                    : "message.arcanevault.enchantment_upgrade.failed"), true);
            menu.broadcastChanges();
        } catch (RuntimeException exception) {
            player.sendSystemMessage(Component.translatable("message.arcanevault.enchantment_upgrade.failed"), true);
        }
    }
}
