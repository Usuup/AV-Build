package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record LeylineSyncPayload(boolean visible, int bank, int capacity, int remainder)
        implements CustomPacketPayload {
    public static final Type<LeylineSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LeylineSyncPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {
                        buffer.writeBoolean(payload.visible());
                        buffer.writeVarInt(payload.bank());
                        buffer.writeVarInt(payload.capacity());
                        buffer.writeVarInt(payload.remainder());
                    },
                    buffer -> new LeylineSyncPayload(
                            buffer.readBoolean(),
                            buffer.readVarInt(),
                            buffer.readVarInt(),
                            buffer.readVarInt()
                    )
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
