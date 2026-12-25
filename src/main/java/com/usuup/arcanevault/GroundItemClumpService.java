package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.stats.Stats;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;

import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative ground-item clumps with vanilla-valid visible stacks. */
public final class GroundItemClumpService {
    public static final int MAX_CLUMP_COUNT = 512;
    private static final String DISTINCT_DROP_TAG = "arcanevault_distinct_drop";
    private static final Map<Integer, Set<ServerPlayer>> TRACKING_PLAYERS = new HashMap<>();
    public static final AttachmentType<Integer> TOTAL_COUNT = AttachmentRegistry.createPersistent(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ground_item_clump_count"), Codec.INT);

    private GroundItemClumpService() {}

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(GroundItemClumpTotalPayload.TYPE, GroundItemClumpTotalPayload.CODEC);
        EntityTrackingEvents.START_TRACKING.register((tracked, player) -> {
            if (tracked instanceof ItemEntity item && isEnabled()) {
                TRACKING_PLAYERS.computeIfAbsent(item.getId(), ignored -> new HashSet<>()).add(player);
                sendTotal(player, item, totalCount(item));
            }
        });
        EntityTrackingEvents.STOP_TRACKING.register((tracked, player) -> {
            if (tracked instanceof ItemEntity item) {
                Set<ServerPlayer> players = TRACKING_PLAYERS.get(item.getId());
                if (players != null) {
                    players.remove(player);
                    if (players.isEmpty()) TRACKING_PLAYERS.remove(item.getId());
                }
            }
        });
    }

    private static void sendTotal(ServerPlayer player, ItemEntity entity, int total) {
        if (ServerPlayNetworking.canSend(player, GroundItemClumpTotalPayload.TYPE)) {
            ServerPlayNetworking.send(player, new GroundItemClumpTotalPayload(entity.getId(), Math.max(0, total)));
        }
    }

    private static void syncTotalToTrackers(ItemEntity entity, int total) {
        Set<ServerPlayer> players = TRACKING_PLAYERS.get(entity.getId());
        if (players == null || players.isEmpty()) return;
        for (ServerPlayer player : Set.copyOf(players)) {
            if (player.isRemoved() || player.level() != entity.level()) {
                players.remove(player);
            } else {
                sendTotal(player, entity, total);
            }
        }
        if (players.isEmpty()) TRACKING_PLAYERS.remove(entity.getId());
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
        int synced = ((ItemEntityClumpAccess) entity).arcanevault$getSyncedClumpCount();
        if (entity.level().isClientSide()) {
            Integer cached = GroundItemClumpClientCache.get(entity.getId());
            if (cached != null) return Math.max(visible, Math.min(MAX_CLUMP_COUNT, cached));
            if (synced > visible) return Math.min(MAX_CLUMP_COUNT, synced);
        }
        int stored = entity.getAttachedOrElse(TOTAL_COUNT, visible);
        return Math.max(visible, Math.min(MAX_CLUMP_COUNT, stored));
    }

    /** Normalize over-limit incoming stacks before EntityStorage or vanilla pickup can discard data. */
    public static void normalizeItemStack(ItemEntity entity, ItemStack stack) {
        if (!isEnabled() || entity == null || stack == null || stack.isEmpty()
                || entity.level().isClientSide()) return;
        int total = stack.getCount();
        int max = stack.getMaxStackSize();
        if (total <= max) return;

        // Invalid over-count non-stackables are split into independent one-count entities, never clumped.
        if (max <= 1) {
            entity.setItem(stack.copyWithCount(1));
            for (int i = 1; i < total; i++) {
                ItemEntity extra = new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                        stack.copyWithCount(1));
                extra.setTarget(target(entity));
                if (entity.getOwner() != null) extra.setThrower(entity.getOwner());
                if (isDistinctDrop(entity)) markDistinctDrop(extra);
                entity.level().addFreshEntity(extra);
            }
            return;
        }

        boolean distinctDrop = isDistinctDrop(entity);
        int firstPile = Math.min(MAX_CLUMP_COUNT, total);
        entity.setItem(stack.copyWithCount(max));
        entity.setAttached(TOTAL_COUNT, firstPile);
        ((ItemEntityClumpAccess) entity).arcanevault$setSyncedClumpCount(firstPile);
        syncTotalToTrackers(entity, firstPile);

