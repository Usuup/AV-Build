package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Opening metadata synchronizing the unlocked slot capacity before the vanilla menu packet. */
public record RiftvaultMenuDataPayload(int capacity) implements CustomPacketPayload {
    public static final Type<RiftvaultMenuDataPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "riftvault_menu_data"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RiftvaultMenuDataPayload> CODEC =
            StreamCodec.of((buffer, payload) -> buffer.writeVarInt(payload.capacity()),
                    buffer -> new RiftvaultMenuDataPayload(buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
