package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SamsaraStatusSyncPayload(int karma, int cooldownTicks, boolean ready)
        implements CustomPacketPayload {
    public static final Type<SamsaraStatusSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "samsara_status_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, SamsaraStatusSyncPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.karma());
                buffer.writeVarInt(payload.cooldownTicks());
                buffer.writeBoolean(payload.ready());
            },
            buffer -> new SamsaraStatusSyncPayload(
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readBoolean()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
