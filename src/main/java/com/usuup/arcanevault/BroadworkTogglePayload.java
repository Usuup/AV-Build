package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BroadworkTogglePayload() implements CustomPacketPayload {
    public static final Type<BroadworkTogglePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "broadwork_toggle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BroadworkTogglePayload> CODEC =
            StreamCodec.of((buffer, payload) -> {}, buffer -> new BroadworkTogglePayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
