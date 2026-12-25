package com.usuup.arcanevault;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import java.util.ArrayList;
import java.util.List;

/** Server-owned persistent Riftvault data and one-time Hoardhold reserve migration. */
public final class RiftvaultService {
    public static final AttachmentType<RiftvaultPlayerData> PLAYER_DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "riftvault_player_data"),
            builder -> builder.initializer(RiftvaultPlayerData::empty)
                    .persistent(RiftvaultPlayerData.CODEC)
                    .copyOnDeath());

    private RiftvaultService() {}

    public static int capacityForLevel(int level) {
        return Math.max(0, Math.min(7, level)) * 9;
    }

    public static RiftvaultPlayerData getData(ServerPlayer player) {
        return player.getAttachedOrElse(PLAYER_DATA, RiftvaultPlayerData.empty());
    }

    public static int getUsedSlots(ServerPlayer player) {
        return (int) getData(player).slots().stream().filter(stack -> !stack.isEmpty()).count();
    }

    /** Attachment persistence covers logout, restart and death; join performs only legacy migration. */
    public static void onJoin(ServerPlayer player) {
        if (player == null || player.isRemoved()) return;
        HoardholdPlayerData legacy = HoardholdService.getData(player);
        RiftvaultPlayerData current = getData(player);
        if (!legacy.drawers().isEmpty() && current.itemCount() == 0) {
            player.setAttached(PLAYER_DATA, RiftvaultPlayerData.migrate(legacy.drawers(), legacy.level()));
            player.setAttached(HoardholdService.PLAYER_DATA,
                    new HoardholdPlayerData(legacy.level(), legacy.processedBlocks(), List.of()));
        } else if (current.slots().size() < capacityForLevel(legacy.level())) {
            ArrayList<ItemStack> expanded = new ArrayList<>(current.slots());
            while (expanded.size() < capacityForLevel(legacy.level())) expanded.add(ItemStack.EMPTY);
            player.setAttached(PLAYER_DATA, new RiftvaultPlayerData(expanded));
        }
    }

    static RiftvaultPlayerData migrateForGameTest(List<HoardholdPlayerData.Drawer> drawers, int level) {
        return RiftvaultPlayerData.migrate(drawers, level);
    }
}