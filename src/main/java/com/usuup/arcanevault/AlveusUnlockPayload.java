package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to unlock the hovered Alveus Talent node. */
public record AlveusUnlockPayload() implements CustomPacketPayload {
    public static final Type<AlveusUnlockPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "alveus_unlock"));

    public static final StreamCodec<RegistryFriendlyByteBuf, AlveusUnlockPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> { },
                    buffer -> new AlveusUnlockPayload()
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
