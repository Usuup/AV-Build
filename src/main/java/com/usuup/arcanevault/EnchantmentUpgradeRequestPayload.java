package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record EnchantmentUpgradeRequestPayload(int menuId, String namespace, String path, int xpSource)
        implements CustomPacketPayload {
    public static final Type<EnchantmentUpgradeRequestPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "enchantment_upgrade_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, EnchantmentUpgradeRequestPayload> CODEC =
            StreamCodec.of((buffer, payload) -> {
                buffer.writeVarInt(payload.menuId());
                buffer.writeUtf(payload.namespace(), 64);
                buffer.writeUtf(payload.path(), 128);
                buffer.writeVarInt(payload.xpSource());
            }, buffer -> new EnchantmentUpgradeRequestPayload(
                    buffer.readVarInt(), buffer.readUtf(64), buffer.readUtf(128), buffer.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
