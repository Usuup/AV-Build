package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Persistent, per-player Recovery Chest contents and its permanent Dungeon spawn access block. */
public final class DungeonRecoverySavedData extends SavedData {
    private static final long NO_CHEST_POSITION = Long.MIN_VALUE;
    private static final Codec<Map<String, List<ItemStack>>> ITEMS_CODEC =
            Codec.unboundedMap(Codec.STRING, ItemStack.OPTIONAL_CODEC.listOf());
    private static final Codec<DungeonRecoverySavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("chest_position", NO_CHEST_POSITION).forGetter(data -> data.chestPosition),
            ITEMS_CODEC.optionalFieldOf("recovery_items", Map.of()).forGetter(data -> data.recoveryItems)
    ).apply(instance, DungeonRecoverySavedData::new));

    public static final SavedDataType<DungeonRecoverySavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_recovery"),
            DungeonRecoverySavedData::new, CODEC, null);

    private long chestPosition = NO_CHEST_POSITION;
    private final Map<String, List<ItemStack>> recoveryItems = new HashMap<>();

    public DungeonRecoverySavedData() { }

    private DungeonRecoverySavedData(long chestPosition, Map<String, List<ItemStack>> items) {
        this.chestPosition = chestPosition;
        if (items != null) items.forEach((key, stacks) -> {
            if (key == null || stacks == null) return;
            ArrayList<ItemStack> copy = new ArrayList<>();
            for (ItemStack stack : stacks) if (stack != null && !stack.isEmpty()) copy.add(stack.copy());
            if (!copy.isEmpty()) recoveryItems.put(key, copy);
        });
    }

    public static DungeonRecoverySavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    public BlockPos getChestPosition() {
        return chestPosition == NO_CHEST_POSITION ? null : BlockPos.of(chestPosition);
    }

    public void setChestPosition(BlockPos position) {
        if (position == null) return;
        long packed = position.asLong();
        if (chestPosition == packed) return;
        chestPosition = packed;
        setDirty();
    }

    public List<ItemStack> getRecoveryItems(UUID playerId) {
        if (playerId == null) return List.of();
        List<ItemStack> stored = recoveryItems.get(playerId.toString());
        if (stored == null || stored.isEmpty()) return List.of();
        ArrayList<ItemStack> copy = new ArrayList<>(stored.size());
        for (ItemStack stack : stored) if (stack != null && !stack.isEmpty()) copy.add(stack.copy());
        return List.copyOf(copy);
    }

    public int getRecoveryStackCount(UUID playerId) {
        return playerId == null ? 0 : recoveryItems.getOrDefault(playerId.toString(), List.of()).size();
    }

    public boolean hasRecoveryItems(UUID playerId) { return getRecoveryStackCount(playerId) > 0; }

    public boolean hasAnyRecoveryItems() {
        return recoveryItems.values().stream().anyMatch(stacks -> stacks != null && !stacks.isEmpty());
    }

    /** Appends a new death's contents; an earlier unrecovered death is never overwritten. */
    public void addRecoveryItems(UUID playerId, List<ItemStack> additions) {
        if (playerId == null || additions == null || additions.isEmpty()) return;
        String key = playerId.toString();
        ArrayList<ItemStack> combined = new ArrayList<>(getRecoveryItems(playerId));
        for (ItemStack stack : additions) if (stack != null && !stack.isEmpty()) combined.add(stack.copy());
        if (combined.isEmpty()) return;
        recoveryItems.put(key, combined);
        setDirty();
    }

    /** Replaces the visible page while retaining every stack beyond its 54 slots. */
    public void setRecoveryItems(UUID playerId, List<ItemStack> stacks) {
        if (playerId == null) return;
        String key = playerId.toString();
        ArrayList<ItemStack> copy = new ArrayList<>();
        if (stacks != null) for (ItemStack stack : stacks)
            if (stack != null && !stack.isEmpty()) copy.add(stack.copy());
        if (copy.isEmpty()) recoveryItems.remove(key);
        else recoveryItems.put(key, copy);
        setDirty();
    }
}
