package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

import java.util.ArrayList;
import java.util.List;

/** Death recovery for Dungeon players, exposed through one personal-storage chest at the permanent spawn core. */
public final class DungeonRecoveryService {
    private static final ThreadLocal<ServerLevel> GAME_TEST_LEVEL = new ThreadLocal<>();

    private DungeonRecoveryService() { }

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
        if (!isRecoveryLevel(level)) return null;
        DungeonRecoverySavedData saved = DungeonRecoverySavedData.get(level);
        BlockPos existing = saved.getChestPosition();
        if (existing != null && level.getBlockState(existing).is(Blocks.CHEST)) return existing;
        if (!saved.hasAnyRecoveryItems()) return null;
        if (!DungeonSavedData.get(level).isSpawnRoomInitialized() && !DungeonGenerator.ensureStaticSpawnRoom(level)) return null;

        if (existing != null && canPlaceChest(level, existing)) {
            level.setBlock(existing, Blocks.CHEST.defaultBlockState(), 3);
            if (level.getBlockState(existing).is(Blocks.CHEST)) {
                saved.setChestPosition(existing);
                return existing;
            }
        }

        BlockPos candidate = findChestPosition(level);
        if (candidate == null) return null;
        level.setBlock(candidate, Blocks.CHEST.defaultBlockState(), 3);
        if (!level.getBlockState(candidate).is(Blocks.CHEST)) return null;
        saved.setChestPosition(candidate);
        return candidate;
    }

    private static BlockPos findChestPosition(ServerLevel level) {
        for (int radius = 3; radius <= 13; radius++) {
            for (int x = -radius; x <= radius; x++) {
                for (int z = -radius; z <= radius; z++) {
                    if (Math.max(Math.abs(x), Math.abs(z)) != radius) continue;
                    BlockPos candidate = DungeonGenerator.GRID_ORIGIN.offset(x, 1, z);
                    if (canPlaceChest(level, candidate)) return candidate;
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
        return pos.equals(saved) && level.getBlockState(pos).is(Blocks.CHEST);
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
