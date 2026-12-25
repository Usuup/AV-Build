package com.usuup.arcanevault;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;

/** Menu-backed storage adapter that persists every server-side inventory change to the player attachment. */
public final class RiftvaultContainer extends SimpleContainer {
    private final ServerPlayer owner;
    private boolean initializing = true;

    public RiftvaultContainer(ServerPlayer owner, int capacity) {
        super(Math.max(9, Math.min(63, capacity)));
        this.owner = owner;
        var saved = RiftvaultService.getData(owner).slots();
        for (int slot = 0; slot < getContainerSize(); slot++) {
            if (slot < saved.size()) super.setItem(slot, saved.get(slot).copy());
        }
        initializing = false;
    }

    @Override
    public void setChanged() {
        super.setChanged();
        if (initializing || owner == null || owner.isRemoved()) return;
        ArrayList<ItemStack> contents = new ArrayList<>(getContainerSize());
        for (int slot = 0; slot < getContainerSize(); slot++) contents.add(getItem(slot).copy());
        owner.setAttached(RiftvaultService.PLAYER_DATA, new RiftvaultPlayerData(contents));
    }
}
