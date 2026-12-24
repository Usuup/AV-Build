package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Server-authoritative Hoardhold state for the Talent Tree requirement panel. */
public record HoardholdProgressPayload(
        int level, int processedBlocks, int utilityTalents,
        boolean bundle, boolean chest, boolean hopper, boolean shulkerBox,
        int storedItems, int capacity) implements CustomPacketPayload {
    public static final Type<HoardholdProgressPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "hoardhold_progress"));
    public static final StreamCodec<RegistryFriendlyByteBuf, HoardholdProgressPayload> CODEC =
            StreamCodec.of((buffer, payload) -> {
                buffer.writeVarInt(payload.level());
                buffer.writeVarInt(payload.processedBlocks());
                buffer.writeVarInt(payload.utilityTalents());
                buffer.writeBoolean(payload.bundle());
                buffer.writeBoolean(payload.chest());
                buffer.writeBoolean(payload.hopper());
                buffer.writeBoolean(payload.shulkerBox());
                buffer.writeVarInt(payload.storedItems());
                buffer.writeVarInt(payload.capacity());
            }, buffer -> new HoardholdProgressPayload(
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt(),
                    buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(), buffer.readBoolean(),
                    buffer.readVarInt(), buffer.readVarInt()));

    public HoardholdProgressPayload {
        level = Math.max(0, Math.min(7, level));
        processedBlocks = Math.max(0, Math.min(6144, processedBlocks));
        utilityTalents = Math.max(0, Math.min(5, utilityTalents));
        storedItems = Math.max(0, Math.min(1_000_000, storedItems));
        capacity = Math.max(0, Math.min(512, capacity));
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
