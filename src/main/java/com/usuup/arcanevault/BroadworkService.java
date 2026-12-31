package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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

/** Server-authoritative 9x9 block breaking and vanilla tool interaction. */
public final class BroadworkService {
    public static final int MAX_BLOCKS_PER_TICK = 81;
    public static final int MAX_BLOCKS_PER_ACTION = 81;

    private static final Map<UUID, BroadworkOrientationMode> ORIENTATION = new HashMap<>();
    private static final Map<UUID, Boolean> ENABLED = new HashMap<>();
    private static final Map<UUID, PendingBreak> PENDING = new HashMap<>();
    private static final Map<UUID, BreakJob> JOBS = new HashMap<>();
    private static boolean registered;

    private record PendingBreak(BlockPos origin, ItemStack tool, List<BlockPos> area,
                                 Direction hitFace, boolean horizontal) {}
    private static final class BreakJob {
        final ServerLevel level;
        final BlockPos origin;
        final ItemStack tool;
        final ArrayDeque<BlockPos> queue;
        final Direction hitFace;
        final boolean horizontal;
        final List<BlockPos> area;
        int processed = 1; // The vanilla-triggered center block already broke.

        BreakJob(ServerLevel level, BlockPos origin, ItemStack tool, List<BlockPos> area,
                 Direction hitFace, boolean horizontal) {
            this.level = level;
            this.origin = origin.immutable();
            this.tool = tool;
            this.hitFace = hitFace;
            this.horizontal = horizontal;
            this.area = List.copyOf(area);
            this.queue = new ArrayDeque<>();
            for (BlockPos pos : area) if (!pos.equals(origin)) queue.addLast(pos.immutable());
        }
    }

    private BroadworkService() {}

