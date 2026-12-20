package com.usuup.arcanevault;

import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;

/**
 * Server-side rules for the two fixed-cost Custom Anvil Transaction tiers.
 *
 * This class is the transaction rules/service layer. The AnvilMenuMixin is
 * intentionally only registered as a common mixin scaffold in this change;
 * menu preview/take integration is a separate implementation step.
 *
 * This legacy 30/35-level prototype is retained for its existing regression tests.
 * Stage 1 First Forging does not call this class; it uses OathboundService.
 */
public final class CustomAnvilTransaction {
    private static final String CATALYST_MARKER = "arcanevault_custom_catalyst";
    private static final String CATALYST_TIER = "arcanevault_catalyst_tier";
    private static final String BOUND_ITEM_STATE = "arcanevault_bound_item_state";

    private CustomAnvilTransaction() {
    }

    public enum Tier {
        TIER_1(30, "tier_1"),
        TIER_2(35, "tier_2");

        private final int xpCost;
        private final String markerValue;

        Tier(int xpCost, String markerValue) {
            this.xpCost = xpCost;
            this.markerValue = markerValue;
        }

        public int xpCost() {
            return xpCost;
        }
    }

    /**
     * Adds an ArcaneVault-only marker to a catalyst. Display name and lore are
     * deliberately not used for validation.
     */
    public static void markCatalyst(ItemStack stack, Tier tier) {
        if (stack == null || stack.isEmpty() || tier == null) {
            return;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putBoolean(CATALYST_MARKER, true);
            tag.putString(CATALYST_TIER, tier.markerValue);
        });
    }

    public static boolean hasValidCatalyst(ItemStack stack, Tier tier) {
        if (stack == null || stack.isEmpty() || tier == null || stack.getCount() < 1) {
            return false;
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return false;
        }
        CompoundTag tag = data.copyTag();
        return tag.getBooleanOr(CATALYST_MARKER, false)
                && tier.markerValue.equals(tag.getStringOr(CATALYST_TIER, ""));
    }

    public static boolean isBoundItem(ItemStack stack) {
        return readItemState(stack).equals("bound");
    }

    public static boolean isFinalized(ItemStack stack) {
        return readItemState(stack).equals("finalized");
    }

    private static String readItemState(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return "";
        }
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getStringOr(BOUND_ITEM_STATE, "");
    }

    private static void writeItemState(ItemStack stack, String state) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(BOUND_ITEM_STATE, state));
    }

    private static boolean isEligibleSword(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getCount() == 1
                && (stack.is(Items.DIAMOND_SWORD) || stack.is(Items.NETHERITE_SWORD));
    }

    /**
     * Applies one transaction to the supplied server-authoritative stacks.
     * Survival/Adventure players must have the exact tier cost in XP levels;
     * Creative follows vanilla Anvil XP behavior and pays no levels.
     *
     * The caller must invoke this only from the authoritative output-take path,
     * never while building an Anvil preview.
     */
    public static boolean execute(ServerPlayer player, ItemStack target, ItemStack catalyst, Tier tier) {
        if (player == null || player.isRemoved() || player.isSpectator()
                || target == catalyst || !isEligibleSword(target) || !hasValidCatalyst(catalyst, tier)) {
            return false;
        }

        String itemState = readItemState(target);
        if (tier == Tier.TIER_1) {
            // Fail closed if the item already carries any ArcaneVault state,
            // including an unknown/corrupted value.
            if (!itemState.isEmpty()) {
                return false;
            }
        } else if (tier == Tier.TIER_2) {
            if (!itemState.equals("bound")) {
                return false;
            }
        } else {
            return false;
        }

        boolean creative = player.getAbilities().instabuild;
        if (!creative && player.experienceLevel < tier.xpCost()) {
            return false;
        }

        // All validation is complete before any state, XP, or inventory mutation.
        if (tier == Tier.TIER_1) {
            writeItemState(target, "bound");
        } else {
            writeItemState(target, "finalized");
        }

        if (!creative) {
            player.giveExperienceLevels(-tier.xpCost());
        }
        catalyst.shrink(1);
        return true;
    }

    public static final int FINAL_FORGING_XP_COST = 30;

    public static ItemStack createFinalForgingPreview(ItemStack target, ItemStack sigil) {
        return OathkeeperFinalForgingService.createFinalForgingPreview(target, sigil);
    }

    public static boolean canTakeFinalForging(Player player, ItemStack target, ItemStack sigil) {
        return OathkeeperFinalForgingService.canTakeFinalForging(player, target, sigil);
    }

    public static boolean commitFinalForging(ServerPlayer player, ItemStack target, ItemStack sigil, ItemStack output) {
        return OathkeeperFinalForgingService.commitFinalForging(player, target, sigil, output);
    }
}
