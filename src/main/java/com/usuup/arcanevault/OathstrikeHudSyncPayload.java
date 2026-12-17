package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record OathstrikeHudSyncPayload(boolean visible, int charges, int maxCharges, int refillTicks, int cooldownTicks)
        implements CustomPacketPayload {
    public static final Type<OathstrikeHudSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathstrike_hud_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OathstrikeHudSyncPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeBoolean(payload.visible());
                buffer.writeVarInt(payload.charges());
                buffer.writeVarInt(payload.maxCharges());
                buffer.writeVarInt(payload.refillTicks());
                buffer.writeVarInt(payload.cooldownTicks());
            },
            buffer -> new OathstrikeHudSyncPayload(
                    buffer.readBoolean(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readVarInt(),
                    buffer.readVarInt()
            )
    );

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
