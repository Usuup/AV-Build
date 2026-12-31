package com.usuup.arcanevault;

import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Leyline eligibility and inventory capacity rules.
 *
 * The supported-item tag supplies the initial vanilla tool/equipment families.
 * LeylineItemFlexData applies the server-managed add/remove overrides.
 */
public final class LeylineEnchantment {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline");
    public static final ResourceKey<Enchantment> KEY = ResourceKey.create(
            Registries.ENCHANTMENT,
            ID
    );

    public static final TagKey<Item> SUPPORTED_ITEMS = TagKey.create(
            Registries.ITEM,
            Identifier.fromNamespaceAndPath("minecraft", "enchantable/durability")
    );

    public static final int MAX_COUNTED_STACKS = 5;
    public static final int BASE_CAPACITY = 2_000;

    private LeylineEnchantment() {
    }

    public static int getLevel(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }

        ItemEnchantments enchantments = stack.getOrDefault(
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);

        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(KEY)) {
                return enchantments.getLevel(holder);
            }
        }
        return 0;
    }

    public static boolean isSupportedStack(ItemStack stack) {
        return LeylineItemFlexState.isSupportedStack(stack);
    }

    public static boolean isEligibleLeylineStack(ItemStack stack) {
        return isSupportedStack(stack) && getLevel(stack) >= 1;
    }

    /**
     * Counts Leyline-enchanted ItemStacks directly in personal inventory slots.
     * Each occupied slot contributes one stack, irrespective of stack item count.
     */
    public static int countEligibleStacks(ServerPlayer player) {
        if (player == null) {
            return 0;
        }

        int count = 0;
        for (int slot = 0; slot < 36 && count < MAX_COUNTED_STACKS; slot++) {
            if (isEligibleLeylineStack(player.getInventory().getItem(slot))) {
                count++;
            }
        }

        EquipmentSlot[] armorSlots = {
                EquipmentSlot.HEAD,
                EquipmentSlot.CHEST,
                EquipmentSlot.LEGS,
                EquipmentSlot.FEET
        };
        for (EquipmentSlot slot : armorSlots) {
            if (count >= MAX_COUNTED_STACKS) {
                break;
            }
            if (isEligibleLeylineStack(player.getItemBySlot(slot))) {
                count++;
            }
        }

        if (count < MAX_COUNTED_STACKS && isEligibleLeylineStack(player.getOffhandItem())) {
            count++;
        }

        return Math.min(count, MAX_COUNTED_STACKS);
    }

    public static int capacityForCount(int stackCount) {
        int count = Math.max(0, Math.min(MAX_COUNTED_STACKS, stackCount));
        if (count == 0) {
            return 0;
        }
        return BASE_CAPACITY << (count - 1);
    }

    /** Dynamic Enchantment Upgrade ceiling: the existing Leyline bank multiplier is reused. */
    public static int getMaximumUpgradeLevel(ServerPlayer player, ItemStack target) {
        if (player == null) return 0;
        int carried = countEligibleStacks(player);
        // The target is moved into the upgrade input slot while the menu is open.
        if (isEligibleLeylineStack(target)) carried++;
        carried = Math.min(MAX_COUNTED_STACKS, carried);
        if (carried <= 0) return 0;
        int existingMultiplier = capacityForCount(carried) / BASE_CAPACITY;
        return 32 * existingMultiplier;
    }

    public static int getCapacity(ServerPlayer player) {
        return capacityForCount(countEligibleStacks(player));
    }

    /** Highest carried Leyline level; the former Wellspring tiers map to levels I–III. */
    public static int getHighestCarriedLevel(ServerPlayer player) {
        if (player == null) return 0;
        int highest = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (isEligibleLeylineStack(stack)) highest = Math.max(highest, getLevel(stack));
        }
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST,
                EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack stack = player.getItemBySlot(slot);
            if (isEligibleLeylineStack(stack)) highest = Math.max(highest, getLevel(stack));
        }
        ItemStack offhand = player.getOffhandItem();
        if (isEligibleLeylineStack(offhand)) highest = Math.max(highest, getLevel(offhand));
        return highest;
    }

    /** Former Wellspring I/II/III player XP multipliers: 2×, 3×, and 4×. */
    public static int applyPlayerExperienceMultiplier(ServerPlayer player, int amount) {
        if (amount <= 0) return amount;
        int tier = Math.min(3, getHighestCarriedLevel(player));
        return multiplySafely(amount, 1 + tier);
    }

    /** Former Wellspring I/II/III Leyline-orb accounting multipliers: 3×, 5×, and 7×. */
    public static int applyLeylineOrbMultiplier(ServerPlayer player, int amount) {
        if (amount <= 0) return amount;
        int tier = Math.min(3, getHighestCarriedLevel(player));
        return multiplySafely(amount, 1 + 2 * tier);
    }

    private static int multiplySafely(int amount, int multiplier) {
        return (int) Math.min(Integer.MAX_VALUE, (long) amount * multiplier);
    }
}
