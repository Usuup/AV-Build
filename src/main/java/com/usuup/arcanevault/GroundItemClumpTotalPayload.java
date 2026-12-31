package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record GroundItemClumpTotalPayload(int entityId, int totalCount) implements CustomPacketPayload {
    public static final Type<GroundItemClumpTotalPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ground_item_clump_total"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GroundItemClumpTotalPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {
                        buffer.writeVarInt(payload.entityId());
                        buffer.writeVarInt(payload.totalCount());
                    },
                    buffer -> new GroundItemClumpTotalPayload(buffer.readVarInt(), buffer.readVarInt())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