    public static void register() {
        if (registered) return;
        registered = true;
        PayloadTypeRegistry.clientboundPlay().register(BroadworkStatePayload.TYPE, BroadworkStatePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BroadworkTogglePayload.TYPE, BroadworkTogglePayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(BroadworkModeCyclePayload.TYPE, BroadworkModeCyclePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(BroadworkTogglePayload.TYPE,
                (payload, context) -> toggle(context.player()));
        ServerPlayNetworking.registerGlobalReceiver(BroadworkModeCyclePayload.TYPE,
                (payload, context) -> cycleOrientation(context.player(), true));
        PlayerBlockBreakEvents.BEFORE.register(BroadworkService::beforeBreak);
        UseBlockCallback.EVENT.register(BroadworkService::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(BroadworkService::tick);
    }

    public static void onJoin(ServerPlayer player) {
        UUID id = player.getUUID();
        ORIENTATION.put(id, BroadworkOrientationMode.AUTO);
        ENABLED.put(id, false);
        PENDING.remove(id);
        JOBS.remove(id);
        syncState(player);
    }

    public static void onRespawn(ServerPlayer player) {
        ORIENTATION.putIfAbsent(player.getUUID(), BroadworkOrientationMode.AUTO);
        ENABLED.putIfAbsent(player.getUUID(), false);
        syncState(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player == null) return;
        UUID id = player.getUUID();
        ORIENTATION.remove(id);
        ENABLED.remove(id);
        PENDING.remove(id);
        JOBS.remove(id);
    }

    public static boolean isEnabled(ServerPlayer player) {
        return isUnlocked(player) && ENABLED.getOrDefault(player.getUUID(), false);
    }

    public static boolean isUnlocked(ServerPlayer player) {
        return player != null && CombatEnchantmentLevels.getArmorLevel(player, CombatEnchantmentKeys.BROADWORK) > 0;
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
        boolean horizontal = BroadworkArea.isHorizontal(player.getYRot(), player.getXRot(),
                orientationMode(serverPlayer), hitFace);
        PENDING.put(id, new PendingBreak(pos.immutable(), tool, area, hitFace, horizontal));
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

        BreakJob job = new BreakJob(player.level(), pos, pending.tool(), pending.area(), pending.hitFace(), pending.horizontal());
        if (!job.queue.isEmpty()) {
            JOBS.put(id, job);
            player.sendSystemMessage(Component.literal("Broadwork: 9x9 queued"), true);
        }
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) processJob(player);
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
            if (!BroadworkVisibility.isVisibleForPlane(job.level, player, job.origin, pos,
                    job.area, job.horizontal, job.hitFace)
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
            finishJob(player, job, "Broadwork complete: " + job.processed + "/81");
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
            player.sendSystemMessage(Component.literal("Broadwork: " + changed + "/81 blocks"), true);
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
                ItemEntity entity = new ItemEntity(level, at.x, at.y, at.z, split);
                GroundItemClumpService.markDistinctDrop(entity);
                level.addFreshEntity(entity);
            }
        }
    }

    private static BroadworkOrientationMode orientationMode(ServerPlayer player) {
        return player == null ? BroadworkOrientationMode.AUTO
                : ORIENTATION.getOrDefault(player.getUUID(), BroadworkOrientationMode.AUTO);
    }

    public static BroadworkOrientationMode orientationModeForMining(ServerPlayer player) {
        return orientationMode(player);
    }

    private static void cycleOrientation(ServerPlayer player, boolean sendFeedback) {
        if (player == null) return;
        if (!isUnlocked(player)) {
            ORIENTATION.put(player.getUUID(), BroadworkOrientationMode.AUTO);
            if (sendFeedback) {
                player.sendSystemMessage(Component.literal("Broadwork requires the Broadwork enchantment."), true);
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


    public static Direction targetFaceForGameTest(ServerPlayer player, BlockPos target) {
        BlockHitResult hit = getTargetBlockHit(player, target);
        return hit == null ? null : hit.getDirection();
    }
    public static boolean shouldCycleOrientation(boolean leftControlDown, boolean rightControlDown) {
        return leftControlDown || rightControlDown;
    }
    public static float combinedProgressForGameTest(float... values) {
        return BroadworkMiningScaling.combinedProgressForGameTest(values);
    }

    public static void prepareBreakForGameTest(ServerPlayer player, BlockPos origin, Direction face) {
        ItemStack tool = player.getMainHandItem();
        List<BlockPos> area = BroadworkArea.collect(origin, player.getYRot(), player.getXRot(),
                orientationMode(player), face);
        boolean horizontal = BroadworkArea.isHorizontal(player.getYRot(), player.getXRot(),
                orientationMode(player), face);
        PENDING.put(player.getUUID(), new PendingBreak(origin.immutable(), tool, area, face, horizontal));
    }

    public static void setEnabledForGameTest(ServerPlayer player, boolean enabled) {
        if (player == null) return;
        ItemStack armor = player.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.CHEST);
        if (armor.isEmpty() && enabled) armor = new ItemStack(net.minecraft.world.item.Items.NETHERITE_CHESTPLATE);
        if (armor.isEmpty()) return;
        var enchantment = player.level().registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                .getOrThrow(CombatEnchantmentKeys.BROADWORK);
        net.minecraft.world.item.enchantment.ItemEnchantments.Mutable mutable =
                new net.minecraft.world.item.enchantment.ItemEnchantments.Mutable(
                        armor.getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY));
        mutable.set(enchantment, enabled ? 1 : 0);
        armor.set(net.minecraft.core.component.DataComponents.ENCHANTMENTS, mutable.toImmutable());
        player.setItemSlot(net.minecraft.world.entity.EquipmentSlot.CHEST, armor);
        ENABLED.put(player.getUUID(), enabled && isUnlocked(player));
    }

    public static boolean isEnabledForGameTest(ServerPlayer player) {
        return isEnabled(player);
    }

    private static void toggle(ServerPlayer player) {
        if (player == null) return;
        if (!isUnlocked(player)) {
            ENABLED.put(player.getUUID(), false);
            player.sendSystemMessage(Component.literal("Broadwork requires the Broadwork enchantment."), true);
            syncState(player);
            return;
        }
        boolean enabled = !ENABLED.getOrDefault(player.getUUID(), false);
        ENABLED.put(player.getUUID(), enabled);
        if (!enabled) {
            BreakJob job = JOBS.remove(player.getUUID());
            if (job != null) finishJob(player, job, "Broadwork disabled");
        }
        player.sendSystemMessage(Component.literal(enabled ? "Broadwork enabled" : "Broadwork disabled"), true);
        syncState(player);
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
        ORIENTATION.remove(player.getUUID());
        PENDING.remove(player.getUUID());
        JOBS.remove(player.getUUID());
    }
}
