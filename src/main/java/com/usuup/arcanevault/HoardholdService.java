package com.usuup.arcanevault;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.component.DataComponents;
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
import java.util.List;

/** Server-authoritative Hoardhold progression and its two bounded raw-material drawers. */
public final class HoardholdService {
    private static final Identifier NODE = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "talent_tree/skill/utility/hoardhold");
    private static final List<Identifier> TOOL_TALENTS = List.of(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/harvester"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/smart_mine_selector"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/timber"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/veinminer"),
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/broadwork"));
    private static final int[] CAPACITY = {0, 128, 192, 256, 320, 384, 448, 512};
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

    public static int capacityForLevel(int level) {
        return CAPACITY[Math.max(0, Math.min(7, level))];
    }

    public static int storedCount(ServerPlayer player) {
        return getData(player).drawers().stream().mapToInt(HoardholdPlayerData.Drawer::count).sum();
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
        if (nextLevel == 1) {
            AdvancementHolder holder = player.level().getServer().getAdvancements().get(NODE);
            if (holder != null) player.getAdvancements().award(holder, "unlock");
        }
        player.sendSystemMessage(Component.literal("Hoardhold upgraded to Level " + nextLevel
                + " (" + capacityForLevel(nextLevel) + " reserve items)."), true);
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
        if (player != null && ServerPlayNetworking.canSend(player, HoardholdProgressPayload.TYPE)) {
            ServerPlayNetworking.send(player, snapshot(player));
        }
    }

    private static void tick(MinecraftServer server) {
        tickCounter++;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (getLevel(player) > 0) refillInventory(player);
            if (tickCounter % 20 == 0) sync(player);
        }
    }

    /** Only ItemEntities spawned by the five tool Utility Talents receive this provenance tag. */
    public static void markEligibleDrop(ItemEntity entity) {
        GroundItemClumpService.markHoardholdEligible(entity);
    }

    public static boolean isEligibleDrop(ItemEntity entity) {
        return GroundItemClumpService.isHoardholdEligible(entity);
    }

    public static boolean canCapture(ServerPlayer player, ItemEntity entity) {
        return player != null && entity != null && getLevel(player) > 0 && isEligibleDrop(entity)
                && isEligibleMaterial(entity.getItem());
    }

    /** Only raw, stackable tool materials can enter the two reserve drawers. */
    private static boolean isEligibleMaterial(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getMaxStackSize() > 1
                && !stack.has(DataComponents.FOOD) && !stack.has(DataComponents.CONSUMABLE);
    }

    /** Stores overflow up to the active level capacity, with at most two distinct item/component identities. */
    private static int storeOverflow(ServerPlayer player, ItemStack offered) {
        if (player == null || offered == null || !isEligibleMaterial(offered) || getLevel(player) <= 0) return 0;
        HoardholdPlayerData data = getData(player);
        int room = capacityForLevel(data.level()) - storedCount(player);
        int accepted = Math.min(offered.getCount(), Math.max(0, room));
        if (accepted <= 0) return 0;

        ArrayList<HoardholdPlayerData.Drawer> drawers = new ArrayList<>(data.drawers());
        for (int i = 0; i < drawers.size(); i++) {
            HoardholdPlayerData.Drawer drawer = drawers.get(i);
            if (ItemStack.isSameItemSameComponents(drawer.item(), offered)) {
                int add = Math.min(accepted, 512 - drawer.count());
                if (add <= 0) return 0;
                drawers.set(i, new HoardholdPlayerData.Drawer(drawer.item(), drawer.count() + add));
                player.setAttached(PLAYER_DATA,
                        new HoardholdPlayerData(data.level(), data.processedBlocks(), drawers));
                return add;
            }
        }
        if (drawers.size() >= 2) return 0;
        drawers.add(new HoardholdPlayerData.Drawer(offered.copyWithCount(1), accepted));
        player.setAttached(PLAYER_DATA,
                new HoardholdPlayerData(data.level(), data.processedBlocks(), drawers));
        return accepted;
    }

    /** Replenishes newly available inventory space after use, discard, or transfer. */
    public static void refillInventory(ServerPlayer player) {
        if (player == null || getLevel(player) <= 0) return;
        HoardholdPlayerData data = getData(player);
        if (data.drawers().isEmpty()) return;
        ArrayList<HoardholdPlayerData.Drawer> remaining = new ArrayList<>(data.drawers());
        boolean changed = false;
        for (int i = 0; i < remaining.size(); i++) {
            HoardholdPlayerData.Drawer drawer = remaining.get(i);
            int count = drawer.count();
            while (count > 0) {
                int amount = Math.min(count, drawer.item().getMaxStackSize());
                ItemStack offered = drawer.item().copyWithCount(amount);
                int moved = insertIntoMainInventory(player, offered);
                if (moved <= 0) break;
                count -= moved;
                changed = true;
                if (moved < amount) break;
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
        }
    }

    /** Insert reserve items into the 36 main inventory slots only, never armor or offhand. */
    public static int insertIntoMainInventory(ServerPlayer player, ItemStack offered) {
        if (offered == null || offered.isEmpty()) return 0;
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

    /** Captures marked talent drops: inventory first, then Hoardhold drawers; the rest stays on the ground. */
    public static boolean handlePickup(ServerPlayer player, ItemEntity entity) {
        if (!canCapture(player, entity)) return false;
        if (entity.hasPickUpDelay() || !GroundItemClumpService.canPlayerPickup(entity, player)) return true;

        ItemStack template = entity.getItem();
        int remaining = GroundItemClumpService.totalCount(entity);
        int accepted = 0;
        while (remaining > 0) {
            int amount = Math.min(remaining, template.getMaxStackSize());
            ItemStack offered = template.copyWithCount(amount);
            int movedToInventory = insertIntoMainInventory(player, offered);
            remaining -= movedToInventory;
            accepted += movedToInventory;

            int movedToDrawers = storeOverflow(player, offered);
            remaining -= movedToDrawers;
            accepted += movedToDrawers;
            if (movedToInventory + movedToDrawers <= 0) break;
        }

        if (accepted > 0) {
            player.take(entity, accepted);
            player.awardStat(Stats.ITEM_PICKED_UP.get(template.getItem()), accepted);
            player.onItemPickup(entity);
        }
        GroundItemClumpService.setTotalCount(entity, remaining);
        if (accepted > 0) sync(player);
        return true;
    }

    /** keep_inventory=false drops reserve contents but retains permanent level and processed-block progression. */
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
}
