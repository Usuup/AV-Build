package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementProgress;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.List;
import java.util.Locale;

public final class UtilityTalentProgressionService {
    private static final Identifier HARVESTER = id("harvester");
    private static final Identifier SMS = id("smart_mine_selector");
    private static final Identifier TIMBER = id("timber");
    private static final Identifier VEINMINER = id("veinminer");
    private static final Identifier BROADWORK = id("broadwork");
    private static final List<Identifier> BROADWORK_PREREQUISITES = List.of(HARVESTER, SMS, TIMBER, VEINMINER);
    private static int tickCounter;
    private static boolean registered;

    private UtilityTalentProgressionService() {}

    private static Identifier id(String node) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/" + node);
    }

    public static void register() {
        if (registered) return;
        registered = true;
        PayloadTypeRegistry.clientboundPlay().register(UtilityTalentProgressPayload.TYPE, UtilityTalentProgressPayload.CODEC);
        PlayerBlockBreakEvents.AFTER.register(UtilityTalentProgressionService::afterPlayerBreak);
        ServerTickEvents.END_SERVER_TICK.register(UtilityTalentProgressionService::tick);
    }

    public static void onJoin(ServerPlayer player) {
        if (player == null) return;
        refreshInventoryCriteria(player);
        refreshBroadworkCriteria(player);
        sync(player);
    }

    public static void onDisconnect(ServerPlayer player) {}

    private static void tick(MinecraftServer server) {
        if (++tickCounter % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            boolean changed = refreshInventoryCriteria(player);
            changed |= refreshBroadworkCriteria(player);
            if (changed) sync(player);
        }
    }

    private static void afterPlayerBreak(Level level, Player player, BlockPos pos,
                                         BlockState state, BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel) || !(player instanceof ServerPlayer serverPlayer)
                || player.isCreative() || player.isSpectator()) return;
        ItemStack tool = player.getMainHandItem();
        boolean changed = false;

        if (ToolTalentsService.isMaturePlant(level, pos, state) && tool.is(ItemTags.HOES)) {
            changed |= awardNext(serverPlayer, HARVESTER, "harvest_", 8);
        }
        if (SmartMineSelectorService.isEligible(state)
                && SmartMineSelectorService.matchesTool(serverPlayer, state, tool)) {
            changed |= awardNext(serverPlayer, SMS, "smart_block_", 16);
        }
        if (ToolTalentsService.isTreeLog(state) && tool.is(ItemTags.AXES)) {
            changed |= awardNext(serverPlayer, TIMBER, "log_", 24);
        }
        if (ToolTalentsService.isOre(state) && tool.is(ItemTags.PICKAXES)) {
            changed |= awardNext(serverPlayer, VEINMINER, "ore_", 24);
        }
        changed |= refreshInventoryCriteria(serverPlayer);
        changed |= refreshBroadworkCriteria(serverPlayer);
        if (changed) sync(serverPlayer);
    }

    public static void recordTimberChainBlock(ServerPlayer player, BlockState state, ItemStack tool) {
        if (player != null && ToolTalentsService.isTreeLog(state) && tool != null && tool.is(ItemTags.AXES)) {
            if (awardNext(player, TIMBER, "log_", 24)) {
                refreshBroadworkCriteria(player);
                sync(player);
            }
        }
    }

    public static void recordVeinminerChainBlock(ServerPlayer player, BlockState state, ItemStack tool) {
        if (player != null && ToolTalentsService.isOre(state) && tool != null && tool.is(ItemTags.PICKAXES)) {
            if (awardNext(player, VEINMINER, "ore_", 24)) {
                refreshBroadworkCriteria(player);
                sync(player);
            }
        }
    }

    public static void recordSmsChainBlock(ServerPlayer player, BlockState state, ItemStack tool) {
        if (player != null && SmartMineSelectorService.matchesTool(player, state, tool)) {
            if (awardNext(player, SMS, "smart_block_", 16)) {
                refreshBroadworkCriteria(player);
                sync(player);
            }
        }
    }

    private static boolean refreshInventoryCriteria(ServerPlayer player) {
        boolean changed = false;
        if (hasIronAxe(player)) changed |= awardCriterion(player, TIMBER, "has_iron_axe");
        if (hasIronPickaxe(player)) changed |= awardCriterion(player, VEINMINER, "has_iron_pickaxe");
        if (hasAnyUtilityTool(player)) changed |= awardCriterion(player, BROADWORK, "has_tool");
        return changed;
    }

    private static boolean refreshBroadworkCriteria(ServerPlayer player) {
        int unlocked = 0;
        for (Identifier id : BROADWORK_PREREQUISITES) if (isDone(player, id)) unlocked++;
        boolean changed = false;
        if (unlocked >= 1) changed |= awardCriterion(player, BROADWORK, "utility_talent_1");
        if (unlocked >= 2) changed |= awardCriterion(player, BROADWORK, "utility_talent_2");
        return changed;
    }

    private static boolean hasIronAxe(ServerPlayer player) {
        return hasItem(player, Items.IRON_AXE, Items.DIAMOND_AXE, Items.NETHERITE_AXE);
    }

    private static boolean hasIronPickaxe(ServerPlayer player) {
        return hasItem(player, Items.IRON_PICKAXE, Items.DIAMOND_PICKAXE, Items.NETHERITE_PICKAXE);
    }

    private static boolean hasAnyUtilityTool(ServerPlayer player) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (!stack.isEmpty() && (stack.is(ItemTags.PICKAXES) || stack.is(ItemTags.AXES)
                    || stack.is(ItemTags.SHOVELS) || stack.is(ItemTags.HOES))) return true;
        }
        return false;
    }

    private static boolean hasItem(ServerPlayer player, net.minecraft.world.item.Item... items) {
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            for (net.minecraft.world.item.Item item : items) if (!stack.isEmpty() && stack.is(item)) return true;
        }
        return false;
    }

    private static boolean awardNext(ServerPlayer player, Identifier id, String prefix, int total) {
        AdvancementHolder holder = holder(player, id);
        if (holder == null) return false;
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        for (int i = 1; i <= total; i++) {
            String criterion = prefix + String.format(Locale.ROOT, "%02d", i);
            var criterionProgress = progress.getCriterionProgress(criterion);
            if (criterionProgress != null && !criterionProgress.isDone()) {
                player.getAdvancements().award(holder, criterion);
                return true;
            }
        }
        return false;
    }

    private static boolean awardCriterion(ServerPlayer player, Identifier id, String criterion) {
        AdvancementHolder holder = holder(player, id);
        if (holder == null) return false;
        var criterionProgress = player.getAdvancements().getOrStartProgress(holder).getCriterionProgress(criterion);
        if (criterionProgress == null || criterionProgress.isDone()) return false;
        return player.getAdvancements().award(holder, criterion);
    }

    private static AdvancementHolder holder(ServerPlayer player, Identifier id) {
        return player.level().getServer().getAdvancements().get(id);
    }

    private static boolean isDone(ServerPlayer player, Identifier id) {
        AdvancementHolder holder = holder(player, id);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }


    private static boolean criterionDone(ServerPlayer player, Identifier id, String criterion) {
        AdvancementHolder holder = holder(player, id);
        if (holder == null) return false;
        var progress = player.getAdvancements().getOrStartProgress(holder).getCriterionProgress(criterion);
        return progress != null && progress.isDone();
    }
    private static int count(ServerPlayer player, Identifier id, String prefix, int total) {
        AdvancementHolder holder = holder(player, id);
        if (holder == null) return 0;
        AdvancementProgress progress = player.getAdvancements().getOrStartProgress(holder);
        int result = 0;
        for (int i = 1; i <= total; i++) {
            var criterionProgress = progress.getCriterionProgress(prefix + String.format(Locale.ROOT, "%02d", i));
            if (criterionProgress != null && criterionProgress.isDone()) result++;
        }
        return result;
    }

    private static UtilityTalentProgressPayload payload(ServerPlayer player) {
        int broadworkTalents = 0;
        for (Identifier id : BROADWORK_PREREQUISITES) if (isDone(player, id)) broadworkTalents++;
        return new UtilityTalentProgressPayload(
                count(player, HARVESTER, "harvest_", 8),
                count(player, SMS, "smart_block_", 16),
                count(player, TIMBER, "log_", 24), criterionDone(player, TIMBER, "has_iron_axe"),
                count(player, VEINMINER, "ore_", 24), criterionDone(player, VEINMINER, "has_iron_pickaxe"),
                Math.min(2, broadworkTalents), criterionDone(player, BROADWORK, "has_tool"));
    }

    private static void sync(ServerPlayer player) {
        ServerPlayNetworking.send(player, payload(player));
    }

    public static void completeForGameTest(ServerLevel level, ServerPlayer player, String node) {
        Identifier id = id(node);
        int count = switch (node) {
            case "harvester" -> 8;
            case "smart_mine_selector" -> 16;
            case "timber", "veinminer" -> 24;
            default -> 0;
        };
        String prefix = switch (node) {
            case "harvester" -> "harvest_";
            case "smart_mine_selector" -> "smart_block_";
            case "timber" -> "log_";
            case "veinminer" -> "ore_";
            default -> "";
        };
        for (int i = 1; i <= count; i++) awardCriterion(player, id, prefix + String.format(Locale.ROOT, "%02d", i));
        if (node.equals("timber")) awardCriterion(player, id, "has_iron_axe");
        if (node.equals("veinminer")) awardCriterion(player, id, "has_iron_pickaxe");
        if (node.equals("broadwork")) {
            awardCriterion(player, BROADWORK, "utility_talent_1");
            awardCriterion(player, BROADWORK, "utility_talent_2");
            awardCriterion(player, BROADWORK, "has_tool");
        }
        refreshBroadworkCriteria(player);
        sync(player);
    }

    public static void recordManualBreakForGameTest(ServerPlayer player, BlockPos pos, BlockState state, ItemStack tool) {
        if (ToolTalentsService.isMaturePlant(player.level(), pos, state) && tool.is(ItemTags.HOES)) {
            awardNext(player, HARVESTER, "harvest_", 8);
        }
        if (SmartMineSelectorService.isEligible(state) && SmartMineSelectorService.matchesTool(player, state, tool)) {
            awardNext(player, SMS, "smart_block_", 16);
        }
        if (ToolTalentsService.isTreeLog(state) && tool.is(ItemTags.AXES)) awardNext(player, TIMBER, "log_", 24);
        if (ToolTalentsService.isOre(state) && tool.is(ItemTags.PICKAXES)) awardNext(player, VEINMINER, "ore_", 24);
        refreshInventoryCriteria(player);
        refreshBroadworkCriteria(player);
    }

    public static int progressForGameTest(ServerPlayer player, String node) {
        return switch (node) {
            case "harvester" -> count(player, HARVESTER, "harvest_", 8);
            case "smart_mine_selector" -> count(player, SMS, "smart_block_", 16);
            case "timber" -> count(player, TIMBER, "log_", 24);
            case "veinminer" -> count(player, VEINMINER, "ore_", 24);
            case "broadwork" -> payload(player).broadworkTalents();
            default -> 0;
        };
    }

    public static boolean hasIronAxeForGameTest(ServerPlayer player) { return hasIronAxe(player); }
    public static boolean hasIronPickaxeForGameTest(ServerPlayer player) { return hasIronPickaxe(player); }
    public static boolean hasBroadworkToolForGameTest(ServerPlayer player) { return hasAnyUtilityTool(player); }
}
