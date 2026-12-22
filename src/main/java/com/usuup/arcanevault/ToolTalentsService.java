package com.usuup.arcanevault;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.tags.ItemTags;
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
import net.minecraft.world.phys.Vec3;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative early-game tool talents. Jobs are isolated by player UUID;
 * each player receives a bounded amount of queued work per server tick.
 */
public final class ToolTalentsService {
    private static final int BLOCKS_PER_PLAYER_PER_TICK = 32;
        private static final int HARVEST_VERTICAL_TOLERANCE = 8;
    private static final Map<UUID, Job> JOBS = new LinkedHashMap<>();

    private static final Identifier TIMBER = id("talent_tree/skill/utility/timber");
    private static final Identifier HARVESTER = id("talent_tree/skill/utility/harvester");
    private static final Identifier VEINMINER = id("talent_tree/skill/utility/veinminer");

    private enum Mode { TIMBER, VEINMINER, HARVESTER }
    private record Target(BlockPos pos, BlockState expected) {}

    private static final class Job {
        final ServerLevel level;
        final UUID playerId;
        final BlockPos origin;
        final ItemStack tool;
        final ItemStack lootTool;
        final Mode mode;
        final ArrayDeque<Target> queue;

        Job(ServerPlayer player, ServerLevel level, BlockPos origin, ItemStack tool,
            Mode mode, List<Target> targets) {
            this.level = level;
            this.playerId = player.getUUID();
            this.origin = origin.immutable();
            this.tool = tool;
            this.lootTool = tool.copy();
            this.mode = mode;
            this.queue = new ArrayDeque<>(targets);
        }
    }

    private ToolTalentsService() {}

