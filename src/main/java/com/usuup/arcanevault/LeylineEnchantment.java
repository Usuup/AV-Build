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
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline_supported")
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

    public static int getCapacity(ServerPlayer player) {
        return capacityForCount(countEligibleStacks(player));
    }
}
