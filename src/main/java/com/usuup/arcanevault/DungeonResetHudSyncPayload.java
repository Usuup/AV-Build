package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record DungeonResetHudSyncPayload(boolean visible, int depth, int points, int requiredPoints,
        int exploredBlocks, int requiredBlocks, boolean checking, int checkingTicksRemaining,
        boolean resetting, int processedChunks, int totalChunks) implements CustomPacketPayload {
    public static final Type<DungeonResetHudSyncPayload> TYPE =
            new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_reset_hud_sync"));
    public static final StreamCodec<RegistryFriendlyByteBuf, DungeonResetHudSyncPayload> CODEC = StreamCodec.of(
            (buf, p) -> { buf.writeBoolean(p.visible()); buf.writeVarInt(p.depth()); buf.writeVarInt(p.points());
                buf.writeVarInt(p.requiredPoints()); buf.writeVarInt(p.exploredBlocks()); buf.writeVarInt(p.requiredBlocks());
                buf.writeBoolean(p.checking()); buf.writeVarInt(p.checkingTicksRemaining()); buf.writeBoolean(p.resetting());
                buf.writeVarInt(p.processedChunks()); buf.writeVarInt(p.totalChunks()); },
            buf -> new DungeonResetHudSyncPayload(buf.readBoolean(), buf.readVarInt(), buf.readVarInt(),
                    buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
                    buf.readBoolean(), buf.readVarInt(), buf.readVarInt()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
