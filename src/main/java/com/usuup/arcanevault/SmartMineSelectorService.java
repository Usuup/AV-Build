package com.usuup.arcanevault;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative, bounded connected-block mining for the built-in Smart Mine Selector. */
public final class SmartMineSelectorService {
    public static final TagKey<Block> SMART_MINE_SELECTOR_BLOCKS = TagKey.create(
            Registries.BLOCK, Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "smart_mine_selector_blocks"));
    public static final int MAX_BLOCKS_PER_TICK = 32;
    public static final int MAX_BLOCKS_PER_ACTION = 512;
    private static final int MAX_SCANNED_POSITIONS_PER_ACTION = 16_384;
    private static final int MAX_FRONTIER_SIZE = 16_384;

    private static final Map<UUID, Boolean> ENABLED = new HashMap<>();
    private static final Map<UUID, PendingTrigger> PENDING = new HashMap<>();
    private static final Map<UUID, MiningJob> JOBS = new HashMap<>();
    private static boolean registered;

    private record PendingTrigger(BlockPos pos, Block block, ItemStack tool) {}

    private static final class MiningJob {
        final ServerLevel level;
        final BlockPos origin;
        final Block block;
        final ItemStack tool;
        final ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        final LongOpenHashSet visited = new LongOpenHashSet();
        int scanned;
        int processed;
        BlockPos activeBlock;
        float breakProgress;
        int breakStage = -1;

        MiningJob(ServerLevel level, BlockPos origin, Block block, ItemStack tool) {
            this.level = level;
            this.origin = origin.immutable();
            this.block = block;
            this.tool = tool;
            visited.add(origin.asLong());
        }
    }

    private SmartMineSelectorService() {}

    public static void register() {
        if (registered) return;
        registered = true;
        PayloadTypeRegistry.serverboundPlay().register(
                SmartMineSelectorTogglePayload.TYPE, SmartMineSelectorTogglePayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(
                SmartMineSelectorStatePayload.TYPE, SmartMineSelectorStatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(SmartMineSelectorTogglePayload.TYPE,
                (payload, context) -> toggle(context.player()));
        PlayerBlockBreakEvents.BEFORE.register(SmartMineSelectorService::beforeBreak);
        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (level instanceof ServerLevel serverLevel) {
                PlayerPlacedBlockData.get(serverLevel).remove(pos);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(SmartMineSelectorService::tick);
    }

    public static void onJoin(ServerPlayer player) {
        UUID id = player.getUUID();
        ENABLED.put(id, false);
        PENDING.remove(id);
        JOBS.remove(id);
        syncState(player);
    }

    public static void onRespawn(ServerPlayer player) {
        ENABLED.putIfAbsent(player.getUUID(), false);
        syncState(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        ENABLED.remove(id);
        PENDING.remove(id);
        JOBS.remove(id);
    }

    public static boolean isEnabled(ServerPlayer player) {
        return player != null && ENABLED.getOrDefault(player.getUUID(), false);
    }

    /** Origin has no Talent Tree: SMS is a built-in toggle, not an unlock. */
    public static boolean isUnlocked(ServerPlayer player) {
        return player != null && player.isAlive();
    }

    public static boolean isEligible(BlockState state) {
        return state != null && state.is(SMART_MINE_SELECTOR_BLOCKS);
    }

    public static boolean matchesTool(ServerPlayer player, BlockState state, ItemStack tool) {
        if (player == null || state == null || tool == null || tool.isEmpty()) return false;
        if (state.is(SMART_MINE_SELECTOR_BLOCKS)) {
            if (tool.is(ItemTags.PICKAXES) && isPickaxeBlock(state)) {
                return true;
            }
            if (tool.is(ItemTags.SHOVELS) && isShovelBlock(state)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isPickaxeBlock(BlockState state) {
        return state.is(Blocks.GRANITE) || state.is(Blocks.DIORITE) || state.is(Blocks.ANDESITE)
                || state.is(Blocks.TUFF) || state.is(Blocks.CALCITE);
    }

    private static boolean isShovelBlock(BlockState state) {
        return state.is(Blocks.GRAVEL) || state.is(Blocks.CLAY);
    }

    private static boolean beforeBreak(Level level, net.minecraft.world.entity.player.Player player,
                                       BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer serverPlayer)) {
            return true;
        }

        UUID id = player.getUUID();
        PENDING.remove(id);
        if (player.isCreative() || player.isSpectator() || !player.isShiftKeyDown()
                || !isEnabled(serverPlayer) || !isUnlocked(serverPlayer)
                || !isEligible(state)
                || !matchesTool(serverPlayer, state, player.getMainHandItem())) {
            return true;
        }

        if (JOBS.containsKey(id)) return true;
        ItemStack tool = player.getMainHandItem();
        if (BlockBreakingToolDurability.cancelTriggerBreakAtLastDurability(serverPlayer, tool, true)) {
            return false;
        }

        PENDING.put(id, new PendingTrigger(pos.immutable(), state.getBlock(), tool));
        return true;
    }

    /** Invoked at destroyBlock() TAIL, after vanilla has charged the trigger block's durability. */
    public static void onVanillaBlockBreakCompleted(ServerPlayer player, BlockPos pos, boolean broken) {
        if (player == null) return;
        UUID id = player.getUUID();
        PendingTrigger pending = PENDING.remove(id);
        if (pending == null || !pending.pos().equals(pos) || !broken
                || !isEnabled(player) || !isUnlocked(player)
                || player.isCreative() || player.isSpectator()) return;

        ItemStack tool = player.getMainHandItem();
        if (tool != pending.tool() || !BlockBreakingToolDurability.hasDurabilityForAnotherBlock(tool)) return;

        MiningJob job = new MiningJob(player.level(), pos, pending.block(), tool);
        enqueueNeighbors(job, pos);
        if (!job.frontier.isEmpty()) {
            JOBS.put(id, job);
            player.sendSystemMessage(Component.literal("SMS: connected blocks queued"), true);
        }
    }

    private static void enqueueNeighbors(MiningJob job, BlockPos center) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos next = center.offset(dx, dy, dz);
                    if (!job.level.hasChunkAt(next) || !job.visited.add(next.asLong())) continue;
                    if (++job.scanned > MAX_SCANNED_POSITIONS_PER_ACTION) return;
                    if (job.level.getBlockState(next).getBlock() != job.block) continue;
                    if (job.frontier.size() >= MAX_FRONTIER_SIZE) return;
                    job.frontier.addLast(next.immutable());
                }
            }
        }
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            processJob(player);
        }
    }

    private static void processJob(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        MiningJob job = JOBS.get(id);
        if (job == null) return;

        if (!player.isAlive() || player.level() != job.level || !isEnabled(player)
                || !isUnlocked(player) || !BlockBreakingToolDurability.isActiveMainHandTool(player, job.tool)
                || !BlockBreakingToolDurability.hasDurabilityForAnotherBlock(player.getMainHandItem())) {
            finishJob(player, job, "SMS stopped");
            return;
        }

        if (job.activeBlock == null) {
            while (!job.frontier.isEmpty()) {
                if (job.processed >= MAX_BLOCKS_PER_ACTION
                        || job.scanned >= MAX_SCANNED_POSITIONS_PER_ACTION) {
                    finishJob(player, job, "SMS limit reached (" + job.processed + " blocks)");
                    return;
                }
                BlockPos candidate = job.frontier.removeFirst();
                if (!job.level.hasChunkAt(candidate)) continue;
                BlockState candidateState = job.level.getBlockState(candidate);
                if (candidateState.getBlock() != job.block
                        || !matchesTool(player, candidateState, player.getMainHandItem())) continue;
                job.activeBlock = candidate.immutable();
                job.breakProgress = 0.0F;
                job.breakStage = -1;
                break;
            }
        }

        if (job.activeBlock == null) {
            finishJob(player, job, "SMS complete: " + job.processed + " blocks");
            return;
        }

        BlockPos pos = job.activeBlock;
        BlockState state = job.level.getBlockState(pos);
        if (state.getBlock() != job.block || !matchesTool(player, state, player.getMainHandItem())) {
            job.level.destroyBlockProgress(player.getId(), pos, -1);
            job.activeBlock = null;
            job.breakProgress = 0.0F;
            job.breakStage = -1;
            return;
        }

        float perTickProgress = state.getDestroyProgress(player, job.level, pos);
        if (!(perTickProgress > 0.0F) || !Float.isFinite(perTickProgress)) {
            job.level.destroyBlockProgress(player.getId(), pos, -1);
            job.activeBlock = null;
            job.breakProgress = 0.0F;
            job.breakStage = -1;
            return;
        }

        job.breakProgress += perTickProgress;
        int stage = Math.min(9, (int) (job.breakProgress * 10.0F));
        if (stage != job.breakStage) {
            job.level.destroyBlockProgress(player.getId(), pos, stage);
            job.breakStage = stage;
        }
        if (job.breakProgress < 1.0F) return;

        job.level.destroyBlockProgress(player.getId(), pos, -1);
        job.activeBlock = null;
        job.breakProgress = 0.0F;
        job.breakStage = -1;

        BlockEntity blockEntity = job.level.getBlockEntity(pos);
        List<ItemStack> drops = Block.getDrops(state, job.level, pos, blockEntity, player, job.tool.copy());
        if (!job.level.destroyBlock(pos, false)) return;
        spawnDrops(job.level, job.origin, drops);
        state.spawnAfterBreak(job.level, pos, job.tool.copy(), true);
        job.processed++;

        if (!BlockBreakingToolDurability.damageAfterBlock(job.level, player, job.tool, 1)) {
            finishJob(player, job, "SMS stopped: final durability protected");
            return;
        }
        enqueueNeighbors(job, pos);

        if (job.frontier.isEmpty()) {
            finishJob(player, job, "SMS complete: " + job.processed + " blocks");
        } else if (job.processed >= MAX_BLOCKS_PER_ACTION
                || job.scanned >= MAX_SCANNED_POSITIONS_PER_ACTION) {
            finishJob(player, job, "SMS limit reached (" + job.processed + " blocks)");
        }
    }

    private static void finishJob(ServerPlayer player, MiningJob job, String message) {
        JOBS.remove(player.getUUID(), job);
        if (job.activeBlock != null) job.level.destroyBlockProgress(player.getId(), job.activeBlock, -1);
        BlockBreakingToolDurability.finishJob(player);
        player.sendSystemMessage(Component.literal(message), true);
    }

    private static void spawnDrops(ServerLevel level, BlockPos origin, List<ItemStack> drops) {
        Vec3 at = Vec3.atCenterOf(origin);
        for (ItemStack stack : drops) {
            if (stack.isEmpty()) continue;
            ItemStack remaining = stack.copy();
            while (!remaining.isEmpty()) {
                int amount = Math.min(remaining.getCount(), remaining.getMaxStackSize());
                ItemStack split = remaining.split(amount);
                ItemEntity entity = new ItemEntity(level, at.x, at.y, at.z, split);
                GroundItemClumpService.markDistinctDrop(entity);
                level.addFreshEntity(entity);
            }
        }
    }

    private static void toggle(ServerPlayer player) {
        if (!isUnlocked(player)) {
            ENABLED.put(player.getUUID(), false);
            player.sendSystemMessage(Component.literal("SMS is locked in the Utility Talent branch."), true);
            syncState(player);
            return;
        }

        boolean enabled = !isEnabled(player);
        ENABLED.put(player.getUUID(), enabled);
        if (!enabled) {
            MiningJob job = JOBS.remove(player.getUUID());
            if (job != null) { if (job.activeBlock != null) job.level.destroyBlockProgress(player.getId(), job.activeBlock, -1); BlockBreakingToolDurability.finishJob(player); }
        }
        player.sendSystemMessage(Component.literal(enabled ? "SMS enabled" : "SMS disabled"), true);
        syncState(player);
    }

    private static void syncState(ServerPlayer player) {
        ServerPlayNetworking.send(player, new SmartMineSelectorStatePayload(isEnabled(player)));
    }

    public static void recordPlacedBlock(ServerLevel level, BlockPos pos, BlockState state) {
        if (isEligible(state)) PlayerPlacedBlockData.get(level).add(pos);
    }

    public static boolean canPreview(ServerPlayer player, BlockPos pos, BlockState state, ItemStack tool) {
        return isEnabled(player) && isUnlocked(player) && isEligible(state)
                && matchesTool(player, state, tool);
    }

    public static List<BlockPos> collectPreview(ServerLevel level, BlockPos origin, Block block) {
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        ArrayList<BlockPos> positions = new ArrayList<>();
        visited.add(origin.asLong());
        positions.add(origin.immutable());
        frontier.add(origin.immutable());
        while (!frontier.isEmpty() && positions.size() < ToolTalentPreviewPayload.MAX_POSITIONS) {
            BlockPos center = frontier.removeFirst();
            for (int dx = -1; dx <= 1; dx++) {
                for (int dy = -1; dy <= 1; dy++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        if (dx == 0 && dy == 0 && dz == 0) continue;
                        BlockPos next = center.offset(dx, dy, dz);
                        if (!level.hasChunkAt(next) || !visited.add(next.asLong())) continue;
                        if (level.getBlockState(next).getBlock() == block) {
                            positions.add(next.immutable());
                            frontier.addLast(next.immutable());
                        }
                    }
                }
            }
        }
        return List.copyOf(positions);
    }

    public static void setEnabledForGameTest(ServerPlayer player, boolean enabled) {
        ENABLED.put(player.getUUID(), enabled && isUnlocked(player));
    }

    public static int getProcessedBlocksForGameTest(ServerPlayer player) {
        MiningJob job = JOBS.get(player.getUUID());
        return job == null ? 0 : job.processed;
    }

    public static boolean hasActiveJobForGameTest(ServerPlayer player) {
        return JOBS.containsKey(player.getUUID());
    }
    public static ItemStack getJobToolForGameTest(ServerPlayer player) {
        MiningJob job = player == null ? null : JOBS.get(player.getUUID());
        return job == null ? ItemStack.EMPTY : job.tool.copy();
    }

    public static void processJobForGameTest(ServerPlayer player) {
        processJob(player);
    }

    public static boolean matchesToolForGameTest(ServerPlayer player, BlockState state, ItemStack tool) {
        return matchesTool(player, state, tool);
    }

    public static boolean isEnabledForGameTest(ServerPlayer player) {
        return isEnabled(player);
    }

    public static void clearForGameTest(ServerPlayer player) {
        ENABLED.remove(player.getUUID());
        PENDING.remove(player.getUUID());
        JOBS.remove(player.getUUID());
    }
}
