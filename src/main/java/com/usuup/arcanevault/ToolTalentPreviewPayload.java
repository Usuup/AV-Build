package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public record ToolTalentPreviewPayload(int mode, List<BlockPos> positions) implements CustomPacketPayload {
    public static final int MODE_NONE = 0;
    public static final int MODE_TIMBER = 1;
    public static final int MODE_VEINMINER = 2;
    public static final int MODE_HARVESTER = 3;
    public static final int MODE_SMS = 4;
    public static final int MODE_BROADWORK = 5;
    public static final int MAX_POSITIONS = 4096;

    public static final Type<ToolTalentPreviewPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "tool_talent_preview"));

    public static final StreamCodec<RegistryFriendlyByteBuf, ToolTalentPreviewPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                int count = Math.min(MAX_POSITIONS, payload.positions().size());
                buffer.writeVarInt(payload.mode());
                buffer.writeVarInt(count);
                for (int i = 0; i < count; i++) buffer.writeLong(payload.positions().get(i).asLong());
            },
            buffer -> {
                int mode = buffer.readVarInt();
                int count = Math.max(0, Math.min(MAX_POSITIONS, buffer.readVarInt()));
                List<BlockPos> positions = new ArrayList<>(count);
                for (int i = 0; i < count; i++) positions.add(BlockPos.of(buffer.readLong()));
                return new ToolTalentPreviewPayload(mode, positions);
            }
    );

    public ToolTalentPreviewPayload {
        mode = mode < MODE_NONE || mode > MODE_BROADWORK ? MODE_NONE : mode;
        positions = List.copyOf(positions.size() > MAX_POSITIONS
                ? positions.subList(0, MAX_POSITIONS) : positions);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
