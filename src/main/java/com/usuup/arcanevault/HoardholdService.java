package com.usuup.arcanevault;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative Hoardhold progression and per-player overflow storage. */
public final class HoardholdService {
    private static final String NODE_PREFIX = "talent_tree/skill/utility/hoardhold_";
    private static final List<Identifier> TOOL_TALENTS = List.of(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/harvester"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/smart_mine_selector"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/timber"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/veinminer"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/broadwork"));
    private static final Map<UUID, HoardholdInventoryPayload> LAST_INVENTORY_SYNC = new HashMap<>();
    private static int tickCounter;

    public static final AttachmentType<HoardholdPlayerData> PLAYER_DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "hoardhold_player_data"),
            builder -> builder.initializer(HoardholdPlayerData::empty)
                    .persistent(HoardholdPlayerData.CODEC)
                    .copyOnDeath());

    private HoardholdService() {}

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(HoardholdUnlockPayload.TYPE, HoardholdUnlockPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HoardholdProgressPayload.TYPE, HoardholdProgressPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(HoardholdInventoryPayload.TYPE, HoardholdInventoryPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HoardholdUnlockPayload.TYPE,
                (payload, context) -> unlock(context.player(), payload.requestedLevel()));
        ServerTickEvents.END_SERVER_TICK.register(HoardholdService::tick);
    }

    public static HoardholdPlayerData getData(ServerPlayer player) {
        return player.getAttachedOrElse(PLAYER_DATA, HoardholdPlayerData.empty());
    }

    public static int getLevel(ServerPlayer player) {
        return getData(player).level();
    }

    /** Compatibility display capacity for a vanilla 64-count item. */
    public static int capacityForLevel(int level) {
        return level <= 0 ? 0 : 64 * (Math.min(7, level) + 1);
    }

    /** Each item identity receives its own 2x..8x base-stack reserve ceiling. */
    public static int capacityForLevel(int level, ItemStack stack) {
        if (stack == null || stack.isEmpty() || stack.getMaxStackSize() <= 1 || level <= 0) return 0;
        return stack.getMaxStackSize() * (Math.min(7, level) + 1);
    }

    public static int storedCount(ServerPlayer player) {
        return getData(player).drawers().stream().mapToInt(HoardholdPlayerData.Drawer::count).sum();
    }

    public static int storedCount(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return 0;
        int total = 0;
        for (HoardholdPlayerData.Drawer drawer : getData(player).drawers()) {
            if (ItemStack.isSameItemSameComponents(drawer.item(), stack)) total += drawer.count();
        }
        return total;
    }

    public static int inventoryCount(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return 0;
        int total = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack current = player.getInventory().getItem(slot);
            if (!current.isEmpty() && ItemStack.isSameItemSameComponents(current, stack)) {
                total += current.getCount();
            }
        }
        return total;
    }

    public static int totalCount(ServerPlayer player, ItemStack stack) {
        return inventoryCount(player, stack) + storedCount(player, stack);
    }

    public static void recordProcessedBlocks(ServerPlayer player, int amount) {
        if (player == null || amount <= 0 || player.isRemoved()) return;
        HoardholdPlayerData current = getData(player);
        int updated = Math.min(6144, current.processedBlocks() + amount);
        if (updated == current.processedBlocks()) return;
        player.setAttached(PLAYER_DATA,
                new HoardholdPlayerData(current.level(), updated, current.drawers()));
        if (updated % 32 == 0) sync(player);
    }

    public static int countUnlockedToolTalents(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return 0;
        int count = 0;
        for (Identifier id : TOOL_TALENTS) {
            AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
            if (holder != null && player.getAdvancements().getOrStartProgress(holder).isDone()) count++;
        }
        return count;
    }

    private static boolean hasItem(ServerPlayer player, Item item) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            if (player.getInventory().getItem(slot).is(item)) return true;
        }
        return false;
    }

    private static boolean requirementsMet(ServerPlayer player, int nextLevel) {
        HoardholdPlayerData data = getData(player);
        int talents = countUnlockedToolTalents(player);
        int blocks = data.processedBlocks();
        return switch (nextLevel) {
            case 1 -> talents >= 2 && blocks >= 128;
            case 2 -> blocks >= 384 && hasItem(player, Items.BUNDLE);
            case 3 -> talents >= 3 && blocks >= 768;
            case 4 -> blocks >= 1536 && hasItem(player, Items.CHEST) && hasItem(player, Items.HOPPER);
            case 5 -> talents >= 4 && blocks >= 2560;
            case 6 -> blocks >= 4096 && hasItem(player, Items.SHULKER_BOX);
            case 7 -> talents >= 5 && blocks >= 6144;
            default -> false;
        };
    }

    private static Identifier nodeId(int level) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, NODE_PREFIX + level);
    }

    public static boolean unlock(ServerPlayer player, int requestedLevel) {
        if (player == null || player.isRemoved()) return false;
        HoardholdPlayerData data = getData(player);
        int nextLevel = data.level() + 1;
        if (nextLevel > 7 || requestedLevel != nextLevel) {
            player.sendSystemMessage(Component.literal(
                    nextLevel > 7 ? "Hoardhold is already at maximum level." : "Hoardhold: invalid next level."), true);
            sync(player);
            return false;
        }
        if (!requirementsMet(player, nextLevel)) {
            player.sendSystemMessage(Component.literal("Hoardhold Level " + nextLevel
                    + " requirements are not complete. Hold Left Ctrl in the Talent Tree to inspect progress."), true);
            sync(player);
            return false;
        }
        player.setAttached(PLAYER_DATA,
                new HoardholdPlayerData(nextLevel, data.processedBlocks(), data.drawers()));
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(nodeId(nextLevel));
        if (holder != null) player.getAdvancements().award(holder, "unlock");
        player.sendSystemMessage(Component.literal("Hoardhold upgraded to Level " + nextLevel
                + " (up to " + (nextLevel + 1) + "x base stack per item)."), true);
        sync(player);
        return true;
    }

    public static HoardholdProgressPayload snapshot(ServerPlayer player) {
        HoardholdPlayerData data = getData(player);
        return new HoardholdProgressPayload(data.level(), data.processedBlocks(),
                countUnlockedToolTalents(player), hasItem(player, Items.BUNDLE),
                hasItem(player, Items.CHEST), hasItem(player, Items.HOPPER),
                hasItem(player, Items.SHULKER_BOX), storedCount(player), capacityForLevel(data.level()));
    }

    public static void sync(ServerPlayer player) {
        if (player == null) return;
        restoreAdvancementNodes(player);
        if (ServerPlayNetworking.canSend(player, HoardholdProgressPayload.TYPE)) {
            ServerPlayNetworking.send(player, snapshot(player));
        }
        syncInventoryIfChanged(player);
    }

    private static void restoreAdvancementNodes(ServerPlayer player) {
        if (player.level().getServer() == null) return;
        for (int level = 1; level <= getLevel(player); level++) {
            AdvancementHolder holder = player.level().getServer().getAdvancements().get(nodeId(level));
            if (holder != null && !player.getAdvancements().getOrStartProgress(holder).isDone()) {
                player.getAdvancements().award(holder, "unlock");
            }
        }
    }

    public static void onRespawn(ServerPlayer player) {
        if (player == null) return;
        LAST_INVENTORY_SYNC.remove(player.getUUID());
        sync(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player != null) LAST_INVENTORY_SYNC.remove(player.getUUID());
    }

    private static void tick(MinecraftServer server) {
        tickCounter++;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (getLevel(player) > 0) refillInventory(player);
            syncInventoryIfChanged(player);
            if (tickCounter % 20 == 0 && ServerPlayNetworking.canSend(player, HoardholdProgressPayload.TYPE)) {
                ServerPlayNetworking.send(player, snapshot(player));
            }
        }
    }

    private static HoardholdInventoryPayload inventorySnapshot(ServerPlayer player) {
        ArrayList<MutableEntry> entries = new ArrayList<>();
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (!stack.isEmpty() && stack.getMaxStackSize() > 1) {
                mutableEntry(entries, stack).inventoryCount += stack.getCount();
            }
        }
        for (HoardholdPlayerData.Drawer drawer : getData(player).drawers()) {
            if (!drawer.item().isEmpty() && drawer.item().getMaxStackSize() > 1 && drawer.count() > 0) {
                mutableEntry(entries, drawer.item()).storedCount += drawer.count();
            }
        }
        ArrayList<HoardholdInventoryPayload.Entry> result = new ArrayList<>();
        for (MutableEntry entry : entries) {
            if (entry.storedCount > 0) {
                result.add(new HoardholdInventoryPayload.Entry(entry.item,
                        entry.inventoryCount, entry.storedCount,
                        capacityForLevel(getLevel(player), entry.item)));
            }
        }
        return new HoardholdInventoryPayload(result);
    }

    private static MutableEntry mutableEntry(List<MutableEntry> entries, ItemStack stack) {
        for (MutableEntry entry : entries) {
            if (ItemStack.isSameItemSameComponents(entry.item, stack)) return entry;
        }
        MutableEntry created = new MutableEntry(stack.copyWithCount(1));
        entries.add(created);
        return created;
    }

    private static void syncInventoryIfChanged(ServerPlayer player) {
        if (player == null || !ServerPlayNetworking.canSend(player, HoardholdInventoryPayload.TYPE)) return;
        HoardholdInventoryPayload current = inventorySnapshot(player);
        HoardholdInventoryPayload previous = LAST_INVENTORY_SYNC.get(player.getUUID());
        if (previous != null && previous.sameValues(current)) return;
        ServerPlayNetworking.send(player, current);
        LAST_INVENTORY_SYNC.put(player.getUUID(), current);
    }

    private static final class MutableEntry {
        final ItemStack item;
        int inventoryCount;
        int storedCount;
        MutableEntry(ItemStack item) { this.item = item; }
    }

    public static boolean shouldHandleInventoryAdd(ServerPlayer player, ItemStack stack) {
        return player != null && !player.isRemoved() && getLevel(player) > 0 && isEligibleMaterial(stack);
    }

    /** Captures stackable items entering a player inventory through generic inventory-add paths. */
    public static void handleInventoryAdd(ServerPlayer player, ItemStack offered) {
        if (!shouldHandleInventoryAdd(player, offered)) return;
        int before = offered.getCount();
        insertIntoHoardholdInventory(player, offered);
        storeOverflow(player, offered);
        if (offered.getCount() != before) {
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            syncInventoryIfChanged(player);
        }
    }

    /** Old tool-drop provenance remains readable, but every stackable item can now use Hoardhold. */
    public static void markEligibleDrop(ItemEntity entity) {
        GroundItemClumpService.markHoardholdEligible(entity);
    }

    public static boolean isEligibleDrop(ItemEntity entity) {
        return GroundItemClumpService.isHoardholdEligible(entity);
    }

    public static boolean canCapture(ServerPlayer player, ItemEntity entity) {
        return player != null && entity != null && !entity.isRemoved() && getLevel(player) > 0
                && isEligibleMaterial(entity.getItem());
    }

    private static boolean isEligibleMaterial(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getMaxStackSize() > 1;
    }

    /** Stores overflow for one exact item/component identity up to that identity's own level capacity. */
    private static int storeOverflow(ServerPlayer player, ItemStack offered) {
        if (player == null || offered == null || !isEligibleMaterial(offered) || getLevel(player) <= 0) return 0;
        int room = capacityForLevel(getLevel(player), offered)
                - inventoryCount(player, offered) - storedCount(player, offered);
        int accepted = Math.min(offered.getCount(), Math.max(0, room));
        if (accepted <= 0) return 0;
        HoardholdPlayerData data = getData(player);
        ArrayList<HoardholdPlayerData.Drawer> drawers = new ArrayList<>(data.drawers());
        for (int i = 0; i < drawers.size(); i++) {
            HoardholdPlayerData.Drawer drawer = drawers.get(i);
            if (ItemStack.isSameItemSameComponents(drawer.item(), offered)) {
                drawers.set(i, new HoardholdPlayerData.Drawer(drawer.item(), drawer.count() + accepted));
                player.setAttached(PLAYER_DATA,
                        new HoardholdPlayerData(data.level(), data.processedBlocks(), drawers));
                offered.shrink(accepted);
                return accepted;
            }
        }
        drawers.add(new HoardholdPlayerData.Drawer(offered.copyWithCount(1), accepted));
        player.setAttached(PLAYER_DATA,
                new HoardholdPlayerData(data.level(), data.processedBlocks(), drawers));
        offered.shrink(accepted);
        return accepted;
    }

    /**
     * Replenishes only an existing matching inventory stack. A reserve must never create a
     * replacement stack in an empty slot: moving a stack in the inventory is not consumption.
     */
    public static void refillInventory(ServerPlayer player) {
        if (player == null || getLevel(player) <= 0) return;
        HoardholdPlayerData data = getData(player);
        if (data.drawers().isEmpty()) return;
        ArrayList<HoardholdPlayerData.Drawer> remaining = new ArrayList<>(data.drawers());
        boolean changed = false;
        for (int i = 0; i < remaining.size(); i++) {
            HoardholdPlayerData.Drawer drawer = remaining.get(i);
            int count = drawer.count();
            if (count > 0) {
                int amount = Math.min(count, drawer.item().getMaxStackSize());
                ItemStack offered = drawer.item().copyWithCount(amount);
                int moved = refillExistingMatchingStack(player, offered);
                if (moved > 0) {
                    count -= moved;
                    changed = true;
                }
            }
            if (count <= 0) remaining.set(i, null);
            else if (count != drawer.count()) remaining.set(i, new HoardholdPlayerData.Drawer(drawer.item(), count));
        }
        if (changed) {
            remaining.removeIf(drawer -> drawer == null || drawer.count() <= 0 || drawer.item().isEmpty());
            player.setAttached(PLAYER_DATA,
                    new HoardholdPlayerData(data.level(), data.processedBlocks(), remaining));
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
            syncInventoryIfChanged(player);
        }
    }

    /** Top up an already-present stack after real consumption; never materialize reserve into an empty slot. */
    private static int refillExistingMatchingStack(ServerPlayer player, ItemStack offered) {
        if (player == null || offered == null || offered.isEmpty()) return 0;
        int initial = offered.getCount();
        var inventory = player.getInventory();
        for (int slot = 0; slot < 36 && !offered.isEmpty(); slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, offered)) continue;
            int space = Math.max(0, existing.getMaxStackSize() - existing.getCount());
            int moved = Math.min(space, offered.getCount());
            if (moved <= 0) continue;
            existing.grow(moved);
            offered.shrink(moved);
        }
        return initial - offered.getCount();
    }

    /** Insert reserve items into the 36 main inventory slots only, never armor or offhand. */
    public static int insertIntoMainInventory(ServerPlayer player, ItemStack offered) {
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

    /** Fills one active vanilla slot for this identity; remaining items stay in the reserve. */
    public static int insertIntoHoardholdInventory(ServerPlayer player, ItemStack offered) {
        if (player == null || offered == null || offered.isEmpty() || offered.getMaxStackSize() <= 1) return 0;
        var inventory = player.getInventory();
        boolean hasMatchingStack = false;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack existing = inventory.getItem(slot);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, offered)) continue;
            hasMatchingStack = true;
            int moved = Math.min(Math.max(0, existing.getMaxStackSize() - existing.getCount()), offered.getCount());
            if (moved > 0) {
                existing.grow(moved);
                offered.shrink(moved);
                return moved;
            }
        }
        if (hasMatchingStack) return 0;
        for (int slot = 0; slot < 36; slot++) {
            if (!inventory.getItem(slot).isEmpty()) continue;
            int moved = Math.min(offered.getCount(), offered.getMaxStackSize());
            inventory.setItem(slot, offered.copyWithCount(moved));
            offered.shrink(moved);
            return moved;
        }
        return 0;
    }

    /** Captures any stackable pickup: one active vanilla stack first, then the per-item reserve. */
    public static boolean handlePickup(ServerPlayer player, ItemEntity entity) {
        if (!canCapture(player, entity)) return false;
        if (entity.hasPickUpDelay() || !GroundItemClumpService.canPlayerPickup(entity, player)) return true;
        ItemStack template = entity.getItem();
        int remaining = GroundItemClumpService.totalCount(entity);
        int accepted = 0;
        while (remaining > 0) {
            int amount = Math.min(remaining, template.getMaxStackSize());
            ItemStack offered = template.copyWithCount(amount);
            int movedToInventory = insertIntoHoardholdInventory(player, offered);
            remaining -= movedToInventory;
            accepted += movedToInventory;
            int movedToStorage = storeOverflow(player, offered);
            remaining -= movedToStorage;
            accepted += movedToStorage;
            if (movedToInventory + movedToStorage <= 0) break;
        }
        if (accepted > 0) {
            player.take(entity, accepted);
            player.awardStat(Stats.ITEM_PICKED_UP.get(template.getItem()), accepted);
            player.onItemPickup(entity);
            player.getInventory().setChanged();
            player.containerMenu.broadcastChanges();
        }
        GroundItemClumpService.setTotalCount(entity, remaining);
        if (accepted > 0) syncInventoryIfChanged(player);
        return true;
    }

    /** keep_inventory=false drops all reserve stacks but retains permanent Hoardhold progression. */
    public static void onDeath(ServerPlayer player) {
        if (player == null || player.level().getGameRules().get(GameRules.KEEP_INVENTORY)) return;
        dropOverflow(player);
    }

    private static void dropOverflow(ServerPlayer player) {
        HoardholdPlayerData data = getData(player);
        Vec3 pos = player.position();
        for (HoardholdPlayerData.Drawer drawer : data.drawers()) {
            GroundItemClumpService.spawnClump((net.minecraft.server.level.ServerLevel) player.level(),
                    pos.x, pos.y, pos.z, drawer.item(), drawer.count(), true);
        }
        player.setAttached(PLAYER_DATA,
                new HoardholdPlayerData(data.level(), data.processedBlocks(), List.of()));
        syncInventoryIfChanged(player);
    }

    static void setProgressForGameTest(ServerPlayer player, int level, int processedBlocks) {
        HoardholdPlayerData old = getData(player);
        player.setAttached(PLAYER_DATA,
                new HoardholdPlayerData(level, processedBlocks, old.drawers()));
    }

    static int storeOverflowForGameTest(ServerPlayer player, ItemStack stack) {
        return storeOverflow(player, stack);
    }

    static void refillForGameTest(ServerPlayer player) {
        refillInventory(player);
    }

    static void dropOverflowForGameTest(ServerPlayer player, boolean keepInventory) {
        if (!keepInventory) dropOverflow(player);
    }

    static int maxTotalForLevelForGameTest(int level, ItemStack stack) {
        return capacityForLevel(level, stack);
    }
}
