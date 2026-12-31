package com.usuup.arcanevault;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.util.Prediction;

public final class EnchantmentUpgradeMenu extends AbstractContainerMenu {
    public static final MenuType<EnchantmentUpgradeMenu> TYPE = Registry.register(
            BuiltInRegistries.MENU,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "enchantment_upgrade"),
            new MenuType<>(EnchantmentUpgradeMenu::new, FeatureFlags.DEFAULT_FLAGS));

    private final SimpleContainer inputs;

    public static void register() { /* Forces MenuType registration during common initialization. */ }

    /** Client constructor. The four input slots are synchronized by the vanilla menu protocol. */
    public EnchantmentUpgradeMenu(int containerId, Inventory inventory) {
        this(containerId, inventory, new SimpleContainer(4));
    }

    /** Server constructor with a temporary four-slot input container. */
    public EnchantmentUpgradeMenu(int containerId, Inventory inventory, SimpleContainer inputs) {
        super(TYPE, containerId);
        this.inputs = inputs;
        checkContainerSize(inputs, 4);

        addSlot(new Slot(inputs, 0, 18, 54));
        addSlot(new Slot(inputs, 1, 62, 54));
        addSlot(new Slot(inputs, 2, 106, 54));
        addSlot(new Slot(inputs, 3, 150, 54));

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(inventory, column + row * 9 + 9,
                        8 + column * 18, 160 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(inventory, column, 8 + column * 18, 218));
        }
    }

    public SimpleContainer inputs() { return inputs; }

    @Override
    public ItemStack quickMoveStack(Player player, int slotIndex) {
        if (slotIndex < 0 || slotIndex >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(slotIndex);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;

        ItemStack source = slot.getItem();
        ItemStack original = source.copy();
        if (slotIndex < 4) {
            if (!moveItemStackTo(source, 4, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(source, 0, 4, false)) {
            return ItemStack.EMPTY;
        }

        if (source.isEmpty()) slot.set(ItemStack.EMPTY);
        else slot.setChanged();
        if (source.getCount() == original.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, source);
        return original;
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player == null || player.level().isClientSide()) return;
        for (int slot = 0; slot < 4; slot++) {
            ItemStack stack = inputs.removeItemNoUpdate(slot);
            if (stack.isEmpty()) continue;
            if (!player.getInventory().add(stack)) player.drop(stack, false, Prediction.SERVER_ONLY);
        }
    }

    @Override
    public boolean stillValid(Player player) {
        return player != null && player.isAlive();
    }
}