    public static void register() {
        PlayerBlockBreakEvents.AFTER.register(ToolTalentsService::afterPlayerBreak);
        UseBlockCallback.EVENT.register(ToolTalentsService::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(ToolTalentsService::tick);
    }

    public static void onJoin(ServerPlayer player) {
        unlockTalentsFromInventory(player);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player != null) JOBS.remove(player.getUUID());
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path);
    }

    static void unlockTalentsFromInventory(ServerPlayer player) {
        boolean axe = false, hoe = false, pickaxe = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.isEmpty()) continue;
            if (isAxe(stack)) axe = true;
            if (isHoe(stack)) hoe = true;
            if (isPickaxe(stack)) pickaxe = true;
            if (axe && hoe && pickaxe) break;
        }
        if (axe) award(player, TIMBER, "unlock");
        if (hoe) award(player, HARVESTER, "unlock");
        if (pickaxe) award(player, VEINMINER, "unlock");
    }

    private static void award(ServerPlayer player, Identifier id, String criterion) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
        if (holder != null && !player.getAdvancements().getOrStartProgress(holder).isDone()) {
            player.getAdvancements().award(holder, criterion);
        }
    }

    private static void afterPlayerBreak(Level level, Player player, BlockPos pos,
                                         BlockState state, BlockEntity blockEntity) {
        if (!(level instanceof ServerLevel serverLevel)
                || !(player instanceof ServerPlayer serverPlayer)
                || player.isCreative() || player.isSpectator()
                || !player.isShiftKeyDown()) return;

        ItemStack tool = player.getMainHandItem();
        Mode mode;
        if (isTreeLog(state) && isAxe(tool)
                && isUnlocked(serverPlayer, TIMBER)) {
            if (PlayerPlacedTreeData.get(serverLevel).remove(pos)) return;
            mode = Mode.TIMBER;
        } else if (isOre(state) && isPickaxe(tool)
                && player.hasCorrectToolForDrops(state)
                && isUnlocked(serverPlayer, VEINMINER)) {
            mode = Mode.VEINMINER;
        } else {
            return;
        }

        List<Target> targets = mode == Mode.TIMBER
                ? scanTree(serverLevel, pos)
                : scanOre(serverLevel, pos, state.getBlock());
        if (targets.isEmpty()) return;
        replaceJob(serverPlayer, serverLevel, pos, tool, mode, targets);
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

        List<Target> targets = scanCrops(serverLevel, origin);
        if (targets.isEmpty()) return InteractionResult.PASS;
        replaceJob(serverPlayer, serverLevel, origin, player.getMainHandItem(), Mode.HARVESTER, targets);
        serverLevel.playSound(null, origin, SoundEvents.CROP_BREAK, SoundSource.PLAYERS, 0.65F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    private static boolean isUnlocked(ServerPlayer player, Identifier id) {
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(id);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    private static void replaceJob(ServerPlayer player, ServerLevel level, BlockPos origin,
                                   ItemStack tool, Mode mode, List<Target> targets) {
        JOBS.put(player.getUUID(), new Job(player, level, origin, tool, mode, targets));
    }

    private static List<Target> scanOre(ServerLevel level, BlockPos origin, Block ore) {
        ArrayList<Target> result = new ArrayList<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        frontier.add(origin.immutable());
        visited.add(origin.asLong());
        while (!frontier.isEmpty()) {
            BlockPos current = frontier.removeFirst();
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++)
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos next = current.offset(dx, dy, dz);
                    if (!level.hasChunkAt(next) || !visited.add(next.asLong())) continue;
                    BlockState candidate = level.getBlockState(next);
                    if (candidate.is(ore)) {
                        result.add(new Target(next.immutable(), candidate));
                        frontier.addLast(next.immutable());
                    }
                }
        }
        return result;
    }

    private static List<Target> scanTree(ServerLevel level, BlockPos origin) {
        PlayerPlacedTreeData protectedData = PlayerPlacedTreeData.get(level);
        ArrayList<Target> result = new ArrayList<>();
        ArrayDeque<BlockPos> logs = new ArrayDeque<>();
        LongOpenHashSet seenLogs = new LongOpenHashSet();
        ArrayDeque<BlockPos> leaves = new ArrayDeque<>();
        LongOpenHashSet seenLeaves = new LongOpenHashSet();
        logs.add(origin.immutable());
        seenLogs.add(origin.asLong());

        // Trunk connectivity is independent: foliage is never allowed to bridge trunks.
        while (!logs.isEmpty()) {
            BlockPos current = logs.removeFirst();
            for (int dx=-1; dx<=1; dx++) for (int dy=-1; dy<=1; dy++) for (int dz=-1; dz<=1; dz++) {
                if (dx==0 && dy==0 && dz==0) continue;
                BlockPos next = current.offset(dx,dy,dz);
                if (!level.hasChunkAt(next) || protectedData.contains(next)) continue;
                BlockState candidate = level.getBlockState(next);
                if (isTreeLog(candidate)) {
                    if (seenLogs.add(next.asLong())) {
                        result.add(new Target(next.immutable(), candidate));
                        logs.addLast(next.immutable());
                    }
                } else if (isTreeFoliage(candidate) && seenLeaves.add(next.asLong())) {
                    leaves.addLast(next.immutable());
                }
            }
        }

        // Foliage gets its own network and cannot enqueue trunk blocks.
        while (!leaves.isEmpty()) {
            BlockPos current = leaves.removeFirst();
            result.add(new Target(current.immutable(), level.getBlockState(current)));
            for (int dx=-1; dx<=1; dx++) for (int dy=-1; dy<=1; dy++) for (int dz=-1; dz<=1; dz++) {
                if (dx==0 && dy==0 && dz==0) continue;
                BlockPos next=current.offset(dx,dy,dz);
                if (!level.hasChunkAt(next) || protectedData.contains(next) || !seenLeaves.add(next.asLong())) continue;
                if (isTreeFoliage(level.getBlockState(next))) leaves.addLast(next.immutable());
            }
        }
        return result;
    }

    private static List<Target> scanCrops(ServerLevel level, BlockPos origin) {
        ArrayList<Target> result = new ArrayList<>();
        ArrayDeque<BlockPos> frontier = new ArrayDeque<>();
        LongOpenHashSet visited = new LongOpenHashSet();
        frontier.add(origin.immutable());
        visited.add(origin.asLong());
        result.add(new Target(origin.immutable(), level.getBlockState(origin)));
        while (!frontier.isEmpty() && result.size() < 4096) {
            BlockPos current = frontier.removeFirst();
            for (int dx=-1; dx<=1; dx++) for (int dz=-1; dz<=1; dz++) {
                if (dx==0 && dz==0) continue;
                BlockPos around=current.offset(dx,0,dz);
                BlockPos found=findMaturePlant(level,around);
                if (found == null || !visited.add(found.asLong())) continue;
                result.add(new Target(found.immutable(),level.getBlockState(found)));
                frontier.addLast(found.immutable());
            }
        }
        return result;
    }

    private static BlockPos findMaturePlant(ServerLevel level, BlockPos around) {
        for (int distance=0; distance<=HARVEST_VERTICAL_TOLERANCE; distance++) {
            int[] offsets=distance==0?new int[]{0}:new int[]{-distance,distance};
            for (int dy:offsets) {
                BlockPos candidate=around.offset(0,dy,0);
                if (level.hasChunkAt(candidate) && isMaturePlant(level,candidate,level.getBlockState(candidate))) {
                    return plantBase(level,candidate,level.getBlockState(candidate));
                }
            }
        }
        return null;
    }

    private static BlockPos plantBase(ServerLevel level, BlockPos pos, BlockState state) {
        if (!isVerticalPlant(state)) return pos;
        BlockPos base=pos;
        while (level.hasChunkAt(base.below()) && level.getBlockState(base.below()).is(state.getBlock())) {
            base=base.below();
        }
        return base;
    }

    private static boolean isMaturePlant(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.getBlock() instanceof CropBlock crop) return crop.isMaxAge(state);
        if (state.getBlock() instanceof NetherWartBlock) return state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE;
        if (isVerticalPlant(state)) {
            BlockPos base=plantBase(level,pos,state);
            return level.hasChunkAt(base.above()) && level.getBlockState(base.above()).is(state.getBlock());
        }
        return false;
    }

    private static boolean isVerticalPlant(BlockState state) {
        String path=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.equals("bamboo") || path.equals("sugar_cane");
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

    private static boolean itemPathEndsWith(ItemStack stack, String suffix) {
        return !stack.isEmpty() && BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().endsWith(suffix);
    }

    private static boolean isTreeLog(BlockState state) {
        if (state.is(BlockTags.LOGS)) return true;
        String path=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.endsWith("_log") || path.endsWith("_stem") || path.endsWith("_hyphae") || path.endsWith("_wood")
                || path.equals("mangrove_roots") || path.equals("muddy_mangrove_roots");
    }

    private static boolean isTreeFoliage(BlockState state) {
        if (state.is(BlockTags.LEAVES)) return true;
        String path=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return path.endsWith("_leaves") || path.endsWith("_wart_block") || path.equals("shroomlight");
    }

    private static boolean isTreeUnit(BlockState state) {
        return isTreeLog(state) || isTreeFoliage(state);
    }

    private static boolean isOre(BlockState state) {
        String path = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        return state.is(ConventionalBlockTags.ORES) || path.endsWith("_ore") || path.equals("ancient_debris");
    }

    private static void tick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) unlockTalentsFromInventory(player);
        Iterator<Map.Entry<UUID,Job>> iterator=JOBS.entrySet().iterator();
        while (iterator.hasNext()) {
            Job job=iterator.next().getValue();
            ServerPlayer player=server.getPlayerList().getPlayer(job.playerId);
            if (player==null || player.isRemoved() || player.isDeadOrDying()
                    || player.level()!=job.level || player.getMainHandItem()!=job.tool) {
                iterator.remove();
                continue;
            }
            processJob(job,player,BLOCKS_PER_PLAYER_PER_TICK);
            if (job.queue.isEmpty()) iterator.remove();
        }
        JOBS.keySet().removeIf(id -> server.getPlayerList().getPlayer(id)==null);
    }

    private static void processJob(Job job, ServerPlayer player, int budget) {
        while (budget>0 && !job.queue.isEmpty()) {
            if (!canContinueAfterToolDamage(job.tool)) {
                job.queue.clear();
                break;
            }
            Target target=job.queue.removeFirst();
            budget--;
            BlockPos pos=target.pos();
            if (!job.level.hasChunkAt(pos)) continue;
            BlockState current=job.level.getBlockState(pos);
            if (current.isAir() || current.getBlock()!=target.expected().getBlock()) continue;
            if (job.mode==Mode.TIMBER) {
                if (!isTreeUnit(current) || PlayerPlacedTreeData.get(job.level).contains(pos)) continue;
            } else if (job.mode==Mode.VEINMINER) {
                if (!isOre(current) || current.getBlock()!=target.expected().getBlock()
                        || !player.hasCorrectToolForDrops(current)) continue;
            } else if (!isMaturePlant(job.level,pos,current)) continue;

            if (job.mode==Mode.HARVESTER) harvest(job,player,pos,current);
            else mineExtra(job,player,pos,current);
            if (!canContinueAfterToolDamage(job.tool)) {
                job.queue.clear();
                break;
            }
        }
    }

    static void processJobForGameTest(ServerPlayer player, int budget) {
        if (player == null) return;
        Job job=JOBS.get(player.getUUID());
        if (job == null) return;
        processJob(job,player,budget);
        if (job.queue.isEmpty()) JOBS.remove(player.getUUID());
    }

    private static void mineExtra(Job job, ServerPlayer player, BlockPos pos, BlockState state) {
        BlockEntity blockEntity=job.level.getBlockEntity(pos);
        List<ItemStack> drops=new ArrayList<>(Block.getDrops(state,job.level,pos,blockEntity,player,job.lootTool));
        if (!job.level.destroyBlock(pos,false)) return;
        if (job.mode==Mode.TIMBER) PlayerPlacedTreeData.get(job.level).remove(pos);
        spawnAtOrigin(job,drops);
        if (job.mode==Mode.VEINMINER) {
            // Delegates ore XP and Silk Touch suppression to the vanilla block implementation.
            state.spawnAfterBreak(job.level,pos,job.lootTool,true);
        }
        if (job.mode!=Mode.TIMBER || isTreeLog(state)) damageTool(job,player);
    }

    private static void harvest(Job job, ServerPlayer player, BlockPos pos, BlockState state) {
        if (isVerticalPlant(state)) {
            harvestVerticalPlant(job,player,pos,state);
            return;
        }
        BlockEntity blockEntity=job.level.getBlockEntity(pos);
        List<ItemStack> drops=new ArrayList<>(Block.getDrops(state,job.level,pos,blockEntity,player,job.lootTool));
        applyCropReplant(job.level,pos,state,drops);
        spawnAtOrigin(job,drops);
        damageTool(job,player);
    }

    private static void harvestVerticalPlant(Job job, ServerPlayer player, BlockPos base, BlockState state) {
        Block block=state.getBlock();
        BlockPos top=base;
        while (job.level.hasChunkAt(top.above()) && job.level.getBlockState(top.above()).is(block)) top=top.above();
        if (top.equals(base)) return;
        BlockState segmentState=job.level.getBlockState(top);
        List<ItemStack> drops=new ArrayList<>(Block.getDrops(segmentState,job.level,top,
                job.level.getBlockEntity(top),player,job.lootTool));
        if (job.level.destroyBlock(top,false)) {
            spawnAtOrigin(job,drops);
            damageTool(job,player);
            if (canContinueAfterToolDamage(job.tool) && top.getY()>base.getY()+1) {
                job.queue.addFirst(new Target(base.immutable(),job.level.getBlockState(base)));
            }
        }
    }

    private static BlockState resetAge(BlockState state) {
        if (state.getBlock() instanceof CropBlock) return state.setValue(CropBlock.AGE,0);
        if (state.getBlock() instanceof NetherWartBlock) return state.setValue(NetherWartBlock.AGE,0);
        return null;
    }

    private static Item getReplantItem(BlockState state) {
        String path=BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        Item item=switch(path) {
            case "wheat" -> Items.WHEAT_SEEDS;
            case "beetroots" -> Items.BEETROOT_SEEDS;
            case "carrots" -> Items.CARROT;
            case "potatoes" -> Items.POTATO;
            case "nether_wart" -> Items.NETHER_WART;
            default -> BuiltInRegistries.ITEM.getOptional(Identifier.withDefaultNamespace(path+"_seeds")).orElse(state.getBlock().asItem());
        };
        return item == Items.AIR ? null : item;
    }

    private static boolean consumeOne(List<ItemStack> drops, net.minecraft.world.item.Item item) {
        for (ItemStack stack:drops) if (!stack.isEmpty() && stack.is(item)) {
            stack.shrink(1);
            return true;
        }
        return false;
    }

    private static void spawnAtOrigin(Job job,List<ItemStack> drops) {
        Vec3 at=Vec3.atCenterOf(job.origin);
        for (ItemStack stack:drops) if (!stack.isEmpty()) {
            job.level.addFreshEntity(new ItemEntity(job.level,at.x,at.y,at.z,stack.copy()));
        }
    }

    private static void damageTool(Job job,ServerPlayer player) {
        if (player.isCreative() || !job.tool.isDamageableItem()) return;
        job.tool.hurtAndBreak(1,job.level,player,
                broken -> player.onEquippedItemBroken(broken,EquipmentSlot.MAINHAND));
    }

    public static int queuedJobsForGameTest() { return JOBS.size(); }
    public static int queuedBlocksForGameTest(ServerPlayer player) {
        Job job=player==null?null:JOBS.get(player.getUUID());
        return job==null?0:job.queue.size();
    }
    public static void clearJobsForGameTest() { JOBS.clear(); }
    static void clearJobForGameTest(ServerPlayer player) { if (player != null) JOBS.remove(player.getUUID()); }


    static boolean applyCropReplant(ServerLevel level, BlockPos pos, BlockState state, List<ItemStack> drops) {
        BlockState replanted=resetAge(state);
        Item seed=getReplantItem(state);
        boolean hasSeed=seed!=null && consumeOne(drops,seed);
        if (hasSeed && replanted!=null && replanted.canSurvive(level,pos)) {
            level.setBlock(pos,replanted,3);
            return true;
        }
        level.setBlock(pos,Blocks.AIR.defaultBlockState(),3);
        return false;
    }

    static void harvestForGameTest(ServerPlayer player, ServerLevel level, BlockPos pos, ItemStack tool) {
        Job job=new Job(player,level,pos,tool,Mode.HARVESTER,List.of());
        harvest(job,player,pos,level.getBlockState(pos));
    }

    static boolean canContinueAfterToolDamage(ItemStack tool) {
        return tool!=null && !tool.isEmpty()
                && (!tool.isDamageableItem() || tool.getDamageValue()<tool.getMaxDamage());
    }

    static boolean timberBlockConsumesDurabilityForGameTest(BlockState state) { return isTreeLog(state); }

    static int scanOreCountForGameTest(ServerLevel level, BlockPos origin, Block ore) {
        return scanOre(level, origin, ore).size();
    }

    static int scanTreeCountForGameTest(ServerLevel level, BlockPos origin) {
        return scanTree(level, origin).size();
    }

    static void enqueueTestJob(ServerPlayer player, ServerLevel level, BlockPos origin,
                               ItemStack tool, int targetCount) {
        ArrayList<Target> targets = new ArrayList<>();
        for (int i = 1; i <= targetCount; i++) {
            BlockPos pos = origin.offset(i, 0, 0);
            targets.add(new Target(pos, level.getBlockState(pos)));
        }
        ItemStack activeTool = player.getMainHandItem().isEmpty() ? tool : player.getMainHandItem();
        JOBS.put(player.getUUID(), new Job(player, level, origin, activeTool, Mode.VEINMINER, targets));
    }
}
