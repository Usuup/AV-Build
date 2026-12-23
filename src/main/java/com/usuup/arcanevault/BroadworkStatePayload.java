package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BroadworkStatePayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<BroadworkStatePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "broadwork_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BroadworkStatePayload> CODEC =
            StreamCodec.of((buffer, payload) -> buffer.writeBoolean(payload.enabled()),
                    buffer -> new BroadworkStatePayload(buffer.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
