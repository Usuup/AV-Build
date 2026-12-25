package com.usuup.arcanevault;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public final class RiftvaultMenu extends AbstractContainerMenu {
    public static final MenuType<RiftvaultMenu> TYPE = Registry.register(
            BuiltInRegistries.MENU,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "riftvault"),
            new MenuType<>(RiftvaultMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static void register() { /* Forces menu type registration during common initialization. */ }

    private final Container storage;
    private final int storageSlots;
    private final int rows;
    private final int inventoryTop;

    /** Client constructor; capacity is delivered immediately before the menu-open packet. */
    public RiftvaultMenu(int containerId, Inventory playerInventory) {
        this(containerId, playerInventory, new SimpleContainer(RiftvaultClientState.capacity()));
    }

    /** Server constructor with the player's persistent attachment-backed container. */
    public RiftvaultMenu(int containerId, Inventory playerInventory, ServerPlayer player) {
        this(containerId, playerInventory, new RiftvaultContainer(player, RiftvaultService.getCapacity(player)));
    }

    private RiftvaultMenu(int containerId, Inventory playerInventory, Container storage) {
        super(TYPE, containerId);
        this.storage = storage;
        this.storageSlots = storage.getContainerSize();
        this.rows = storageSlots / 9;

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(storage, column + row * 9, 8 + column * 18, 18 + row * 18));
            }
        }

        inventoryTop = 18 + rows * 18 + 31;
        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(playerInventory, column + row * 9 + 9,
                        8 + column * 18, inventoryTop + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(playerInventory, column, 8 + column * 18, inventoryTop + 58));
        }
    }

    public int rows() { return rows; }
    public int capacity() { return storageSlots; }
    public int inventoryTop() { return inventoryTop; }
    public int screenHeight() { return inventoryTop + 58 + 18 + 10; }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;

        ItemStack source = slot.getItem();
        ItemStack original = source.copy();
        if (slotIndex < storageSlots) {
            if (!moveItemStackTo(source, storageSlots, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(source, 0, storageSlots, false)) {
            return ItemStack.EMPTY;
        }

        if (source.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        if (source.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, source);
        return original;
    }

    @Override
    public boolean stillValid(Player player) {
        return player != null && player.isAlive();
    }
}
