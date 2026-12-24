package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record UtilityTalentProgressPayload(
        int harvester, int smartMineSelector, int timber, boolean ironAxe,
        int veinminer, boolean ironPickaxe, int broadworkTalents, boolean broadworkTool)
        implements CustomPacketPayload {
    public static final Type<UtilityTalentProgressPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "utility_talent_progress"));
    public static final StreamCodec<RegistryFriendlyByteBuf, UtilityTalentProgressPayload> CODEC =
            StreamCodec.of((buffer, payload) -> {
                buffer.writeVarInt(payload.harvester());
                buffer.writeVarInt(payload.smartMineSelector());
                buffer.writeVarInt(payload.timber());
                buffer.writeBoolean(payload.ironAxe());
                buffer.writeVarInt(payload.veinminer());
                buffer.writeBoolean(payload.ironPickaxe());
                buffer.writeVarInt(payload.broadworkTalents());
                buffer.writeBoolean(payload.broadworkTool());
            }, buffer -> new UtilityTalentProgressPayload(
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(), buffer.readBoolean(),
                    buffer.readVarInt(), buffer.readBoolean(), buffer.readVarInt(), buffer.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
