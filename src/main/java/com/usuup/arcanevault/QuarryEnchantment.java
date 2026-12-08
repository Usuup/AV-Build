package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.state.BlockState;

public final class QuarryEnchantment {
    private static final ResourceKey<Enchantment> QUARRY = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "quarry")
    );
    private static final ResourceKey<Enchantment> EFFICIENCY = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("minecraft", "efficiency")
    );
    private static final Identifier SPEED_MODIFIER_ID =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "quarry_efficiency");

    private static final String POINTS_KEY = "arcanevault_quarry_points";
    private static final String LAST_PROGRESS_KEY = "arcanevault_quarry_last_progress";
    private static final String LAST_DECAY_KEY = "arcanevault_quarry_last_decay";

    // HOTFIX: Mining progress is currently tracked at successful block-break events;
    // do not inject into the vanilla mining-progress method until a non-invasive hook is verified.
    private static final long DECAY_GRACE_TICKS = 100L;
    private static final long DECAY_INTERVAL_TICKS = 20L;
    private static final int MAIN_INVENTORY_SIZE = 36;

    private QuarryEnchantment() {
    }

    public static void register() {
        // Process each online player once per server tick, regardless of dimension.
        ServerTickEvents.END_SERVER_TICK.register(QuarryEnchantment::onEndServerTick);
    }

    private static void onEndServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isRemoved()) {
                continue;
            }

            long gameTime = player.level().getGameTime();
            boolean inventoryChanged = false;

            // Each ItemStack owns its own progress; unheld tools decay independently.
            // Progress time is refreshed by the successful block-break event.
            for (int slot = 0; slot < MAIN_INVENTORY_SIZE; slot++) {
                inventoryChanged |= processDecay(player.getInventory().getItem(slot), gameTime);
            }
            inventoryChanged |= processDecay(player.getOffhandItem(), gameTime);

            // Process the selected stack explicitly as an additional safety check.
            // The second pass is harmless because the per-stack next-decay timestamp
            // has already been advanced when a decay is applied.
            inventoryChanged |= processDecay(player.getMainHandItem(), gameTime);

            // CustomData is part of the ItemStack component data. Explicitly mark
            // the inventory dirty and sync the active menu after decay changes it.
            if (inventoryChanged) {
                player.getInventory().setChanged();
                player.containerMenu.broadcastChanges();
            }

            // Recalculate every server tick so slot swaps and decay are reflected
            // immediately. Only MINING_EFFICIENCY is modified; no mining-progress
            // Mixin or generic block-break-speed multiplier is used.
            updateMiningEfficiency(player);
        }
    }

    /**
     * Awards hardness-based points after a successful player block break.
     * Each broken block contributes no more than one complete point.
     */
    public static void onBlockBroken(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state) {
        if (player == null || level == null || pos == null || state == null
                || player.getAbilities().instabuild || player.isSpectator()) {
            return;
        }

        ItemStack tool = player.getMainHandItem();
        int quarryLevel = getQuarryLevel(tool);
        if (quarryLevel <= 0 || getEfficiencyLevel(tool) <= 0) {
            return;
        }

        float hardness = state.getDestroySpeed(level, pos);
        if (!Float.isFinite(hardness) || hardness <= 0.0F) {
            return;
        }

        double earnedPoints = Math.min((double) hardness / 3.5D, 1.0D);
        if (earnedPoints > 0.0D) {
            addPoints(tool, earnedPoints, level.getGameTime(), quarryLevel);
        }
    }

    private static void addPoints(ItemStack stack, double amount, long gameTime, int level) {
        int maxStacks = getMaxStacksForLevel(level);
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            double current = readPoints(tag, maxStacks);
            tag.putDouble(POINTS_KEY, Math.min(maxStacks, current + amount));
            tag.putLong(LAST_PROGRESS_KEY, gameTime);
            tag.remove(LAST_DECAY_KEY);
        });
    }

    static boolean processDecay(ItemStack stack, long gameTime) {
        if (stack == null || stack.isEmpty() || gameTime < 0L || !isQuarryActive(stack)) {
            return false;
        }

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return false;
        }

        int maxStacks = getMaxStacksForLevel(getQuarryLevel(stack));
        CompoundTag snapshot = customData.copyTag();
        double points = readPoints(snapshot, maxStacks);
        if (points <= 0.0D) {
            if (snapshot.contains(POINTS_KEY)) {
                CustomData.update(DataComponents.CUSTOM_DATA, stack, QuarryEnchantment::clearProgress);
                return true;
            }
            return false;
        }

        long lastProgress = snapshot.getLongOr(LAST_PROGRESS_KEY, Long.MIN_VALUE);
        if (lastProgress < 0L || lastProgress > gameTime) {
            // Missing, negative, or future timestamps are malformed/stale NBT.
            // Rebase the timer instead of allowing corrupt data to create a huge catch-up loop.
            resetDecayClock(stack, gameTime);
            return true;
        }

        long firstDecayTick = saturatingAdd(lastProgress, DECAY_GRACE_TICKS);
        if (gameTime < firstDecayTick) {
            return false;
        }

        long nextDecayTick = firstDecayTick;
        if (snapshot.contains(LAST_DECAY_KEY)) {
            long lastDecayTick = snapshot.getLongOr(LAST_DECAY_KEY, Long.MIN_VALUE);
            if (lastDecayTick < firstDecayTick || lastDecayTick > gameTime) {
                resetDecayClock(stack, gameTime);
                return true;
            }
            nextDecayTick = saturatingAdd(lastDecayTick, DECAY_INTERVAL_TICKS);
        }

        if (gameTime < nextDecayTick) {
            return false;
        }

        // Calculate elapsed decay intervals arithmetically. The previous loop
        // could run an unbounded number of iterations for stale/corrupt timestamps.
        long overdueIntervals = 1L + (gameTime - nextDecayTick) / DECAY_INTERVAL_TICKS;
        int wholeStacks = getWholeStacks(points);
        if (overdueIntervals >= wholeStacks) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, QuarryEnchantment::clearProgress);
            return true;
        }

        // Since overdueIntervals is now strictly below wholeStacks (maximum 7),
        // this subtraction and timestamp calculation are both tightly bounded.
        double updatedPoints = Math.max(0.0D, points - overdueIntervals);
        long lastAppliedDecayTick = nextDecayTick
                + (overdueIntervals - 1L) * DECAY_INTERVAL_TICKS;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putDouble(POINTS_KEY, updatedPoints);
            tag.putLong(LAST_DECAY_KEY, lastAppliedDecayTick);
        });
        return true;
    }

    private static void resetDecayClock(ItemStack stack, long gameTime) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putLong(LAST_PROGRESS_KEY, gameTime);
            tag.remove(LAST_DECAY_KEY);
        });
    }

    private static long saturatingAdd(long value, long increment) {
        return value > Long.MAX_VALUE - increment ? Long.MAX_VALUE : value + increment;
    }

    private static void clearProgress(CompoundTag tag) {
        tag.remove(POINTS_KEY);
        tag.remove(LAST_PROGRESS_KEY);
        tag.remove(LAST_DECAY_KEY);
    }

    private static double readPoints(CompoundTag tag, int maxStacks) {
        double points = tag.getDoubleOr(POINTS_KEY, 0.0D);
        if (!Double.isFinite(points) || points <= 0.0D) {
            return 0.0D;
        }
        return Math.min(maxStacks, points);
    }

    static void updateMiningEfficiency(ServerPlayer player) {
        AttributeInstance attribute = player.getAttribute(Attributes.MINING_EFFICIENCY);
        if (attribute == null) {
            return;
        }

        double extraEfficiency = getAdditionalEfficiencyContribution(player.getMainHandItem());
        if (extraEfficiency <= 0.0D || !Double.isFinite(extraEfficiency)) {
            attribute.removeModifier(SPEED_MODIFIER_ID);
            return;
        }

        // Efficiency contributes level² + 1 to MINING_EFFICIENCY in vanilla.
        // Quarry scales only that contribution, leaving Haste, fatigue,
        // submerged mining, and generic block-break-speed stages untouched.
        attribute.addOrUpdateTransientModifier(new AttributeModifier(
                SPEED_MODIFIER_ID,
                extraEfficiency,
                AttributeModifier.Operation.ADD_VALUE
        ));
    }

    private static double getAdditionalEfficiencyContribution(ItemStack stack) {
        int efficiencyLevel = getEfficiencyLevel(stack);
        int quarryLevel = getQuarryLevel(stack);
        int stacks = getCurrentStacks(stack);

        if (efficiencyLevel <= 0 || quarryLevel <= 0 || stacks <= 0) {
            return 0.0D;
        }

        double vanillaEfficiencyContribution = (double) efficiencyLevel * efficiencyLevel + 1.0D;
        return vanillaEfficiencyContribution * stacks * getBonusPerStack(quarryLevel);
    }

    private static boolean isQuarryActive(ItemStack stack) {
        return getQuarryLevel(stack) > 0 && getEfficiencyLevel(stack) > 0;
    }

    public static int getQuarryLevel(ItemStack stack) {
        return getEnchantmentLevel(stack, QUARRY);
    }

    public static int getEfficiencyLevel(ItemStack stack) {
        return getEnchantmentLevel(stack, EFFICIENCY);
    }

    private static int getEnchantmentLevel(ItemStack stack, ResourceKey<Enchantment> key) {
        if (stack == null || stack.isEmpty()) {
            return 0;
        }

        ItemEnchantments enchantments = stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(key)) {
                return enchantments.getLevel(holder);
            }
        }
        return 0;
    }

    public static double getCurrentPoints(ItemStack stack) {
        if (stack == null || stack.isEmpty() || getQuarryLevel(stack) <= 0) {
            return 0.0D;
        }

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        return customData == null
                ? 0.0D
                : readPoints(customData.copyTag(), getMaxStacksForLevel(getQuarryLevel(stack)));
    }

    public static int getCurrentStacks(ItemStack stack) {
        return getWholeStacks(getCurrentPoints(stack));
    }

    /**
     * Fractional progress toward the next whole Quarry point.
     * For example, 4.35 stored points returns 0.35 here.
     */
    public static double getFractionalPointProgress(ItemStack stack) {
        double points = getCurrentPoints(stack);
        return Math.max(0.0D, points - Math.floor(points));
    }

    /**
     * Remaining ticks until the next stack is lost.
     * Returns -1 when the stack has points but its timer data is missing.
     */
    public static long getDecayRemainingTicks(ItemStack stack, long gameTime) {
        if (stack == null || stack.isEmpty() || gameTime < 0L || !isQuarryActive(stack)) {
            return -1L;
        }

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData == null) {
            return -1L;
        }

        CompoundTag tag = customData.copyTag();
        if (!tag.contains(LAST_PROGRESS_KEY)) {
            return -1L;
        }

        long lastProgress = tag.getLongOr(LAST_PROGRESS_KEY, Long.MIN_VALUE);
        if (lastProgress < 0L || lastProgress > gameTime) {
            return -1L;
        }

        long firstDecayTick = saturatingAdd(lastProgress, DECAY_GRACE_TICKS);
        long nextDecayTick = firstDecayTick;
        if (tag.contains(LAST_DECAY_KEY)) {
            long lastDecayTick = tag.getLongOr(LAST_DECAY_KEY, Long.MIN_VALUE);
            if (lastDecayTick < firstDecayTick || lastDecayTick > gameTime) {
                return -1L;
            }
            nextDecayTick = saturatingAdd(lastDecayTick, DECAY_INTERVAL_TICKS);
        }

        return nextDecayTick <= gameTime ? 0L : nextDecayTick - gameTime;
    }

    private static int getWholeStacks(double points) {
        return (int) Math.floor(points + 1.0E-9D);
    }

    public static int getMaxStacksForLevel(int level) {
        return switch (Math.min(level, 3)) {
            case 1 -> 3;
            case 2 -> 5;
            case 3 -> 7;
            default -> 0;
        };
    }

    /**
     * Returns the percentage of Efficiency's (level^2 + 1) contribution added
     * by each full Quarry stack. This is not a percentage of total tool speed.
     */
    public static double getBonusPerStack(int level) {
        return switch (Math.min(level, 3)) {
            case 1 -> 0.10D;
            case 2 -> 0.12D;
            case 3 -> 0.16D;
            default -> 0.0D;
        };
    }

    public static double getCurrentBonusPercent(ItemStack stack) {
        return getCurrentStacks(stack) * getBonusPerStack(getQuarryLevel(stack));
    }
}
