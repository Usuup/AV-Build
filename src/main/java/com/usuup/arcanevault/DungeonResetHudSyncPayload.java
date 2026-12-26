package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record DungeonResetHudSyncPayload(boolean visible, int processedChunks, int totalChunks) implements CustomPacketPayload {
    public static final Type<DungeonResetHudSyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_reset_hud_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonResetHudSyncPayload> CODEC = StreamCodec.of(
        (buffer, payload) -> { buffer.writeBoolean(payload.visible()); buffer.writeVarInt(payload.processedChunks()); buffer.writeVarInt(payload.totalChunks()); },
        buffer -> new DungeonResetHudSyncPayload(buffer.readBoolean(), buffer.readVarInt(), buffer.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
