package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record OathstrikeQuestSyncPayload(
        int parries, int counterKills, int strikeKills, double lungeDistance, int whirlwindKills,
        boolean hasFinalSword, int swordLevel)
        implements CustomPacketPayload {
    public static final Type<OathstrikeQuestSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathstrike_quest_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, OathstrikeQuestSyncPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.parries());
                buffer.writeVarInt(payload.counterKills());
                buffer.writeVarInt(payload.strikeKills());
                buffer.writeDouble(payload.lungeDistance());
                buffer.writeVarInt(payload.whirlwindKills());
                buffer.writeBoolean(payload.hasFinalSword());
                buffer.writeVarInt(payload.swordLevel());
            },
            buffer -> new OathstrikeQuestSyncPayload(
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readDouble(), buffer.readVarInt(), buffer.readBoolean(), buffer.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
