package com.usuup.arcanevault;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.tags.BlockTags;
import net.fabricmc.fabric.api.tag.convention.v2.ConventionalBlockTags;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative early-game tool talents.
 *
 * Timber, Veinminer, and Harvester discover and process their connected targets
 * immediately in one iterative pass. There are no delayed per-tick mining jobs.
 */
public final class ToolTalentsService {
    private static final int HARVEST_VERTICAL_TOLERANCE = 8;
    private static final double PREVIEW_REACH = 4.5D;
    private static final int PREVIEW_INTERVAL_TICKS = 2;
    private static final Map<UUID, ToolTalentPreviewPayload> LAST_PREVIEWS = new HashMap<>();
    private static final Map<UUID, PendingBlockBreak> PENDING_TRIGGER_BREAKS = new HashMap<>();
    private static final ThreadLocal<Integer> GAME_TEST_CHAIN_DAMAGE = new ThreadLocal<>();
    private static int previewTickCounter;
    private static boolean registered;

    private static final Identifier TIMBER = id("talent_tree/skill/utility/timber");
    private static final Identifier HARVESTER = id("talent_tree/skill/utility/harvester");
    private static final Identifier VEINMINER = id("talent_tree/skill/utility/veinminer");
    private static final Identifier SMART_MINE_SELECTOR = id("talent_tree/skill/utility/smart_mine_selector");
    private static final Identifier BROADWORK = id("talent_tree/skill/utility/broadwork");

    private enum Mode { TIMBER, VEINMINER, HARVESTER }

    private record TreeReplantSpec(Item item, Block block, int count) {}
    private record PendingBlockBreak(BlockPos pos, Mode mode, BlockState state, ItemStack tool) {}

    private ToolTalentsService() {}

    public static void register() {
        if (registered) return;
        registered = true;
        PayloadTypeRegistry.clientboundPlay().register(ToolTalentPreviewPayload.TYPE, ToolTalentPreviewPayload.CODEC);
        PlayerBlockBreakEvents.BEFORE.register(ToolTalentsService::beforePlayerBreak);
        UseBlockCallback.EVENT.register(ToolTalentsService::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(ToolTalentsService::tick);
    }

    public static void onJoin(ServerPlayer player) {
        unlockTalentsFromInventory(player);
        LAST_PREVIEWS.remove(player.getUUID());
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player != null) {
            LAST_PREVIEWS.remove(player.getUUID());
            PENDING_TRIGGER_BREAKS.remove(player.getUUID());
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path);
    }

    static void unlockTalentsFromInventory(ServerPlayer player) {
        UtilityTalentProgressionService.onJoin(player);
    }

