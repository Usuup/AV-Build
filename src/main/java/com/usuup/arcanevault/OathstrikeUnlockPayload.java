package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client request to claim a completed Sword Oathstrike mastery node. */
public record OathstrikeUnlockPayload(String advancementId) implements CustomPacketPayload {
    public static final Type<OathstrikeUnlockPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathstrike_unlock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, OathstrikeUnlockPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> buffer.writeUtf(payload.advancementId()),
                    buffer -> new OathstrikeUnlockPayload(buffer.readUtf(256)));
    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}