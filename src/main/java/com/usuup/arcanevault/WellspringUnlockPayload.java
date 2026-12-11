package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to unlock the hovered Wellspring advancement node. */
public record WellspringUnlockPayload(int level) implements CustomPacketPayload {
    public static final Type<WellspringUnlockPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "wellspring_unlock"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WellspringUnlockPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> buffer.writeVarInt(payload.level()),
                    buffer -> new WellspringUnlockPayload(buffer.readVarInt())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