        int remaining = total - firstPile;
        while (remaining > 0) {
            int pileCount = Math.min(MAX_CLUMP_COUNT, remaining);
            ItemEntity extra = new ItemEntity(entity.level(), entity.getX(), entity.getY(), entity.getZ(),
                    stack.copyWithCount(Math.min(pileCount, max)));
            extra.setTarget(target(entity));
            if (entity.getOwner() != null) extra.setThrower(entity.getOwner());
            if (distinctDrop) markDistinctDrop(extra);
            extra.setAttached(TOTAL_COUNT, pileCount);
            ((ItemEntityClumpAccess) extra).arcanevault$setSyncedClumpCount(pileCount);
            entity.level().addFreshEntity(extra);
            remaining -= pileCount;
        }
    }

    public static void setTotalCount(ItemEntity entity, int count) {
        if (!isEnabled() || entity == null || entity.isRemoved()) return;
        if (count <= 0) {
            entity.setAttached(TOTAL_COUNT, 0);
            ((ItemEntityClumpAccess) entity).arcanevault$setSyncedClumpCount(0);
            syncTotalToTrackers(entity, 0);
            TRACKING_PLAYERS.remove(entity.getId());
            entity.discard();
            return;
        }
        ItemStack current = entity.getItem();
        if (current.isEmpty() || current.getMaxStackSize() <= 1) return;
        int bounded = Math.min(MAX_CLUMP_COUNT, count);
        int visible = Math.min(bounded, current.getMaxStackSize());
        entity.setAttached(TOTAL_COUNT, bounded);
        ((ItemEntityClumpAccess) entity).arcanevault$setSyncedClumpCount(bounded);
        if (current.getCount() != visible) entity.setItem(current.copyWithCount(visible));
        syncTotalToTrackers(entity, bounded);
    }

    public static void tick(ItemEntity entity) {
        if (!isEnabled() || entity == null || entity.isRemoved()
                || entity.level().isClientSide() || entity.getAge() == -32768 || entity.getAge() >= 6000
                || entity.hasPickUpDelay() || entity.getItem().isEmpty()
                || entity.getItem().getMaxStackSize() <= 1
                || Math.floorMod(entity.getAge(), 4) != 0) return;
        mergeNearby(entity);
    }

    private static void mergeNearby(ItemEntity entity) {
        ItemStack currentStack = entity.getItem();
        if (currentStack.isEmpty() || currentStack.getMaxStackSize() <= 1) return;
        int current = totalCount(entity);
        if (current >= MAX_CLUMP_COUNT) return;
        AABB nearby = entity.getBoundingBox().inflate(0.75D, 0.25D, 0.75D);
        List<ItemEntity> candidates = entity.level().getEntitiesOfClass(
                ItemEntity.class, nearby, other -> other != entity && !other.isRemoved());
        for (ItemEntity other : candidates) {
            if (current >= MAX_CLUMP_COUNT || entity.isRemoved()) break;
            if (other.getId() < entity.getId() || other.getAge() >= 6000
                    || other.hasPickUpDelay() || other.getAge() == -32768 || other.getItem().isEmpty()) continue;
            ItemStack otherStack = other.getItem();
            if (otherStack.getMaxStackSize() <= 1 || currentStack.getMaxStackSize() <= 1) continue;
            if (!Objects.equals(target(entity), target(other))) continue;
            if (isDistinctDrop(entity) != isDistinctDrop(other)) continue;
            if (!ItemStack.isSameItemSameComponents(currentStack, otherStack)) continue;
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
        int max = entity.getItem().getMaxStackSize();
        if (max <= 1) return false;
        int total = totalCount(entity);
        return total > max;
    }

    /** Inserts into the 36 vanilla main-inventory slots, preserving vanilla pickup capacity. */
    private static int insertIntoMainInventory(ServerPlayer player, ItemStack offered) {
        if (player == null || offered == null || offered.isEmpty()) return 0;
        int initial = offered.getCount();
        var inventory = player.getInventory();
        for (int slot = 0; slot < 36 && !offered.isEmpty(); slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, offered)) continue;
            int space = existing.getMaxStackSize() - existing.getCount();
            int moved = Math.min(Math.max(0, space), offered.getCount());
            if (moved <= 0) continue;
            existing.grow(moved);
            offered.shrink(moved);
        }
        for (int slot = 0; slot < 36 && !offered.isEmpty(); slot++) {
            if (!inventory.getItem(slot).isEmpty()) continue;
            int moved = Math.min(offered.getCount(), offered.getMaxStackSize());
            inventory.setItem(slot, offered.copyWithCount(moved));
            offered.shrink(moved);
        }
        return initial - offered.getCount();
    }

    /** Returns true when custom handling owns this pickup attempt. */
    public static boolean handlePlayerTouch(ItemEntity entity, Player player) {
        if (!isEnabled() || entity == null || player == null || entity.level().isClientSide()) return false;
        ItemStack template = entity.getItem();
        int max = template.getMaxStackSize();
        if (max <= 1) return false;
        int total = totalCount(entity);
        if (total <= max) return false;
        if (entity.hasPickUpDelay() || !canPlayerPickup(entity, player)) return true;

        int remaining = total;
        int pickedUp = 0;
        while (remaining > 0) {
            int amount = Math.min(remaining, max);
            ItemStack attempt = template.copyWithCount(amount);
            int moved;
            if (player instanceof ServerPlayer serverPlayer) {
                moved = insertIntoMainInventory(serverPlayer, attempt);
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

        // Keep even a zero-capacity pickup alive; only discard after the true total reaches zero.
        setTotalCount(entity, remaining);
        return true;
    }

    /** Atomically transfer only the amount vanilla actually accepted into a Hopper. */
    public static boolean handleHopperPickup(Container container, ItemEntity entity) {
        if (!isEnabled() || container == null || entity == null || entity.isRemoved()
                || entity.level().isClientSide()) return false;
        ItemStack template = entity.getItem();
        int max = template.getMaxStackSize();
        int total = totalCount(entity);
        if (template.isEmpty() || max <= 1 || total <= max) return false;

        int offeredCount = Math.min(template.getCount(), max);
        ItemStack offered = template.copyWithCount(offeredCount);
        ItemStack remainder = HopperBlockEntity.addItem(null, container, offered, null);
        int moved = offeredCount - remainder.getCount();
        if (moved <= 0) return false;

        setTotalCount(entity, total - moved);
        return true;
    }

    /** Preserve the true count when ItemEntity.teleport creates its destination entity. */
    public static void copyClumpAcrossTeleport(ItemEntity source, ItemEntity destination) {
        if (!isEnabled() || source == null || destination == null
                || source.level().isClientSide() || destination.getItem().isEmpty()) return;
        int total = totalCount(source);
        if (total > source.getItem().getMaxStackSize()
                && destination.getItem().getMaxStackSize() > 1) {
            setTotalCount(destination, total);
        }
        if (isDistinctDrop(source)) markDistinctDrop(destination);
    }

    public static boolean canPlayerPickup(ItemEntity entity, Player player) {
        if (entity == null || player == null) return false;
        UUID target = target(entity);
        return target == null || target.equals(player.getUUID());
    }

    private static UUID target(ItemEntity entity) {
        return ((ItemEntityClumpAccess) entity).arcanevault$getTarget();
    }

    public static void markDistinctDrop(ItemEntity entity) {
        if (entity != null) entity.addTag(DISTINCT_DROP_TAG);
    }

    public static boolean isDistinctDrop(ItemEntity entity) {
        return entity != null && entity.entityTags().contains(DISTINCT_DROP_TAG);
    }

    public static void spawnClump(ServerLevel level, double x, double y, double z,
                                  ItemStack template, int count, boolean distinctDrop) {
        if (level == null || template == null || template.isEmpty() || count <= 0) return;
        int max = template.getMaxStackSize();
        int remaining = count;
        while (remaining > 0) {
            int amount = isEnabled() && max > 1
                    ? Math.min(MAX_CLUMP_COUNT, remaining)
                    : Math.min(max, remaining);
            int visible = Math.min(amount, max);
            ItemEntity entity = new ItemEntity(level, x, y, z, template.copyWithCount(visible));
            if (distinctDrop && max > 1) markDistinctDrop(entity);
            if (isEnabled() && max > 1) setTotalCount(entity, amount);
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
