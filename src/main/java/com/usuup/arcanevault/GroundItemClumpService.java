package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** Server-side ground-item clumps. Visible ItemStack counts always remain vanilla-valid. */
public final class GroundItemClumpService {
    public static final int MAX_CLUMP_COUNT = 512;
    private static final String HOARDHOLD_TAG = "arcanevault_hoardhold_material";
    public static final AttachmentType<Integer> TOTAL_COUNT = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ground_item_clump_count"), Codec.INT);

    private GroundItemClumpService() {}

    public static void register() {
        // Forces persistent entity attachment registration during mod initialization.
    }

    public static boolean isEnabled() {
        return !FabricLoader.getInstance().isModLoaded("item_clumps");
    }

    public static boolean isEnabledForGameTest(boolean itemClumpsDetected) {
        return !itemClumpsDetected;
    }

    public static int totalCount(ItemEntity entity) {
        if (entity == null || entity.getItem().isEmpty()) return 0;
        int visible = entity.getItem().getCount();
        if (!isEnabled()) return visible;
        int stored = entity.getAttachedOrElse(TOTAL_COUNT, visible);
        return Math.max(visible, Math.min(MAX_CLUMP_COUNT, stored));
    }

    /** Normalize unexpected over-limit stacks before they can be serialized by EntityStorage. */
    public static void normalizeItemStack(ItemEntity entity, ItemStack stack) {
        if (!isEnabled() || entity == null || stack == null || stack.isEmpty()
                || entity.level().isClientSide()) return;
        int total = stack.getCount();
        int max = stack.getMaxStackSize();
        if (total <= max) return;

        boolean hoardholdEligible = isHoardholdEligible(entity);
        int firstPile = Math.min(MAX_CLUMP_COUNT, total);
        entity.setItem(stack.copyWithCount(max));
        entity.setAttached(TOTAL_COUNT, firstPile);

        int remaining = total - firstPile;
        while (remaining > 0) {
            int pileCount = Math.min(MAX_CLUMP_COUNT, remaining);
            ItemEntity extra = new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                    stack.copyWithCount(Math.min(pileCount, max)));
            extra.setTarget(target(entity));
            if (entity.getOwner() != null) extra.setThrower(entity.getOwner());
            if (hoardholdEligible) markHoardholdEligible(extra);
            extra.setAttached(TOTAL_COUNT, pileCount);
            entity.level().addFreshEntity(extra);
            remaining -= pileCount;
        }
    }

    public static void setTotalCount(ItemEntity entity, int count) {
        if (!isEnabled() || entity == null || entity.isRemoved()) return;
        if (count <= 0) {
            entity.setAttached(TOTAL_COUNT, 0);
            entity.discard();
            return;
        }
        ItemStack current = entity.getItem();
        if (current.isEmpty()) {
            entity.discard();
            return;
        }
        int bounded = Math.min(MAX_CLUMP_COUNT, count);
        int visible = Math.min(bounded, current.getMaxStackSize());
        if (current.getCount() != visible) entity.setItem(current.copyWithCount(visible));
        entity.setAttached(TOTAL_COUNT, bounded);
    }

    public static void tick(ItemEntity entity) {
        if (!isEnabled() || entity == null || entity.isRemoved()
                || entity.level().isClientSide() || entity.getAge() == -32768 || entity.getAge() >= 6000
                || entity.hasPickUpDelay() || entity.getItem().isEmpty()
                || Math.floorMod(entity.getAge(), 4) != 0) return;
        mergeNearby(entity);
    }

    private static void mergeNearby(ItemEntity entity) {
        int current = totalCount(entity);
        if (current >= MAX_CLUMP_COUNT) return;
        AABB nearby = entity.getBoundingBox().inflate(0.75D, 0.25D, 0.75D);
        List<ItemEntity> candidates = entity.level().getEntitiesOfClass(
                ItemEntity.class, nearby, other -> other != entity && !other.isRemoved());
        for (ItemEntity other : candidates) {
            if (current >= MAX_CLUMP_COUNT || entity.isRemoved()) break;
            if (other.getId() < entity.getId() || other.getAge() >= 6000
                    || other.hasPickUpDelay() || other.getAge() == -32768 || other.getItem().isEmpty()) continue;
            if (!Objects.equals(target(entity), target(other))) continue;
            if (isHoardholdEligible(entity) != isHoardholdEligible(other)) continue;
            if (!ItemStack.isSameItemSameComponents(entity.getItem(), other.getItem())) continue;
            int sourceCount = totalCount(other);
            int moved = Math.min(MAX_CLUMP_COUNT - current, sourceCount);
            if (moved <= 0) continue;
            current += moved;
            setTotalCount(entity, current);
            setTotalCount(other, sourceCount - moved);
        }
    }

    public static boolean shouldHandlePlayerTouch(ItemEntity entity, Player player) {
        if (!isEnabled() || entity == null || player == null || entity.level().isClientSide()) return false;
        int total = totalCount(entity);
        boolean hoardhold = player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && HoardholdService.canCapture(serverPlayer, entity);
        return hoardhold || total > entity.getItem().getMaxStackSize();
    }

    /** Returns true when custom handling owns this pickup attempt. */
    public static boolean handlePlayerTouch(ItemEntity entity, Player player) {
        if (!isEnabled() || entity == null || player == null || entity.level().isClientSide()) return false;
        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer
                && HoardholdService.canCapture(serverPlayer, entity)) {
            return HoardholdService.handlePickup(serverPlayer, entity);
        }
        int total = totalCount(entity);
        if (total <= entity.getItem().getMaxStackSize()) return false;
        if (entity.hasPickUpDelay() || !canPlayerPickup(entity, player)) return true;

        ItemStack template = entity.getItem();
        int remaining = total;
        int pickedUp = 0;
        while (remaining > 0) {
            int amount = Math.min(remaining, template.getMaxStackSize());
            ItemStack attempt = template.copyWithCount(amount);
            int moved;
            if (player instanceof ServerPlayer serverPlayer) {
                moved = HoardholdService.insertIntoMainInventory(serverPlayer, attempt);
            } else {
                player.getInventory().add(attempt);
                moved = amount - (attempt.isEmpty() ? 0 : attempt.getCount());
            }
            if (moved <= 0) break;
            remaining -= moved;
            pickedUp += moved;
        }
        if (pickedUp > 0) {
            player.take(entity, pickedUp);
            player.awardStat(Stats.ITEM_PICKED_UP.get(template.getItem()), pickedUp);
            player.onItemPickup(entity);
        }
        setTotalCount(entity, remaining);
        return true;
    }

    public static boolean canPlayerPickup(ItemEntity entity, Player player) {
        if (entity == null || player == null) return false;
        UUID target = target(entity);
        return target == null || target.equals(player.getUUID());
    }

    private static UUID target(ItemEntity entity) {
        return ((ItemEntityClumpAccess) entity).arcanevault$getTarget();
    }

    public static void markHoardholdEligible(ItemEntity entity) {
        if (entity != null) entity.addTag(HOARDHOLD_TAG);
    }

    public static boolean isHoardholdEligible(ItemEntity entity) {
        return entity != null && entity.entityTags().contains(HOARDHOLD_TAG);
    }

    public static void spawnClump(ServerLevel level, double x, double y, double z,
                                  ItemStack template, int count, boolean hoardholdEligible) {
        if (level == null || template == null || template.isEmpty() || count <= 0) return;
        int remaining = count;
        while (remaining > 0) {
            int amount = isEnabled()
                    ? Math.min(MAX_CLUMP_COUNT, remaining)
                    : Math.min(template.getMaxStackSize(), remaining);
            int visible = Math.min(amount, template.getMaxStackSize());
            ItemEntity entity = new ItemEntity(level, x, y, z, template.copyWithCount(visible));
            if (hoardholdEligible) markHoardholdEligible(entity);
            if (isEnabled()) setTotalCount(entity, amount);
            level.addFreshEntity(entity);
            remaining -= amount;
        }
    }

    static void mergeNearbyForGameTest(ItemEntity entity) {
        if (isEnabled()) mergeNearby(entity);
    }

    static void setTotalCountForGameTest(ItemEntity entity, int count) {
        setTotalCount(entity, count);
    }

    static int totalCountForGameTest(ItemEntity entity) {
        return totalCount(entity);
    }
}
