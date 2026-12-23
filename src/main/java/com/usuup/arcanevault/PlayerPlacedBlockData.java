package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;
import java.util.HashSet;
import java.util.Set;

/** Per-dimension record of player-placed SMS target blocks. */
public final class PlayerPlacedBlockData extends SavedData {
    private static final Codec<PlayerPlacedBlockData> CODEC = Codec.LONG.listOf().xmap(
            PlayerPlacedBlockData::fromList, PlayerPlacedBlockData::toList);
    private static final SavedDataType<PlayerPlacedBlockData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "player_placed_sms_blocks"),
            PlayerPlacedBlockData::new, CODEC, null);

    private final Set<Long> positions = new HashSet<>();

    public PlayerPlacedBlockData() {}

    private static PlayerPlacedBlockData fromList(List<Long> values) {
        PlayerPlacedBlockData data = new PlayerPlacedBlockData();
        data.positions.addAll(values);
        return data;
    }

    private List<Long> toList() {
        return new ArrayList<>(positions);
    }

    public static PlayerPlacedBlockData get(net.minecraft.server.level.ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean contains(BlockPos pos) {
        return positions.contains(pos.asLong());
    }

    public boolean add(BlockPos pos) {
        boolean changed = positions.add(pos.asLong());
        if (changed) setDirty();
        return changed;
    }

    public boolean remove(BlockPos pos) {
        boolean changed = positions.remove(pos.asLong());
        if (changed) setDirty();
        return changed;
    }
}
