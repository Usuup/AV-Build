package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record EnchantmentUpgradeOpenPayload() implements CustomPacketPayload {
    public static final Type<EnchantmentUpgradeOpenPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "enchantment_upgrade_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnchantmentUpgradeOpenPayload> CODEC =
            StreamCodec.unit(new EnchantmentUpgradeOpenPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
