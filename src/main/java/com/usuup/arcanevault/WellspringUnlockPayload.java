package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to unlock the selected Wellspring advancement node after using the Vessel in inventory. */
public record WellspringUnlockPayload(String advancementId) implements CustomPacketPayload {
    public static final Type<WellspringUnlockPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "wellspring_unlock"));

    public static final StreamCodec<RegistryFriendlyByteBuf, WellspringUnlockPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> buffer.writeUtf(payload.advancementId()),
                    buffer -> new WellspringUnlockPayload(buffer.readUtf(256))
            );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
