package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record BroadworkModeCyclePayload() implements CustomPacketPayload {
    public static final Type<BroadworkModeCyclePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "broadwork_mode_cycle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BroadworkModeCyclePayload> CODEC =
            StreamCodec.of((buffer, payload) -> {}, buffer -> new BroadworkModeCyclePayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
