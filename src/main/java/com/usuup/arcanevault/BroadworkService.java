package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Server-authoritative 3x3 block breaking and vanilla tool interaction. */
public final class BroadworkService {
    public static final Identifier ADVANCEMENT_ID = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "talent_tree/skill/utility/broadwork");
    public static final int MAX_BLOCKS_PER_TICK = 4;
    public static final int MAX_BLOCKS_PER_ACTION = 9;

    private static final Map<UUID, Boolean> ENABLED = new HashMap<>();
    private static final Map<UUID, BroadworkOrientationMode> ORIENTATION = new HashMap<>();
    private static final Map<UUID, PendingBreak> PENDING = new HashMap<>();
    private static final Map<UUID, BreakJob> JOBS = new HashMap<>();
    private static final Map<UUID, MiningSession> MINING = new HashMap<>();
    private static boolean registered;

    private record PendingBreak(BlockPos origin, ItemStack tool, List<BlockPos> area) {}
    private static final class MiningSession {
        final ServerLevel level;
        final BlockPos origin;
        final ItemStack tool;
        Direction hitFace;
        List<BlockPos> area;
        List<BlockPos> cells;
        float progress;
        long lastHeartbeatTick;
        MiningSession(ServerLevel level, BlockPos origin, ItemStack tool, Direction hitFace,
                      List<BlockPos> area, List<BlockPos> cells) {
            this.level = level; this.origin = origin.immutable(); this.tool = tool; this.hitFace = hitFace;
            this.area = List.copyOf(area); this.cells = List.copyOf(cells);
            this.lastHeartbeatTick = level.getServer().getTickCount();
        }
    }

    private static final class BreakJob {
        final ServerLevel level;
        final BlockPos origin;
        final ItemStack tool;
        final ArrayDeque<BlockPos> queue;
        int processed = 1; // The vanilla-triggered center block already broke.

        BreakJob(ServerLevel level, BlockPos origin, ItemStack tool, List<BlockPos> area) {
            this.level = level;
            this.origin = origin.immutable();
            this.tool = tool;
            this.queue = new ArrayDeque<>();
            for (BlockPos pos : area) if (!pos.equals(origin)) queue.addLast(pos.immutable());
        }
    }

    private BroadworkService() {}

    public static void register() {
        if (registered) return;
        registered = true;
        PayloadTypeRegistry.serverboundPlay().register(BroadworkTogglePayload.TYPE, BroadworkTogglePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BroadworkModeCyclePayload.TYPE, BroadworkModeCyclePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BroadworkMiningHoldPayload.TYPE, BroadworkMiningHoldPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(BroadworkStatePayload.TYPE, BroadworkStatePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BroadworkTogglePayload.TYPE,
                (payload, context) -> toggle(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(BroadworkModeCyclePayload.TYPE,
                (payload, context) -> cycleOrientation(context.player(), true));
        ServerPlayNetworking.registerGlobalReceiver(BroadworkMiningHoldPayload.TYPE,
                (payload, context) -> handleMiningHold(context.player(), payload));
        PlayerBlockBreakEvents.BEFORE.register(BroadworkService::beforeBreak);
        UseBlockCallback.EVENT.register(BroadworkService::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(BroadworkService::tick);
    }

    public static void onJoin(ServerPlayer player) {
        UUID id = player.getUUID();
        ENABLED.put(id, false);
        ORIENTATION.put(id, BroadworkOrientationMode.AUTO);
        PENDING.remove(id);
        JOBS.remove(id);
        clearMining(player);
        syncState(player);
    }

    public static void onRespawn(ServerPlayer player) {
        clearMining(player);
        ENABLED.putIfAbsent(player.getUUID(), false);
        ORIENTATION.putIfAbsent(player.getUUID(), BroadworkOrientationMode.AUTO);
        syncState(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        ENABLED.remove(id);
        ORIENTATION.remove(id);
        PENDING.remove(id);
        JOBS.remove(id);
        clearMining(player);
    }

    public static boolean isEnabled(ServerPlayer player) {
        return player != null && ENABLED.getOrDefault(player.getUUID(), false);
    }

    public static boolean isUnlocked(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return false;
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(ADVANCEMENT_ID);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    public static boolean isValidTool(ItemStack tool) {
        return tool != null && !tool.isEmpty()
                && (tool.is(ItemTags.PICKAXES) || tool.is(ItemTags.AXES)
                || tool.is(ItemTags.SHOVELS) || tool.is(ItemTags.HOES));
    }

    /** Left-click eligibility follows the vanilla mineable-with tool tags. */
    public static boolean isBreakCompatible(BlockState state, ItemStack tool) {
        if (state == null || state.isAir() || !isValidTool(tool)) return false;
        if (tool.is(ItemTags.PICKAXES)) return state.is(BlockTags.MINEABLE_WITH_PICKAXE);
        if (tool.is(ItemTags.AXES)) return state.is(BlockTags.MINEABLE_WITH_AXE);
        if (tool.is(ItemTags.SHOVELS)) return state.is(BlockTags.MINEABLE_WITH_SHOVEL);
        if (tool.is(ItemTags.HOES)) return state.is(BlockTags.MINEABLE_WITH_HOE);
        return false;
    }

    private static boolean beforeBreak(Level level, net.minecraft.world.entity.player.Player player,
                                       BlockPos pos, BlockState state, BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel) || !(player instanceof ServerPlayer serverPlayer)
                || player.isCreative() || player.isSpectator() || player.isShiftKeyDown()) return true;

        UUID id = player.getUUID();
        PENDING.remove(id);
        ItemStack tool = player.getMainHandItem();
        if (!isEnabled(serverPlayer) || !isUnlocked(serverPlayer)
                || !isBreakCompatible(state, tool) || !player.hasCorrectToolForDrops(state)
                || JOBS.containsKey(id)) return true;

        if (BlockBreakingToolDurability.cancelTriggerBreakAtLastDurability(serverPlayer, tool, true)) {
            return false;
        }

        Direction hitFace = getTargetFace(serverPlayer, pos);
        List<BlockPos> area = BroadworkArea.collect(pos, player.getYRot(), player.getXRot(),
                orientationMode(serverPlayer), hitFace);
        PENDING.put(id, new PendingBreak(pos.immutable(), tool, area));
        return true;
    }

    /** Called at destroyBlock() TAIL, after vanilla has applied center-block durability. */
    public static void onVanillaBlockBreakCompleted(ServerPlayer player, BlockPos pos, boolean broken) {
        if (player == null) return;
        UUID id = player.getUUID();
        PendingBreak pending = PENDING.remove(id);
        if (pending == null || !pending.origin().equals(pos) || !broken
                || !isEnabled(player) || !isUnlocked(player)
                || player.isCreative() || player.isSpectator() || player.isShiftKeyDown()
                || player.getMainHandItem() != pending.tool()
                || !BlockBreakingToolDurability.hasDurabilityForAnotherBlock(player.getMainHandItem())) {
            return;
        }

        BreakJob job = new BreakJob(player.level(), pos, pending.tool(), pending.area());
        if (!job.queue.isEmpty()) {
            JOBS.put(id, job);
            player.sendSystemMessage(Component.literal("Broadwork: 3x3 queued"), true);
        }
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) { processJob(player); processMining(player); }
    }

    private static void processJob(ServerPlayer player) {
        if (player == null) return;
        BreakJob job = JOBS.get(player.getUUID());
        if (job == null) return;

        if (!player.isAlive() || player.level() != job.level || !isEnabled(player) || !isUnlocked(player)
                || player.isShiftKeyDown()
                || !BlockBreakingToolDurability.isActiveMainHandTool(player, job.tool)
                || !BlockBreakingToolDurability.hasDurabilityForAnotherBlock(player.getMainHandItem())) {
            finishJob(player, job, "Broadwork stopped");
            return;
        }

        int processedThisTick = 0;
        while (!job.queue.isEmpty() && processedThisTick < MAX_BLOCKS_PER_TICK
                && job.processed < MAX_BLOCKS_PER_ACTION) {
            if (!BlockBreakingToolDurability.canContinueChain(player, job.tool)) {
                finishJob(player, job, "Broadwork stopped: durability protected");
                return;
            }

            BlockPos pos = job.queue.removeFirst();
            if (!job.level.hasChunkAt(pos)) continue;
            BlockState state = job.level.getBlockState(pos);
            if (!BroadworkVisibility.isVisible(job.level, player, job.origin, pos)
                    || !isBreakCompatible(state, player.getMainHandItem())
                    || !player.hasCorrectToolForDrops(state)) continue;

            BlockEntity blockEntity = job.level.getBlockEntity(pos);
            List<ItemStack> drops = Block.getDrops(state, job.level, pos, blockEntity, player, job.tool.copy());
            if (!job.level.destroyBlock(pos, false)) continue;

            spawnDrops(job.level, job.origin, drops);
            state.spawnAfterBreak(job.level, pos, job.tool.copy(), true);
            job.processed++;
            processedThisTick++;

            if (!BlockBreakingToolDurability.damageAfterBlock(job.level, player, job.tool, 1)) {
                finishJob(player, job, "Broadwork stopped: final durability protected");
                return;
            }
        }

        if (job.queue.isEmpty() || job.processed >= MAX_BLOCKS_PER_ACTION) {
            finishJob(player, job, "Broadwork complete: " + job.processed + "/9");
        }
    }

    private static void finishJob(ServerPlayer player, BreakJob job, String message) {
        JOBS.remove(player.getUUID(), job);
        BlockBreakingToolDurability.finishJob(player);
        player.sendSystemMessage(Component.literal(message), true);
    }

    private static InteractionResult onUseBlock(net.minecraft.world.entity.player.Player player, Level level,
                                                 InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isShiftKeyDown()
                || !(level instanceof ServerLevel serverLevel)
                || !(player instanceof ServerPlayer serverPlayer)
                || player.isCreative() || player.isSpectator()
                || !isEnabled(serverPlayer) || !isUnlocked(serverPlayer)
                || !isValidTool(player.getMainHandItem())) return InteractionResult.PASS;

        ItemStack tool = player.getMainHandItem();
        if (!BlockBreakingToolDurability.hasDurabilityForAnotherBlock(tool)) {
            BlockBreakingToolDurability.cancelTriggerBreakAtLastDurability(serverPlayer, tool, true);
            return InteractionResult.FAIL;
        }

        int changed = processRightClick(serverLevel, serverPlayer, hand, hit.getBlockPos(),
                player.getYRot(), player.getXRot(), hit.getDirection());
        return changed > 0 ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    private static int processRightClick(ServerLevel level, ServerPlayer player, InteractionHand hand,
                                         BlockPos origin, float yaw, float pitch,
                                         net.minecraft.core.Direction clickedFace) {
        List<BlockPos> area = BroadworkArea.collect(origin, yaw, pitch,
                orientationMode(player), clickedFace);
        int changed = 0;

        for (BlockPos pos : area) {
            if (!level.hasChunkAt(pos) || level.getBlockState(pos).isAir()
                    || !BroadworkVisibility.isVisibleForPlane(level, player, origin, pos, area,
                    BroadworkArea.isHorizontal(yaw, pitch, orientationMode(player), clickedFace), clickedFace)) continue;
            ItemStack activeTool = player.getItemInHand(hand);
            if (!BlockBreakingToolDurability.canContinueChain(player, activeTool)) break;

            BlockState before = level.getBlockState(pos);
            ItemStack simulationTool = activeTool.copy();
            BlockHitResult blockHit = new BlockHitResult(
                    Vec3.atCenterOf(pos), clickedFace, pos, false);
            InteractionResult result;
            player.setItemInHand(hand, simulationTool);
            try {
                result = simulationTool.useOn(new UseOnContext(player, hand, blockHit));
            } finally {
                player.setItemInHand(hand, activeTool);
            }

            BlockState after = level.getBlockState(pos);
            if (!result.consumesAction() || before.equals(after)) continue;

            changed++;
            if (!BlockBreakingToolDurability.damageAfterBlock(level, player, activeTool, 1)) break;
        }

        if (changed > 0) {
            BlockBreakingToolDurability.finishJob(player);
            player.sendSystemMessage(Component.literal("Broadwork: " + changed + "/9 blocks"), true);
        }
        return changed;
    }

    private static void spawnDrops(ServerLevel level, BlockPos origin, List<ItemStack> drops) {
        Vec3 at = Vec3.atCenterOf(origin);
        for (ItemStack stack : drops) {
            if (stack.isEmpty()) continue;
            ItemStack remaining = stack.copy();
            while (!remaining.isEmpty()) {
                int amount = Math.min(remaining.getCount(), remaining.getMaxStackSize());
                ItemStack split = remaining.split(amount);
                level.addFreshEntity(new ItemEntity(level, at.x, at.y, at.z, split));
            }
        }
    }

    private static void toggle(ServerPlayer player) {
        if (!isUnlocked(player)) {
            ENABLED.put(player.getUUID(), false);
            player.sendSystemMessage(Component.literal("Broadwork is locked in the Utility Talent branch."), true);
            syncState(player);
            return;
        }

        boolean enabled = !isEnabled(player);
        ENABLED.put(player.getUUID(), enabled);
        if (!enabled) {
            BreakJob job = JOBS.remove(player.getUUID());
            if (job != null) BlockBreakingToolDurability.finishJob(player);
            clearMining(player);
        }
        player.sendSystemMessage(Component.literal("Broadwork: " + (enabled ? "ON" : "OFF")
                + " (" + orientationMode(player).name() + ")"), true);
        syncState(player);
    }

    private static BroadworkOrientationMode orientationMode(ServerPlayer player) {
        return player == null ? BroadworkOrientationMode.AUTO
                : ORIENTATION.getOrDefault(player.getUUID(), BroadworkOrientationMode.AUTO);
    }

    private static void cycleOrientation(ServerPlayer player, boolean sendFeedback) {
        if (player == null) return;
        if (!isUnlocked(player)) {
            ORIENTATION.put(player.getUUID(), BroadworkOrientationMode.AUTO);
            if (sendFeedback) {
                player.sendSystemMessage(Component.literal("Broadwork orientation is locked with the Utility talent."), true);
                syncState(player);
            }
            return;
        }
        BroadworkOrientationMode next = orientationMode(player).next();
        ORIENTATION.put(player.getUUID(), next);
        if (sendFeedback) {
            player.sendSystemMessage(Component.literal("Broadwork Mode: " + next.name()), true);
            syncState(player);
        }
    }

    private static BlockHitResult getTargetBlockHit(ServerPlayer player, BlockPos target) {
        Vec3 start = player.getEyePosition();
        Vec3 end = start.add(player.getLookAngle().scale(6.0D));
        var hit = player.level().clip(new ClipContext(start, end,
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.of(player)));
        return hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(target)
                ? (BlockHitResult) hit : null;
    }

    private static Direction getTargetFace(ServerPlayer player, BlockPos target) {
        BlockHitResult hit = getTargetBlockHit(player, target);
        return hit == null ? Direction.UP : hit.getDirection();
    }

    private static void syncState(ServerPlayer player) {
        ServerPlayNetworking.send(player, new BroadworkStatePayload(isEnabled(player), orientationMode(player).networkId()));
    }

    public static boolean canPreview(ServerPlayer player, BlockPos pos, BlockState state, ItemStack tool) {
        return isEnabled(player) && isUnlocked(player) && !player.isShiftKeyDown()
                && !player.isCreative() && !player.isSpectator()
                && isValidTool(tool) && state != null && !state.isAir();
    }

    public static List<BlockPos> collectPreview(ServerLevel level, ServerPlayer player, BlockPos origin,
                                                float yaw, float pitch, Direction hitFace) {
        List<BlockPos> area = BroadworkArea.collect(origin, yaw, pitch, orientationMode(player), hitFace);
        boolean horizontal = BroadworkArea.isHorizontal(yaw, pitch, orientationMode(player), hitFace);
        return area.stream()
                .filter(pos -> level.hasChunkAt(pos) && !level.getBlockState(pos).isAir())
                .filter(pos -> BroadworkVisibility.isVisibleForPlane(level, player, origin, pos, area, horizontal, hitFace))
                .toList();
    }


    public static boolean handleMiningAction(ServerPlayer player, BlockPos pos,
                                             ServerboundPlayerActionPacket.Action action, Direction direction) {
        if (player == null || pos == null || action == null) return false;
        UUID id = player.getUUID();
        // Vanilla may finish its local single-block prediction before the combined 3x3
        // accumulator is complete. Keep the server session and correct the predicted block.
        if (action == ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK) {
            MiningSession session = MINING.get(id);
            if (session == null || !session.origin.equals(pos)) return false;
            player.connection.send(new ClientboundBlockUpdatePacket(
                    session.origin, session.level.getBlockState(session.origin)));
            return true;
        }
        if (action == ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK) {
            MiningSession old = MINING.get(id);
            if (old == null || !old.origin.equals(pos)) return false;
            MINING.remove(id);
            clearMiningProgress(player, old);
            return true;
        }
        if (action != ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK) return MINING.containsKey(id);
        // This mixin runs before vanilla's reach check, so repeat the server ray/reach
        // validation. A stale predicted START must not fall through and break a neighbor.
        boolean inReach = player.getEyePosition().distanceToSqr(Vec3.atCenterOf(pos)) <= 36.0D;
        BlockHitResult targetHit = inReach ? getTargetBlockHit(player, pos) : null;
        MiningSession old = MINING.get(id);
        if (old != null && old.origin.equals(pos)) {
            if (targetHit == null) return true; // Keep vanilla from breaking a stale local prediction.
            old.lastHeartbeatTick = player.level().getServer().getTickCount();
            return true;
        }
        if (old != null && targetHit == null) {
            player.connection.send(new ClientboundBlockUpdatePacket(
                    old.origin, old.level.getBlockState(old.origin)));
            return true;
        }
        if (targetHit == null) return false;
        if (old != null) {
            MINING.remove(id);
            clearMiningProgress(player, old);
        }
        if (!isEnabled(player) || !isUnlocked(player) || player.isCreative() || player.isSpectator()
                || player.isShiftKeyDown() || !isValidTool(player.getMainHandItem())
                || !BlockBreakingToolDurability.hasDurabilityForAnotherBlock(player.getMainHandItem())) return false;
        ServerLevel level = player.level();
        ItemStack tool = player.getMainHandItem();
        BlockState center = level.getBlockState(pos);
        if (!isBreakCompatible(center, tool) || !player.hasCorrectToolForDrops(center)
                || center.getDestroyProgress(player, level, pos) <= 0.0F) return false;
        Direction face = targetHit.getDirection();
        List<BlockPos> area = BroadworkArea.collect(pos, player.getYRot(), player.getXRot(), orientationMode(player), face);
        List<BlockPos> cells = collectMiningCells(level, player, pos, area, face, tool);
        if (cells.isEmpty()) return false;
        MINING.put(id, new MiningSession(level, pos, tool, face, area, cells));
        return true;
    }

    private static void handleMiningHold(ServerPlayer player, BroadworkMiningHoldPayload payload) {
        if (player == null || payload == null) return;
        if (!payload.held()) {
            releaseMining(player, payload.pos());
            return;
        }
        if (!isEnabled(player) || !isUnlocked(player) || player.isCreative() || player.isSpectator()
                || player.isShiftKeyDown() || !isValidTool(player.getMainHandItem())
                || !BlockBreakingToolDurability.hasDurabilityForAnotherBlock(player.getMainHandItem())
                || player.getEyePosition().distanceToSqr(Vec3.atCenterOf(payload.pos())) > 36.0D) return;
        BlockHitResult hit = getTargetBlockHit(player, payload.pos());
        if (hit == null) return;
        MiningSession current = MINING.get(player.getUUID());
        if (current == null || !current.origin.equals(payload.pos())) {
            handleMiningAction(player, payload.pos(), ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK,
                    hit.getDirection());
            current = MINING.get(player.getUUID());
        }
        if (current != null && current.origin.equals(payload.pos())) {
            current.lastHeartbeatTick = player.level().getServer().getTickCount();
        }
    }

    private static void releaseMining(ServerPlayer player, BlockPos expectedOrigin) {
        MiningSession current = MINING.get(player.getUUID());
        if (current == null || (expectedOrigin != null && !current.origin.equals(expectedOrigin))) return;
        MINING.remove(player.getUUID());
        clearMiningProgress(player, current);
    }

    private static List<BlockPos> collectMiningCells(ServerLevel level, ServerPlayer player, BlockPos origin,
                                                      List<BlockPos> area, Direction face, ItemStack tool) {
        boolean horizontal = BroadworkArea.isHorizontal(player.getYRot(), player.getXRot(), orientationMode(player), face);
        return area.stream().filter(pos -> {
            if (!level.hasChunkAt(pos)) return false;
            BlockState state = level.getBlockState(pos);
            return !state.isAir() && isBreakCompatible(state, tool) && player.hasCorrectToolForDrops(state)
                    && state.getDestroyProgress(player, level, pos) > 0.0F
                    && BroadworkVisibility.isVisibleForPlane(level, player, origin, pos, area, horizontal, face);
        }).toList();
    }

    private static void processMining(ServerPlayer player) {
        MiningSession session = MINING.get(player.getUUID());
        if (session == null) return;
        if (session.level.getServer().getTickCount() - session.lastHeartbeatTick > 3L) {
            MINING.remove(player.getUUID());
            clearMiningProgress(player, session);
            return;
        }
        if (!player.isAlive() || player.level() != session.level || !isEnabled(player) || !isUnlocked(player)
                || player.isCreative() || player.isSpectator() || player.isShiftKeyDown()
                || !BlockBreakingToolDurability.isActiveMainHandTool(player, session.tool)
                || !BlockBreakingToolDurability.hasDurabilityForAnotherBlock(player.getMainHandItem())) {
            MINING.remove(player.getUUID()); clearMiningProgress(player, session); return;
        }
        BlockHitResult targetHit = getTargetBlockHit(player, session.origin);
        if (targetHit == null) {
            MINING.remove(player.getUUID());
            clearMiningProgress(player, session);
            return;
        }
        Direction face = targetHit.getDirection();
        List<BlockPos> area = BroadworkArea.collect(session.origin, player.getYRot(), player.getXRot(), orientationMode(player), face);
        List<BlockPos> cells = collectMiningCells(session.level, player, session.origin, area, face, session.tool);
        if (!area.equals(session.area) || !cells.equals(session.cells) || face != session.hitFace) {
            clearMiningProgress(player, session);
            session.area = List.copyOf(area); session.cells = List.copyOf(cells);
            session.hitFace = face; session.progress = 0.0F;
        }
        if (session.cells.isEmpty()) return;
        float combined = combinedProgress(player, session.level, session.cells);
        if (combined <= 0.0F || !Float.isFinite(combined)) return;
        session.progress = Math.min(1.0F, session.progress + combined);
        int stage = Math.min(9, (int)(session.progress * 10.0F));
        for (BlockPos cell : session.cells) session.level.destroyBlockProgress(player.getId(), cell, stage);
        if (session.progress >= 1.0F) finishMining(player, session);
    }

    private static float combinedProgress(ServerPlayer player, ServerLevel level, List<BlockPos> cells) {
        double totalTime = 0.0D;
        for (BlockPos pos : cells) {
            float value = level.getBlockState(pos).getDestroyProgress(player, level, pos);
            if (value > 0.0F) totalTime += 1.0D / value;
        }
        return totalTime <= 0.0D ? 0.0F : (float)(1.0D / totalTime);
    }

    private static void finishMining(ServerPlayer player, MiningSession session) {
        MINING.remove(player.getUUID(), session); clearMiningProgress(player, session);
        int broken = 0;
        for (BlockPos pos : session.cells) {
            if (!BlockBreakingToolDurability.canContinueChain(player, session.tool)) break;
            BlockState state = session.level.getBlockState(pos);
            if (state.isAir() || state.getDestroyProgress(player, session.level, pos) <= 0.0F
                    || !isBreakCompatible(state, player.getMainHandItem()) || !player.hasCorrectToolForDrops(state)) continue;
            BlockEntity entity = session.level.getBlockEntity(pos);
            List<ItemStack> drops = Block.getDrops(state, session.level, pos, entity, player, session.tool.copy());
            if (!session.level.destroyBlock(pos, false)) continue;
            spawnDrops(session.level, session.origin, drops);
            state.spawnAfterBreak(session.level, pos, session.tool.copy(), true);
            broken++;
            if (!BlockBreakingToolDurability.damageAfterBlock(session.level, player, session.tool, 1)) break;
        }
        BlockBreakingToolDurability.finishJob(player);
        player.sendSystemMessage(Component.literal("Broadwork: " + broken + "/9 blocks"), true);
    }

    private static void clearMining(ServerPlayer player) {
        if (player == null) return;
        MiningSession session = MINING.remove(player.getUUID());
        if (session != null) clearMiningProgress(player, session);
    }

    private static void clearMiningProgress(ServerPlayer player, MiningSession session) {
        if (player == null || session == null) return;
        for (BlockPos pos : session.cells) session.level.destroyBlockProgress(player.getId(), pos, -1);
    }

    public static boolean startMiningForGameTest(ServerPlayer player, BlockPos pos, Direction face) {
        return handleMiningAction(player, pos, ServerboundPlayerActionPacket.Action.START_DESTROY_BLOCK, face);
    }
    public static void tickMiningForGameTest(ServerPlayer player) {
        MiningSession session = player == null ? null : MINING.get(player.getUUID());
        if (session != null) session.lastHeartbeatTick = player.level().getServer().getTickCount();
        processMining(player);
    }
    public static int miningCellCountForGameTest(ServerPlayer player) {
        MiningSession session = player == null ? null : MINING.get(player.getUUID());
        return session == null ? 0 : session.cells.size();
    }
    public static float miningCombinedProgressForGameTest(ServerPlayer player) {
        MiningSession session = player == null ? null : MINING.get(player.getUUID());
        return session == null ? 0.0F : combinedProgress(player, session.level, session.cells);
    }
    public static float miningAccumulatedProgressForGameTest(ServerPlayer player) {
        MiningSession session = player == null ? null : MINING.get(player.getUUID());
        return session == null ? 0.0F : session.progress;
    }
    public static void releaseMiningForGameTest(ServerPlayer player) { if (player != null) releaseMining(player, null); }
    public static void handleMiningHoldForGameTest(ServerPlayer player, boolean held, BlockPos pos) {
        handleMiningHold(player, new BroadworkMiningHoldPayload(held, pos));
    }
    public static Direction targetFaceForGameTest(ServerPlayer player, BlockPos target) {
        BlockHitResult hit = getTargetBlockHit(player, target);
        return hit == null ? null : hit.getDirection();
    }
    public static boolean shouldCycleOrientation(boolean leftControlDown, boolean rightControlDown) {
        return leftControlDown || rightControlDown;
    }
    public static boolean hasMiningSessionForGameTest(ServerPlayer player) { return player != null && MINING.containsKey(player.getUUID()); }
    public static float combinedProgressForGameTest(float... values) {
        double totalTime = 0.0D;
        for (float value : values) if (value > 0.0F) totalTime += 1.0D / value;
        return totalTime <= 0.0D ? 0.0F : (float)(1.0D / totalTime);
    }

    public static void setEnabledForGameTest(ServerPlayer player, boolean enabled) {
        ENABLED.put(player.getUUID(), enabled && isUnlocked(player));
    }

    public static boolean isEnabledForGameTest(ServerPlayer player) {
        return isEnabled(player);
    }

    public static void setOrientationModeForGameTest(ServerPlayer player, BroadworkOrientationMode mode) {
        ORIENTATION.put(player.getUUID(), mode == null ? BroadworkOrientationMode.AUTO : mode);
    }

    public static BroadworkOrientationMode orientationModeForGameTest(ServerPlayer player) {
        return orientationMode(player);
    }

    public static void cycleOrientationForGameTest(ServerPlayer player) {
        cycleOrientation(player, false);
    }

    public static int visibleSampleCountForGameTest(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return BroadworkVisibility.visibleSampleCount(level, player, pos);
    }

    public static List<BlockPos> collectAreaForGameTest(BlockPos origin, float yaw, float pitch,
                                                         BroadworkOrientationMode mode, Direction face) {
        return BroadworkArea.collect(origin, yaw, pitch, mode, face);
    }

    public static List<BlockPos> collectAreaForGameTest(BlockPos origin, float yaw, float pitch) {
        return BroadworkArea.collect(origin, yaw, pitch);
    }

    public static boolean isValidToolForGameTest(ItemStack tool) {
        return isValidTool(tool);
    }

    public static boolean isBreakCompatibleForGameTest(BlockState state, ItemStack tool) {
        return isBreakCompatible(state, tool);
    }

    public static void processJobForGameTest(ServerPlayer player) {
        processJob(player);
    }

    public static boolean hasActiveJobForGameTest(ServerPlayer player) {
        return JOBS.containsKey(player.getUUID());
    }

    public static int getProcessedBlocksForGameTest(ServerPlayer player) {
        BreakJob job = JOBS.get(player.getUUID());
        return job == null ? 0 : job.processed;
    }

    public static int processRightClickForGameTest(ServerPlayer player, BlockPos origin,
                                                    float yaw, float pitch,
                                                    net.minecraft.core.Direction face) {
        return processRightClick(player.level(), player, InteractionHand.MAIN_HAND,
                origin, yaw, pitch, face);
    }

    public static void clearForGameTest(ServerPlayer player) {
        ENABLED.remove(player.getUUID());
        ORIENTATION.remove(player.getUUID());
        PENDING.remove(player.getUUID());
        JOBS.remove(player.getUUID());
        clearMining(player);
    }
}
