package com.usuup.arcanevault;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** One vanilla six-row chest page backed by persistent per-player storage. */
public final class DungeonRecoveryContainer extends SimpleContainer {
    public static final int PAGE_SIZE = 54;
    private final ServerLevel level;
    private final UUID playerId;
    private final List<ItemStack> overflow;
    private boolean ready;

    public DungeonRecoveryContainer(ServerLevel level, UUID playerId) {
        super(PAGE_SIZE);
        this.level = level;
        this.playerId = playerId;
        List<ItemStack> stored = DungeonRecoverySavedData.get(level).getRecoveryItems(playerId);
        int visible = Math.min(PAGE_SIZE, stored.size());
        for (int i = 0; i < visible; i++) super.setItem(i, stored.get(i).copy());
        ArrayList<ItemStack> remaining = new ArrayList<>();
        for (int i = visible; i < stored.size(); i++) remaining.add(stored.get(i).copy());
        overflow = List.copyOf(remaining);
        ready = true;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (!ready) return;
        ArrayList<ItemStack> updated = new ArrayList<>();
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack stack = getItem(i);
            if (!stack.isEmpty()) updated.add(stack.copy());
        }
        for (ItemStack stack : overflow) if (!stack.isEmpty()) updated.add(stack.copy());
        DungeonRecoverySavedData.get(level).setRecoveryItems(playerId, updated);
    }

    public int overflowStackCount() { return overflow.size(); }
}
