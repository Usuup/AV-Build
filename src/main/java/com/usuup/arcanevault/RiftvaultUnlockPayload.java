package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to unlock exactly the next Riftvault Talent Tree node. */
public record RiftvaultUnlockPayload(int requestedLevel) implements CustomPacketPayload {
    public static final Type<RiftvaultUnlockPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "riftvault_unlock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, RiftvaultUnlockPayload> CODEC =
            StreamCodec.of((buffer, payload) -> buffer.writeVarInt(payload.requestedLevel()),
                    buffer -> new RiftvaultUnlockPayload(buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
