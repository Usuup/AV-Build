package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to purchase exactly the next Hoardhold level. */
public record HoardholdUnlockPayload(int requestedLevel) implements CustomPacketPayload {
    public static final Type<HoardholdUnlockPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "hoardhold_unlock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HoardholdUnlockPayload> CODEC =
            StreamCodec.of((buffer, payload) -> buffer.writeVarInt(payload.requestedLevel()),
                    buffer -> new HoardholdUnlockPayload(buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
