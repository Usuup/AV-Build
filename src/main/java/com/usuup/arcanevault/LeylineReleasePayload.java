package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record LeylineReleasePayload(boolean released) implements CustomPacketPayload {
    public static final Type<LeylineReleasePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline_release"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LeylineReleasePayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> buffer.writeBoolean(payload.released()),
                    buffer -> new LeylineReleasePayload(buffer.readBoolean())
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
