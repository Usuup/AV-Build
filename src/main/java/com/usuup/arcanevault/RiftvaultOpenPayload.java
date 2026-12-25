package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to open the personal Riftvault menu. */
public record RiftvaultOpenPayload() implements CustomPacketPayload {
    public static final Type<RiftvaultOpenPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "riftvault_open"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RiftvaultOpenPayload> CODEC =
            StreamCodec.unit(new RiftvaultOpenPayload());

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