    private static void award(ServerPlayer player, Identifier id, String criterion) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
        if (holder != null && !player.getAdvancements().getOrStartProgress(holder).isDone()) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    private static boolean beforePlayerBreak(Level level, Player player, BlockPos pos,
                                             BlockState state, BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel)
                || !(player instanceof ServerPlayer serverPlayer)) return true;

        UUID playerId = serverPlayer.getUUID();
        PENDING_TRIGGER_BREAKS.remove(playerId);
        if (player.isCreative() || player.isSpectator()) return true;

        ItemStack held = player.getMainHandItem();
        Mode mode = breakMode(serverLevel, serverPlayer, state, held);
        if (mode == null || mode == Mode.HARVESTER) return true;

        if (BlockBreakingToolDurability.cancelTriggerBreakAtLastDurability(
                serverPlayer, held, true)) {
            return false;
        }

        // Fabric's AFTER callback runs before vanilla applies the trigger tool damage.
        // The Mixin tail completes this pending job only after destroyBlock() has
        // returned, so the chain sees the post-trigger durability value.
        PENDING_TRIGGER_BREAKS.put(playerId,
                new PendingBlockBreak(pos.immutable(), mode, state, held));
        return true;
    }

    /**
     * Called by ServerPlayerGameModeDestroyBlockMixin at the real destroyBlock()
     * method tail, after vanilla has applied the trigger block's durability cost.
     */
    public static void onVanillaBlockBreakCompleted(ServerPlayer player, BlockPos pos, boolean broken) {
        if (player == null) return;
        PendingBlockBreak pending = PENDING_TRIGGER_BREAKS.remove(player.getUUID());
        if (pending == null || !pending.pos().equals(pos) || !broken
                || player.isCreative() || player.isSpectator() || !player.isShiftKeyDown()) {
            return;
        }

        ItemStack tool = player.getMainHandItem();
        if (tool != pending.tool()) return;

        ServerLevel level = player.level();
        int durabilityDamagePerBlock = currentChainDamagePerBlock();
        if (pending.mode() == Mode.TIMBER) {
            PlayerPlacedTreeData placed = PlayerPlacedTreeData.get(level);
            if (placed.remove(pos) || isProtectedTreePosition(level, pos)) return;
            processTimber(level, player, pos, pending.state(), tool, durabilityDamagePerBlock);
        } else if (pending.mode() == Mode.VEINMINER) {
            processVeinminer(level, player, pos, pending.state().getBlock(), tool, durabilityDamagePerBlock);
        }
    }

    private static int currentChainDamagePerBlock() {
        Integer override = GAME_TEST_CHAIN_DAMAGE.get();
        return override == null ? 1 : override;
    }

    static void setChainDamagePerBlockForGameTest(int amount) {
        if (amount <= 0) throw new IllegalArgumentException("GameTest chain damage must be positive");
        GAME_TEST_CHAIN_DAMAGE.set(amount);
    }

    static void clearChainDamagePerBlockForGameTest() {
        GAME_TEST_CHAIN_DAMAGE.remove();
    }

    private static Mode breakMode(ServerLevel level, ServerPlayer player, BlockState state, ItemStack tool) {
        if (!player.isShiftKeyDown() || tool.isEmpty()) return null;
        if (isTreeLog(state) && isAxe(tool) && isUnlocked(player, TIMBER)) return Mode.TIMBER;
        if (isOre(state) && isPickaxe(tool) && player.hasCorrectToolForDrops(state)
                && isUnlocked(player, VEINMINER)) return Mode.VEINMINER;
        return null;
    }

    private static InteractionResult onUseBlock(Player player, Level level,
                                                  InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown()
                || !isHoe(player.getMainHandItem())
                || !(level instanceof ServerLevel serverLevel)
                || !(player instanceof ServerPlayer serverPlayer)
                || player.isCreative() || player.isSpectator()
                || !isUnlocked(serverPlayer, HARVESTER)) return InteractionResult.PASS;

        BlockPos clicked = hit.getBlockPos();
        BlockState state = serverLevel.getBlockState(clicked);
        BlockPos origin = plantBase(serverLevel, clicked, state);
        state = serverLevel.getBlockState(origin);
        if (!isMaturePlant(serverLevel, origin, state)) return InteractionResult.PASS;

        processHarvester(serverLevel, serverPlayer, origin, player.getMainHandItem());
        serverLevel.playSound(null, origin, SoundEvents.CROP_BREAK, SoundSource.PLAYERS, 0.65F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    private static boolean isUnlocked(ServerPlayer player, Identifier id) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static boolean isProtectedTreePosition(ServerLevel level, BlockPos pos) {
        return PlayerPlacedTreeData.get(level).contains(pos)
                || LegacyUltraVeinChopData.isProtectedTreeBlock(level, pos)
                || LegacyUltraVeinChopData.isInsideSafeArea(level, pos);
    }

    private static void processTimber(ServerLevel level, ServerPlayer player, BlockPos origin,
                                       BlockState originState, ItemStack tool) {
        processTimber(level, player, origin, originState, tool, 1);
    }

    private static void processTimber(ServerLevel level, ServerPlayer player, BlockPos origin,
                                       BlockState originState, ItemStack tool, int durabilityDamagePerBlock) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        visited.add(origin.asLong());
        ArrayList<ItemStack> drops = new ArrayList<>();
        int processedBlocks = 0;
        List<BlockPos> plantingPositions = findTreePlantingPositions(level, origin, originState);
        enqueueTreeNeighbors(level, origin, true, frontier, visited);

        try {
            while (!frontier.isEmpty()) {
                if (!BlockBreakingToolDurability.canContinueChain(player, tool)) break;

                BlockPos pos = frontier.removeFirst();
                if (!level.hasChunkAt(pos) || isProtectedTreePosition(level, pos)) continue;
                BlockState state = level.getBlockState(pos);
                boolean log = isTreeLog(state);
                if (!log && !isTreeFoliage(state)) continue;

                BlockEntity blockEntity = level.getBlockEntity(pos);
                List<ItemStack> blockDrops = Block.getDrops(state, level, pos, blockEntity, player, tool.copy());
                if (!level.destroyBlock(pos, false)) continue;
                processedBlocks++;
                if (log) UtilityTalentProgressionService.recordTimberChainBlock(player, state, tool);
                drops.addAll(blockDrops);
                PlayerPlacedTreeData.get(level).remove(pos);

                if (log) {
                    if (!BlockBreakingToolDurability.damageAfterBlock(
                            level, player, tool, durabilityDamagePerBlock)) break;
                    enqueueTreeNeighbors(level, pos, true, frontier, visited);
                } else {
                    // Foliage can discover foliage only; it can never bridge into another trunk.
                    enqueueTreeNeighbors(level, pos, false, frontier, visited);
                }
            }

            tryReplantTree(level, plantingPositions, originState, drops);
            spawnAtOrigin(level, origin, drops);
            HoardholdService.recordProcessedBlocks(player, processedBlocks);
        } finally {
            BlockBreakingToolDurability.finishJob(player);
        }
    }

    private static void enqueueTreeNeighbors(ServerLevel level, BlockPos center, boolean allowLogs,
                                             ArrayDeque<BlockPos> frontier, LongOpenHashSet visited) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                BlockPos next = center.offset(dx, dy, dz);
                if (!level.hasChunkAt(next) || visited.contains(next.asLong())
                        || isProtectedTreePosition(level, next)) continue;
                BlockState candidate = level.getBlockState(next);
                if ((allowLogs && isTreeLog(candidate)) || isTreeFoliage(candidate)) {
                    visited.add(next.asLong());
                    frontier.addLast(next.immutable());
                }
            }
    }

    private static void processVeinminer(ServerLevel level, ServerPlayer player, BlockPos origin,
                                         Block ore, ItemStack tool) {
        processVeinminer(level, player, origin, ore, tool, 1);
    }

    private static void processVeinminer(ServerLevel level, ServerPlayer player, BlockPos origin,
                                         Block ore, ItemStack tool, int durabilityDamagePerBlock) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        visited.add(origin.asLong());
        enqueueOreNeighbors(level, origin, ore, frontier, visited);
        int processedBlocks = 0;

        try {
            while (!frontier.isEmpty()) {
                if (!BlockBreakingToolDurability.canContinueChain(player, tool)) break;

                BlockPos pos = frontier.removeFirst();
                if (!level.hasChunkAt(pos)) continue;
                BlockState state = level.getBlockState(pos);
                ItemStack activeTool = player.getMainHandItem();
                if (state.getBlock() != ore || !isOre(state)
                        || !player.hasCorrectToolForDrops(state) || activeTool != tool) continue;

                BlockEntity blockEntity = level.getBlockEntity(pos);
                List<ItemStack> drops = Block.getDrops(state, level, pos, blockEntity, player, activeTool.copy());
                if (!level.destroyBlock(pos, false)) continue;
                processedBlocks++;
                UtilityTalentProgressionService.recordVeinminerChainBlock(player, state, activeTool);
                spawnAtOrigin(level, origin, drops);
                List<ExperienceOrb> existingOrbs = level.getEntitiesOfClass(
                        ExperienceOrb.class, new AABB(pos).inflate(1.0D));
                // Vanilla computes the correct XP and Silk Touch suppression.
                state.spawnAfterBreak(level, pos, activeTool.copy(), true);
                // Relocate only XP orbs created by this block, never nearby pre-existing orbs.
                for (ExperienceOrb orb : level.getEntitiesOfClass(ExperienceOrb.class, new AABB(pos).inflate(1.0D))) {
                    if (!existingOrbs.contains(orb)) orb.setPos(Vec3.atCenterOf(origin));
                }
                if (!BlockBreakingToolDurability.damageAfterBlock(
                        level, player, tool, durabilityDamagePerBlock)) break;
                enqueueOreNeighbors(level, pos, ore, frontier, visited);
            }
        } finally {
            HoardholdService.recordProcessedBlocks(player, processedBlocks);
            BlockBreakingToolDurability.finishJob(player);
        }
    }

    private static void enqueueOreNeighbors(ServerLevel level, BlockPos center, Block ore,
                                            ArrayDeque<BlockPos> frontier, LongOpenHashSet visited) {
        for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++)
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                BlockPos next = center.offset(dx, dy, dz);
                if (!level.hasChunkAt(next) || !visited.add(next.asLong())) continue;
                if (level.getBlockState(next).getBlock() == ore) frontier.addLast(next.immutable());
            }
    }

    private static void processHarvester(ServerLevel level, ServerPlayer player,
                                         BlockPos origin, ItemStack tool) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        ArrayList<ItemStack> drops = new ArrayList<>();
        int processedBlocks = 0;
        BlockPos base = plantBase(level, origin, level.getBlockState(origin));
        frontier.add(base.immutable());
        visited.add(base.asLong());

        while (!frontier.isEmpty()) {
            BlockPos pos = frontier.removeFirst();
            if (!level.hasChunkAt(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (!isMaturePlant(level, pos, state)) continue;

            if (isVerticalPlant(state)) {
                processedBlocks += harvestVerticalPlant(level, player, pos, state, tool, drops);
            } else {
                BlockEntity blockEntity = level.getBlockEntity(pos);
                List<ItemStack> blockDrops = new ArrayList<>(
                        Block.getDrops(state, level, pos, blockEntity, player, tool.copy()));
                if (state.getBlock() instanceof CropBlock || state.getBlock() instanceof NetherWartBlock) {
                    applyCropReplant(level, pos, state, blockDrops);
                } else {
                    BlockState regrowth = resetAge(state);
                    if (regrowth != null && regrowth.canSurvive(level, pos)) level.setBlock(pos, regrowth, 3);
                    else if (regrowth == null) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
                }
                drops.addAll(blockDrops);
                processedBlocks++;
            }

            // Eight horizontal neighbors, with a vertical tolerance, form one connected field.
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos around = pos.offset(dx, 0, dz);
                BlockPos found = findMaturePlant(level, around);
                if (found != null && visited.add(found.asLong())) frontier.addLast(found.immutable());
            }
        }

        spawnAtOrigin(level, origin, drops);
        HoardholdService.recordProcessedBlocks(player, processedBlocks);
    }

    private static int harvestVerticalPlant(ServerLevel level, ServerPlayer player, BlockPos base,
                                             BlockState state, ItemStack tool, List<ItemStack> allDrops) {
        Block block = state.getBlock();
        BlockPos top = base;
        while (level.hasChunkAt(top.above()) && level.getBlockState(top.above()).is(block)) top = top.above();

        // Keep the bottom planting segment. All upper segments are handled in this same pass.
        int harvested = 0;
        while (top.getY() > base.getY()) {
            BlockState segmentState = level.getBlockState(top);
            List<ItemStack> drops = Block.getDrops(segmentState, level, top,
                    level.getBlockEntity(top), player, tool.copy());
            if (!level.destroyBlock(top, false)) break;
            allDrops.addAll(drops);
            harvested++;
            top = top.below();
        }
        return harvested;
    }

    private static List<BlockPos> findTreePlantingPositions(ServerLevel level, BlockPos origin,
                                                              BlockState originalLog) {
        TreeReplantSpec spec = treeReplantSpec(originalLog);
        if (spec == null || !level.hasChunkAt(origin) || !isTreeLog(level.getBlockState(origin))) {
            return List.of();
        }

        // Scan only connected logs in already-loaded chunks. Leaves never bridge trunks.
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        ArrayList<BlockPos> logs = new ArrayList<>();
        frontier.add(origin.immutable());
        visited.add(origin.asLong());
        int lowestY = origin.getY();

        while (!frontier.isEmpty()) {
            BlockPos current = frontier.removeFirst();
            if (!level.hasChunkAt(current) || !isTreeLog(level.getBlockState(current))) continue;
            logs.add(current);
            lowestY = Math.min(lowestY, current.getY());
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos next = current.offset(dx, dy, dz);
                    if (level.hasChunkAt(next) && visited.add(next.asLong())
                            && isTreeLog(level.getBlockState(next))) {
                        frontier.addLast(next.immutable());
                    }
                }
        }

        BlockState saplingState = spec.block().defaultBlockState();
        final int lowestRootY = lowestY;
        if (spec.count() == 1) {
            return logs.stream()
                    .filter(pos -> pos.getY() == lowestRootY)
                    .filter(pos -> level.hasChunkAt(pos) && saplingState.canSurvive(level, pos))
                    .min((a, b) -> {
                        int x = Integer.compare(a.getX(), b.getX());
                        return x != 0 ? x : Integer.compare(a.getZ(), b.getZ());
                    })
                    .map(pos -> List.of(pos.immutable()))
                    .orElseGet(List::of);
        }

        // Large-tree saplings (Dark Oak) need a complete 2x2 root patch. Require
        // all four lowest logs and valid survival positions before selecting the patch.
        LongOpenHashSet lowestLogs = new LongOpenHashSet();
        for (BlockPos log : logs) if (log.getY() == lowestRootY) lowestLogs.add(log.asLong());
        for (BlockPos anchor : logs) {
            if (anchor.getY() != lowestRootY) continue;
            List<BlockPos> square = List.of(anchor.immutable(), anchor.east().immutable(),
                    anchor.south().immutable(), anchor.east().south().immutable());
            boolean valid = true;
            for (BlockPos pos : square) {
                if (!lowestLogs.contains(pos.asLong()) || !level.hasChunkAt(pos)
                        || !saplingState.canSurvive(level, pos)) {
                    valid = false;
                    break;
                }
            }
            if (valid) return square;
        }
        return List.of();
    }

    private static void tryReplantTree(ServerLevel level, List<BlockPos> plantingPositions,
                                       BlockState originalLog, List<ItemStack> drops) {
        TreeReplantSpec spec = treeReplantSpec(originalLog);
        if (spec == null || plantingPositions.size() != spec.count()
                || countAvailable(drops, spec.item()) < spec.count()) return;

        BlockState saplingState = spec.block().defaultBlockState();
        for (BlockPos pos : plantingPositions) {
            if (!level.hasChunkAt(pos) || !level.getBlockState(pos).canBeReplaced()
                    || !saplingState.canSurvive(level, pos)) return;
        }

        ArrayList<BlockPos> placed = new ArrayList<>();
        for (BlockPos pos : plantingPositions) {
            if (!level.setBlock(pos, saplingState, 3)) {
                for (BlockPos rollback : placed) level.setBlock(rollback, Blocks.AIR.defaultBlockState(), 3);
                return;
            }
            placed.add(pos);
        }
        consumeAvailable(drops, spec.item(), spec.count());
    }

    private static TreeReplantSpec treeReplantSpec(BlockState originalLog) {
        String path = BuiltInRegistries.BLOCK.getKey(originalLog.getBlock()).getPath();
        if (path.startsWith("stripped_")) path = path.substring("stripped_".length());
        String species;
        if (path.equals("mangrove_roots") || path.equals("muddy_mangrove_roots")) {
            species = "mangrove";
        } else {
            String[] suffixes = {"_log", "_wood", "_stem", "_hyphae"};
            species = null;
            for (String suffix : suffixes) {
                if (path.endsWith(suffix)) {
                    species = path.substring(0, path.length() - suffix.length());
                    break;
                }
            }
            if (species == null) return null;
        }

        return switch (species) {
            case "oak" -> new TreeReplantSpec(Items.OAK_SAPLING, Blocks.OAK_SAPLING, 1);
            case "spruce" -> new TreeReplantSpec(Items.SPRUCE_SAPLING, Blocks.SPRUCE_SAPLING, 1);
            case "birch" -> new TreeReplantSpec(Items.BIRCH_SAPLING, Blocks.BIRCH_SAPLING, 1);
            case "jungle" -> new TreeReplantSpec(Items.JUNGLE_SAPLING, Blocks.JUNGLE_SAPLING, 1);
            case "acacia" -> new TreeReplantSpec(Items.ACACIA_SAPLING, Blocks.ACACIA_SAPLING, 1);
            case "dark_oak" -> new TreeReplantSpec(Items.DARK_OAK_SAPLING, Blocks.DARK_OAK_SAPLING, 4);
            case "mangrove" -> new TreeReplantSpec(Items.MANGROVE_PROPAGULE, Blocks.MANGROVE_PROPAGULE, 1);
            case "cherry" -> new TreeReplantSpec(Items.CHERRY_SAPLING, Blocks.CHERRY_SAPLING, 1);
            case "pale_oak" -> new TreeReplantSpec(Items.PALE_OAK_SAPLING, Blocks.PALE_OAK_SAPLING, 1);
            default -> null;
        };
    }

    private static int countAvailable(List<ItemStack> drops, Item item) {
        int count = 0;
        for (ItemStack stack : drops) if (!stack.isEmpty() && stack.is(item)) count += stack.getCount();
        return count;
    }

    private static void consumeAvailable(List<ItemStack> drops, Item item, int amount) {
        int remaining = amount;
        for (ItemStack stack : drops) {
            if (remaining <= 0) break;
            if (stack.isEmpty() || !stack.is(item)) continue;
            int used = Math.min(remaining, stack.getCount());
            stack.shrink(used);
            remaining -= used;
        }
    }

    private static BlockPos findMaturePlant(Level level, BlockPos around) {
        for (int distance = 0; distance <= HARVEST_VERTICAL_TOLERANCE; distance++) {
            if (distance == 0) {
                if (level.hasChunkAt(around) && isMaturePlant(level, around, level.getBlockState(around))) {
                    return plantBase(level, around, level.getBlockState(around));
                }
            } else {
                BlockPos lower = around.below(distance);
                if (level.hasChunkAt(lower) && isMaturePlant(level, lower, level.getBlockState(lower))) {
                    return plantBase(level, lower, level.getBlockState(lower));
                }
                BlockPos upper = around.above(distance);
                if (level.hasChunkAt(upper) && isMaturePlant(level, upper, level.getBlockState(upper))) {
                    return plantBase(level, upper, level.getBlockState(upper));
                }
            }
        }
        return null;
    }

    private static BlockPos plantBase(Level level, BlockPos pos, BlockState state) {
        if (!isVerticalPlant(state)) return pos;
        BlockPos base = pos;
        while (level.hasChunkAt(base.below()) && level.getBlockState(base.below()).is(state.getBlock())) {
            base = base.below();
        }
        return base;
    }

    static boolean isMaturePlant(Level level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.getBlock() instanceof NetherWartBlock) {
            return state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
        }
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (path.equals("sweet_berry_bush") || path.equals("cocoa")) {
            Integer age = getIntegerProperty(state, "age");
            return age != null && age >= 2;
        }
        if (path.equals("cave_vines") || path.equals("cave_vines_plant")) {
            return Boolean.TRUE.equals(getBooleanProperty(state, "berries"));
        }
        if (isVerticalPlant(state)) {
            BlockPos base = plantBase(level, pos, state);
            return level.hasChunkAt(base.above()) && level.getBlockState(base.above()).is(state.getBlock());
        }
        return false;
    }

    private static boolean isVerticalPlant(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.equals("bamboo") || path.equals("sugar_cane")
                || path.equals("cactus") || path.equals("kelp") || path.equals("kelp_plant");
    }

    private static Integer getIntegerProperty(BlockState state, String name) {
        for (var property : state.getProperties()) {
            if (property.getName().equals(name)) {
                Object value = state.getValue(property);
                if (value instanceof Integer integer) return integer;
            }
        }
        return null;
    }

    private static Boolean getBooleanProperty(BlockState state, String name) {
        for (var property : state.getProperties()) {
            if (property.getName().equals(name)) {
                Object value = state.getValue(property);
                if (value instanceof Boolean bool) return bool;
            }
        }
        return null;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState setIntegerProperty(BlockState state, String name, int value) {
        for (var property : state.getProperties()) {
            if (property.getName().equals(name)) return state.setValue((net.minecraft.world.level.block.state.properties.Property) property, value);
        }
        return state;
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static BlockState setBooleanProperty(BlockState state, String name, boolean value) {
        for (var property : state.getProperties()) {
            if (property.getName().equals(name)) return state.setValue((net.minecraft.world.level.block.state.properties.Property) property, value);
        }
        return state;
    }

    private static BlockState resetAge(BlockState state) {
        if (state.getBlock() instanceof CropBlock) return state.setValue(CropBlock.AGE, 0);
        if (state.getBlock() instanceof NetherWartBlock) return state.setValue(NetherWartBlock.AGE, 0);
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (path.equals("sweet_berry_bush")) return setIntegerProperty(state, "age", 1);
        if (path.equals("cocoa")) return setIntegerProperty(state, "age", 0);
        if (path.equals("cave_vines") || path.equals("cave_vines_plant")) return setBooleanProperty(state, "berries", false);
        return null;
    }

    private static Item getReplantItem(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        Item item = switch (path) {
            case "wheat" -> Items.WHEAT_SEEDS;
            case "beetroots" -> Items.BEETROOT_SEEDS;
            case "carrots" -> Items.CARROT;
            case "potatoes" -> Items.POTATO;
            case "nether_wart" -> Items.NETHER_WART;
            default -> BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(path + "_seeds"))
                    .orElse(state.getBlock().asItem());
        };
        return item == Items.AIR ? null : item;
    }

    private static boolean consumeOne(List<ItemStack> drops, Item item) {
        for (ItemStack stack : drops) {
            if (!stack.isEmpty() && stack.is(item)) {
                stack.shrink(1);
                return true;
            }
        }
        return false;
    }

    static boolean applyCropReplant(ServerLevel level, BlockPos pos, BlockState state, List<ItemStack> drops) {
        BlockState replanted = resetAge(state);
        Item seed = getReplantItem(state);
        boolean hasSeed = seed != null && consumeOne(drops, seed);
        if (hasSeed && replanted != null && replanted.canSurvive(level, pos)) {
            level.setBlock(pos, replanted, 3);
            return true;
        }
        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        return false;
    }

    private static void spawnAtOrigin(ServerLevel level, BlockPos origin, List<ItemStack> drops) {
        Vec3 at = Vec3.atCenterOf(origin);
        for (ItemStack stack : drops) {
            if (stack.isEmpty()) continue;
            ItemStack remaining = stack.copy();
            while (!remaining.isEmpty()) {
                int amount = Math.min(remaining.getCount(), remaining.getMaxStackSize());
                ItemStack split = remaining.split(amount);
                ItemEntity entity = new ItemEntity(level, at.x, at.y, at.z, split);
                HoardholdService.markEligibleDrop(entity);
                level.addFreshEntity(entity);
            }
        }
    }

    private static boolean canContinueChain(ItemStack tool) {
        return BlockBreakingToolDurability.hasDurabilityForAnotherBlock(tool);
    }

    private static boolean isAxe(ItemStack stack) {
        return stack.is(ItemTags.AXES) || itemPathEndsWith(stack, "_axe");
    }

    private static boolean isHoe(ItemStack stack) {
        return stack.is(ItemTags.HOES) || itemPathEndsWith(stack, "_hoe");
    }

    private static boolean isPickaxe(ItemStack stack) {
        return stack.is(ItemTags.PICKAXES) || itemPathEndsWith(stack, "_pickaxe");
    }

    private static boolean isShovel(ItemStack stack) {
        return stack.is(ItemTags.SHOVELS) || itemPathEndsWith(stack, "_shovel");
    }

    private static boolean itemPathEndsWith(ItemStack stack, String suffix) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith(suffix);
    }

    static boolean isTreeLog(BlockState state) {
        if (state.is(BlockTags.LOGS)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.endsWith("_log") || path.endsWith("_stem") || path.endsWith("_hyphae") || path.endsWith("_wood")
                || path.equals("mangrove_roots") || path.equals("muddy_mangrove_roots");
    }

    private static boolean isTreeFoliage(BlockState state) {
        if (state.is(BlockTags.LEAVES)) return true;
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.endsWith("_leaves") || path.endsWith("_wart_block") || path.equals("shroomlight");
    }

    static boolean isOre(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.is(ConventionalBlockTags.ORES) || path.endsWith("_ore") || path.equals("ancient_debris");
    }


    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            unlockTalentsFromInventory(player);
        }
        if (++previewTickCounter % PREVIEW_INTERVAL_TICKS != 0) return;

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (!ServerPlayNetworking.canSend(player, ToolTalentPreviewPayload.TYPE)) {
                LAST_PREVIEWS.remove(player.getUUID());
                continue;
            }
            ToolTalentPreviewPayload next = computePreview(player);
            ToolTalentPreviewPayload previous = LAST_PREVIEWS.get(player.getUUID());
            if (!next.equals(previous)) {
                ServerPlayNetworking.send(player, next);
                if (next.positions().isEmpty()) LAST_PREVIEWS.remove(player.getUUID());
                else LAST_PREVIEWS.put(player.getUUID(), next);
            }
        }
        LAST_PREVIEWS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    private static ToolTalentPreviewPayload computePreview(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return emptyPreview();
        ItemStack tool = player.getMainHandItem();
        if (tool.isEmpty() || !canContinueChain(tool)) return emptyPreview();

        ServerLevel level = player.level();
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(PREVIEW_REACH));
        BlockHitResult hit = level.clip(new ClipContext(start, end,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.of(player)));
        if (hit.getType() != HitResult.Type.BLOCK) return emptyPreview();

        BlockPos origin = hit.getBlockPos();
        BlockState state = level.getBlockState(origin);
        if (BroadworkService.canPreview(player, origin, state, tool)) {
            return new ToolTalentPreviewPayload(ToolTalentPreviewPayload.MODE_BROADWORK,
                    BroadworkService.collectPreview(level, player, origin, player.getYRot(), player.getXRot(), hit.getDirection()));
        }
        if (!player.isShiftKeyDown()) return emptyPreview();
        if (SmartMineSelectorService.canPreview(player, origin, state, tool)) {
            return new ToolTalentPreviewPayload(ToolTalentPreviewPayload.MODE_SMS,
                    SmartMineSelectorService.collectPreview(level, origin, state.getBlock()));
        }
        if (isTreeLog(state) && isAxe(tool) && isUnlocked(player, TIMBER)
                && !isProtectedTreePosition(level, origin)) {
            return new ToolTalentPreviewPayload(ToolTalentPreviewPayload.MODE_TIMBER,
                    collectTreePreview(level, origin));
        }
        if (isOre(state) && isPickaxe(tool) && player.hasCorrectToolForDrops(state)
                && isUnlocked(player, VEINMINER)) {
            return new ToolTalentPreviewPayload(ToolTalentPreviewPayload.MODE_VEINMINER,
                    collectOrePreview(level, origin, state.getBlock()));
        }
        if (isHoe(tool) && isUnlocked(player, HARVESTER)
                && isMaturePlant(level, origin, state)) {
            return new ToolTalentPreviewPayload(ToolTalentPreviewPayload.MODE_HARVESTER,
                    collectHarvesterPreview(level, origin));
        }
        return emptyPreview();
    }

    private static ToolTalentPreviewPayload emptyPreview() {
        return new ToolTalentPreviewPayload(ToolTalentPreviewPayload.MODE_NONE, List.of());
    }

    private static List<BlockPos> collectTreePreview(ServerLevel level, BlockPos origin) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        visited.add(origin.asLong());
        ArrayList<BlockPos> result = new ArrayList<>();
        enqueueTreeNeighbors(level, origin, true, frontier, visited);
        while (!frontier.isEmpty() && result.size() < ToolTalentPreviewPayload.MAX_POSITIONS) {
            BlockPos pos = frontier.removeFirst();
            if (!level.hasChunkAt(pos) || isProtectedTreePosition(level, pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (isTreeLog(state)) {
                result.add(pos.immutable());
                enqueueTreeNeighbors(level, pos, true, frontier, visited);
            } else if (isTreeFoliage(state)) {
                result.add(pos.immutable());
                enqueueTreeNeighbors(level, pos, false, frontier, visited);
            }
        }
        return List.copyOf(result);
    }

    private static List<BlockPos> collectOrePreview(ServerLevel level, BlockPos origin, Block ore) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        visited.add(origin.asLong());
        ArrayList<BlockPos> result = new ArrayList<>();
        // The looked-at ore is part of the vein shape too. Include it in the payload;
        // otherwise the preview outlines only its neighbors and leaves a visible hole.
        if (level.hasChunkAt(origin) && level.getBlockState(origin).getBlock() == ore) {
            result.add(origin.immutable());
        }
        enqueueOreNeighbors(level, origin, ore, frontier, visited);
        while (!frontier.isEmpty() && result.size() < ToolTalentPreviewPayload.MAX_POSITIONS) {
            BlockPos pos = frontier.removeFirst();
            if (!level.hasChunkAt(pos) || level.getBlockState(pos).getBlock() != ore) continue;
            result.add(pos.immutable());
            enqueueOreNeighbors(level, pos, ore, frontier, visited);
        }
        return List.copyOf(result);
    }

    private static List<BlockPos> collectHarvesterPreview(ServerLevel level, BlockPos origin) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        ArrayList<BlockPos> result = new ArrayList<>();
        BlockPos base = plantBase(level, origin, level.getBlockState(origin));
        frontier.add(base.immutable());
        visited.add(base.asLong());
        while (!frontier.isEmpty() && result.size() < ToolTalentPreviewPayload.MAX_POSITIONS) {
            BlockPos pos = frontier.removeFirst();
            if (!level.hasChunkAt(pos) || !isMaturePlant(level, pos, level.getBlockState(pos))) continue;
            result.add(pos.immutable());
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos found = findMaturePlant(level, pos.offset(dx, 0, dz));
                if (found != null && visited.add(found.asLong())) frontier.addLast(found.immutable());
            }
        }
        return List.copyOf(result);
    }

    static int scanOreCountForGameTest(ServerLevel level, BlockPos origin, Block ore) {
        return collectOrePreview(level, origin, ore).size();
    }

    static int scanTreeCountForGameTest(ServerLevel level, BlockPos origin) {
        return collectTreePreview(level, origin).size();
    }

    static boolean timberBlockConsumesDurabilityForGameTest(BlockState state) {
        return isTreeLog(state);
    }

    static void processVeinminerForGameTest(ServerLevel level, ServerPlayer player,
                                            BlockPos origin, Block ore, ItemStack tool) {
        processVeinminer(level, player, origin, ore, tool);
    }

    static void processVeinminerForGameTest(ServerLevel level, ServerPlayer player,
                                            BlockPos origin, Block ore, ItemStack tool,
                                            int durabilityDamagePerBlock) {
        processVeinminer(level, player, origin, ore, tool, durabilityDamagePerBlock);
    }

    static void processTimberForGameTest(ServerLevel level, ServerPlayer player,
                                         BlockPos origin, BlockState originState, ItemStack tool) {
        processTimber(level, player, origin, originState, tool);
    }

    static void processTimberForGameTest(ServerLevel level, ServerPlayer player,
                                         BlockPos origin, BlockState originState, ItemStack tool,
                                         int durabilityDamagePerBlock) {
        processTimber(level, player, origin, originState, tool, durabilityDamagePerBlock);
    }

    static boolean isHarvesterToolForGameTest(ItemStack tool) { return tool != null && isHoe(tool); }

    static void processHarvesterForGameTest(ServerLevel level, ServerPlayer player,
                                            BlockPos origin, ItemStack tool) {
        processHarvester(level, player, origin, tool);
    }

    static boolean tryReplantTreeForGameTest(ServerLevel level, ServerPlayer player,
                                             BlockPos origin, BlockState originalLog, List<ItemStack> drops) {
        TreeReplantSpec spec = treeReplantSpec(originalLog);
        if (spec == null) return false;
        int before = countAvailable(drops, spec.item());
        List<BlockPos> positions = findTreePlantingPositions(level, origin, originalLog);
        // Model a completed Timber chop: clear the clicked log and all selected root logs
        // only after the root scan has captured their original positions.
        level.setBlock(origin, Blocks.AIR.defaultBlockState(), 3);
        for (BlockPos pos : positions) level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        tryReplantTree(level, positions, originalLog, drops);
        return before > countAvailable(drops, spec.item());
    }

    static void harvestForGameTest(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack tool) {
        processHarvester(level, player, pos, tool);
    }

    static boolean addLegacyProtectedBlockForGameTest(ServerLevel level, BlockPos pos) {
        LegacyUltraVeinChopData.addProtectedBlockForGameTest(level, pos);
        return LegacyUltraVeinChopData.isProtectedTreeBlock(level, pos);
    }

    static boolean addLegacySafeAreaForGameTest(ServerLevel level, int chunkX, int chunkZ, BlockPos pos) {
        LegacyUltraVeinChopData.addSafeChunkForGameTest(level, chunkX, chunkZ);
        return LegacyUltraVeinChopData.isInsideSafeArea(level, pos);
    }
}
