package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.phys.AABB;
import net.minecraft.ChatFormatting;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.List;

/** Death recovery for Dungeon players, exposed through one personal-storage chest at the permanent spawn core. */
public final class DungeonRecoveryService {
    private static final ThreadLocal<ServerLevel> GAME_TEST_LEVEL = new ThreadLocal<>();
    private static final String RECOVERY_LABEL_TAG = "arcanevault_recovery_chest_label";
    private static final Identifier RECOVERY_CHEST_ID = Identifier.fromNamespaceAndPath("minecraft", "waxed_oxidized_copper_chest");

    private DungeonRecoveryService() { }

    private static Block recoveryChestBlock() { return BuiltInRegistries.BLOCK.getValue(RECOVERY_CHEST_ID); }

    /** Restricts the non-Dungeon capture exception to the current GameTest server thread. */
    public static void beginGameTestCapture(ServerLevel level) {
        GAME_TEST_LEVEL.set(level);
    }

    public static void endGameTestCapture(ServerLevel level) {
        if (GAME_TEST_LEVEL.get() == level) GAME_TEST_LEVEL.remove();
    }

    private static boolean isRecoveryLevel(ServerLevel level) {
        return level != null && (DungeonDimensions.DUNGEON.equals(level.dimension()) || GAME_TEST_LEVEL.get() == level);
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
            if (world.isClientSide() || hand != InteractionHand.MAIN_HAND
                    || !(player instanceof ServerPlayer serverPlayer)
                    || !(world instanceof ServerLevel level)
                    || !isRecoveryChest(level, hitResult.getBlockPos())) return InteractionResult.PASS;
            open(serverPlayer, level);
            return InteractionResult.SUCCESS;
        });
    }

    /** Called after vanilla's Totem check confirms the player will enter the death-drop path. */
    public static boolean captureDeathInventory(ServerPlayer player, ServerLevel level) {
        if (player == null || level == null || player.level() != level
                || !isRecoveryLevel(level)
                || player.getAbilities().instabuild || player.isSpectator()
                || level.getGameRules().get(GameRules.KEEP_INVENTORY)) return false;

        Inventory inventory = player.getInventory();
        int mainInventorySlots = Math.min(36, inventory.getContainerSize());
        EquipmentSlot[] equipmentSlots = {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND
        };
        ArrayList<ItemStack> captured = new ArrayList<>();
        for (int slot = 0; slot < mainInventorySlots; slot++) {
            ItemStack stack = inventory.getItem(slot);
            if (!stack.isEmpty()) captured.add(stack.copy());
        }
        for (EquipmentSlot slot : equipmentSlots) {
            ItemStack stack = player.getItemBySlot(slot);
            if (!stack.isEmpty()) captured.add(stack.copy());
        }
        if (captured.isEmpty()) return false;

        DungeonRecoverySavedData saved = DungeonRecoverySavedData.get(level);
        saved.addRecoveryItems(player.getUUID(), captured);
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            if (!inventory.getItem(slot).isEmpty()) inventory.setItem(slot, ItemStack.EMPTY);
        }
        for (EquipmentSlot slot : equipmentSlots) player.setItemSlot(slot, ItemStack.EMPTY);
        inventory.setChanged();
        if (DungeonDimensions.DUNGEON.equals(level.dimension())) {
            level.getServer().execute(() -> ensureRecoveryChest(level));
        }
        player.sendSystemMessage(Component.literal(
                "Barangmu disimpan di Recovery Chest Dungeon. Kembali ke spawn untuk mengambilnya."));
        return true;
    }

    /** Places or repairs the access block only inside the permanent 3x3 spawn-room core. */
    public static BlockPos ensureRecoveryChest(ServerLevel level) {
        if (!isRecoveryLevel(level) || recoveryChestBlock() == Blocks.AIR) return null;
        DungeonRecoverySavedData saved = DungeonRecoverySavedData.get(level);
        BlockPos existing = saved.getChestPosition();
        if (existing != null && level.getBlockState(existing).is(recoveryChestBlock())) {
            orientChestTowardOpenArea(level, existing);
            ensureRecoveryLabel(level, existing);
            return existing;
        }
        if (!saved.hasAnyRecoveryItems()) {
            removeRecoveryLabels(level);
            return null;
        }
        if (!DungeonSavedData.get(level).isSpawnRoomInitialized() && !DungeonGenerator.ensureStaticSpawnRoom(level)) return null;
        BlockPos authoredChest = findAuthoredRecoveryChest(level);
        if (authoredChest != null) {
            saved.setChestPosition(authoredChest);
            orientChestTowardOpenArea(level, authoredChest);
            ensureRecoveryLabel(level, authoredChest);
            return authoredChest;
        }

        if (existing != null && canPlaceChest(level, existing)) {
            level.setBlock(existing, chestStateFacingOpenArea(level, existing), 3);
            if (level.getBlockState(existing).is(recoveryChestBlock())) {
                saved.setChestPosition(existing);
                orientChestTowardOpenArea(level, existing);
                ensureRecoveryLabel(level, existing);
                return existing;
            }
        }

        BlockPos candidate = findChestPosition(level);
        if (candidate == null) return null;
        level.setBlock(candidate, chestStateFacingOpenArea(level, candidate), 3);
        if (!level.getBlockState(candidate).is(recoveryChestBlock())) return null;
        saved.setChestPosition(candidate);
        orientChestTowardOpenArea(level, candidate);
        ensureRecoveryLabel(level, candidate);
        return candidate;
    }

    private static Direction preferredOpenFacing(BlockPos pos) {
        int dx = DungeonGenerator.GRID_ORIGIN.getX() - pos.getX();
        int dz = DungeonGenerator.GRID_ORIGIN.getZ() - pos.getZ();
        if (Math.abs(dx) >= Math.abs(dz)) return dx >= 0 ? Direction.EAST : Direction.WEST;
        return dz >= 0 ? Direction.SOUTH : Direction.NORTH;
    }
    private static boolean hasClearStandingSpace(ServerLevel level, BlockPos chestPos, Direction facing) {
        BlockPos feet = chestPos.relative(facing);
        return level.getBlockState(feet).isAir() && level.getBlockState(feet.above()).isAir()
                && level.getBlockState(feet.below()).isSolidRender();
    }
    private static Direction facingOpenArea(ServerLevel level, BlockPos pos) {
        Direction preferred = preferredOpenFacing(pos);
        if (hasClearStandingSpace(level, pos, preferred)) return preferred;
        int dx = DungeonGenerator.GRID_ORIGIN.getX() - pos.getX();
        int dz = DungeonGenerator.GRID_ORIGIN.getZ() - pos.getZ();
        Direction secondary = preferred.getAxis() == Direction.Axis.X
                ? (dz >= 0 ? Direction.SOUTH : Direction.NORTH)
                : (dx >= 0 ? Direction.EAST : Direction.WEST);
        if (hasClearStandingSpace(level, pos, secondary)) return secondary;
        for (Direction direction : Direction.Plane.HORIZONTAL)
            if (hasClearStandingSpace(level, pos, direction)) return direction;
        return preferred;
    }
    private static BlockState chestStateFacingOpenArea(ServerLevel level, BlockPos pos) {
        BlockState state = recoveryChestBlock().defaultBlockState();
        return state.hasProperty(ChestBlock.FACING) ? state.setValue(ChestBlock.FACING, facingOpenArea(level, pos)) : state;
    }
    private static void orientChestTowardOpenArea(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(recoveryChestBlock()) || !state.hasProperty(ChestBlock.FACING)) return;
        Direction facing = facingOpenArea(level, pos);
        if (state.getValue(ChestBlock.FACING) != facing)
            level.setBlock(pos, state.setValue(ChestBlock.FACING, facing), 3);
    }
    private static void ensureRecoveryLabel(ServerLevel level, BlockPos chestPos) {
        AABB area = new AABB(-16.0D, level.getMinY(), -16.0D, 17.0D, level.getMaxY() + 1.0D, 17.0D);
        List<Display.TextDisplay> labels = level.getEntitiesOfClass(Display.TextDisplay.class, area,
                entity -> entity.entityTags().contains(RECOVERY_LABEL_TAG));
        Display.TextDisplay label = labels.isEmpty()
                ? EntityTypes.TEXT_DISPLAY.create(level, EntitySpawnReason.EVENT) : labels.get(0);
        if (label == null) return;
        label.setText(Component.literal("Recovery Chest").withStyle(ChatFormatting.GOLD));
        label.setPos(chestPos.getX() + 0.5D, chestPos.getY() + 1.15D, chestPos.getZ() + 0.5D);
        label.setNoGravity(true);
        label.setSilent(true);
        label.setBillboardConstraints(Display.BillboardConstraints.CENTER);
        label.setLineWidth(160);
        label.setBackgroundColor(0x44000000);
        label.setFlags((byte) (Display.TextDisplay.FLAG_SHADOW | Display.TextDisplay.FLAG_SEE_THROUGH));
        label.setTextOpacity((byte) 255);
        label.addTag(RECOVERY_LABEL_TAG);
        if (labels.isEmpty()) level.addFreshEntity(label);
        for (int i = 1; i < labels.size(); i++) labels.get(i).discard();
    }
    private static void removeRecoveryLabels(ServerLevel level) {
        AABB area = new AABB(-16.0D, level.getMinY(), -16.0D, 17.0D, level.getMaxY() + 1.0D, 17.0D);
        for (Display.TextDisplay label : level.getEntitiesOfClass(Display.TextDisplay.class, area,
                entity -> entity.entityTags().contains(RECOVERY_LABEL_TAG))) label.discard();
    }
    static boolean recoveryChestBlockRegisteredForGameTest() { return recoveryChestBlock() != Blocks.AIR; }
    static Direction facingOpenAreaForGameTest(ServerLevel level, BlockPos pos) {
        return facingOpenArea(level, pos);
    }
    static boolean hasRecoveryLabelForGameTest(ServerLevel level, BlockPos pos) {
        return !level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(-16.0D, level.getMinY(), -16.0D, 17.0D, level.getMaxY() + 1.0D, 17.0D),
                entity -> entity.entityTags().contains(RECOVERY_LABEL_TAG)).isEmpty();
    }
    static int recoveryLabelCountForGameTest(ServerLevel level, BlockPos pos) {
        return level.getEntitiesOfClass(Display.TextDisplay.class, new AABB(pos).inflate(3.0D),
                entity -> entity.entityTags().contains(RECOVERY_LABEL_TAG)).size();
    }

    private static BlockPos findAuthoredRecoveryChest(ServerLevel level) {
        for (int x = -13; x <= 13; x++) for (int y = 63; y < 72; y++) for (int z = -13; z <= 13; z++) {
            BlockPos pos = new BlockPos(x, y, z);
            if (level.getBlockState(pos).is(recoveryChestBlock())) return pos;
        }
        return null;
    }

    private static BlockPos findChestPosition(ServerLevel level) {
        for (int radius = 3; radius <= 13; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    BlockPos candidate = DungeonGenerator.GRID_ORIGIN.offset(x, 1, z);
                    if (canPlaceChest(level, candidate) && hasClearStandingSpace(level, candidate, facingOpenArea(level, candidate))) return candidate;
                }
            }
        }
        return null;
    }

    private static boolean canPlaceChest(ServerLevel level, BlockPos pos) {
        return DungeonGenerator.isStaticSpawnRoomPosition(pos)
                && pos.getY() == DungeonGenerator.GRID_ORIGIN.getY() + 1
                && level.getBlockState(pos).isAir()
                && level.getBlockState(pos.below()).isSolidRender()
                && level.getBlockState(pos.above()).isAir()
                && level.getBlockEntity(pos) == null;
    }

    public static boolean isRecoveryChest(ServerLevel level, BlockPos pos) {
        if (!isRecoveryLevel(level) || pos == null) return false;
        BlockPos saved = DungeonRecoverySavedData.get(level).getChestPosition();
        return pos.equals(saved) && level.getBlockState(pos).is(recoveryChestBlock());
    }

    /** Opens this player's own stash; the shared block never exposes another UUID's contents. */
    public static boolean open(ServerPlayer player, ServerLevel level) {
        if (player == null || level == null || player.level() != level || !isRecoveryLevel(level)) return false;
        ensureRecoveryChest(level);
        List<ItemStack> stored = DungeonRecoverySavedData.get(level).getRecoveryItems(player.getUUID());
        if (stored.isEmpty()) {
            player.sendSystemMessage(Component.literal("Recovery Chest kamu masih kosong."));
            return true;
        }

        DungeonRecoveryContainer container = new DungeonRecoveryContainer(level, player.getUUID());
        int overflow = container.overflowStackCount();
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, owner) -> ChestMenu.sixRows(containerId, inventory, container),
                Component.literal("Recovery Chest")));
        if (overflow > 0) player.sendSystemMessage(Component.literal(
                "Recovery Chest menampilkan 54 stack pertama. Ambil isinya, tutup, lalu buka kembali untuk memuat sisanya."));
        return true;
    }
}
