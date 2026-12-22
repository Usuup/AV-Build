package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

/** Per-dimension protection for tree blocks placed by players. */
public final class PlayerPlacedTreeData extends SavedData {
    private static final Codec<PlayerPlacedTreeData> CODEC = Codec.LONG.listOf().xmap(
            PlayerPlacedTreeData::fromList, PlayerPlacedTreeData::toList);
    private static final SavedDataType<PlayerPlacedTreeData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "player_placed_tree_blocks"),
            PlayerPlacedTreeData::new, CODEC, null);
    private final java.util.Set<Long> positions = new java.util.HashSet<>();

    public PlayerPlacedTreeData() {}

    private static PlayerPlacedTreeData fromList(List<Long> values) {
        PlayerPlacedTreeData data = new PlayerPlacedTreeData();
        data.positions.addAll(values);
        return data;
    }

    private List<Long> toList() { return new ArrayList<>(positions); }

    public static PlayerPlacedTreeData get(net.minecraft.server.level.ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public boolean contains(BlockPos pos) { return positions.contains(pos.asLong()); }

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
