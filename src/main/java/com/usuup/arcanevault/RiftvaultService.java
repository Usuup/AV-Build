package com.usuup.arcanevault;

import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;

/** Server-authoritative Riftvault unlock progression and persistent personal storage. */
public final class RiftvaultService {
    private static final String NODE_PREFIX = "talent_tree/skill/utility/riftvault_";

    // New key isolates clean Riftvault storage from any earlier migrated A11 attachment.
    public static final AttachmentType<RiftvaultPlayerData> PLAYER_DATA = AttachmentRegistry.create(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "riftvault_storage"),
            builder -> builder.initializer(RiftvaultPlayerData::empty)
                    .persistent(RiftvaultPlayerData.CODEC)
                    .copyOnDeath());

    private RiftvaultService() {}

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(RiftvaultUnlockPayload.TYPE, RiftvaultUnlockPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(RiftvaultOpenPayload.TYPE, RiftvaultOpenPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(RiftvaultMenuDataPayload.TYPE, RiftvaultMenuDataPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(RiftvaultUnlockPayload.TYPE,
                (payload, context) -> unlock(context.player(), payload.requestedLevel()));
        ServerPlayNetworking.registerGlobalReceiver(RiftvaultOpenPayload.TYPE,
                (payload, context) -> open(context.player()));
    }

    private static Identifier nodeId(int level) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, NODE_PREFIX + level);
    }

    public static int getLevel(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return 0;
        int level = 0;
        for (int next = 1; next <= 7; next++) {
            AdvancementHolder holder = player.level().getServer().getAdvancements().get(nodeId(next));
            if (holder == null || !player.getAdvancements().getOrStartProgress(holder).isDone()) break;
            level = next;
        }
        return level;
    }

    public static int capacityForLevel(int level) {
        return Math.max(0, Math.min(7, level)) * 9;
    }

    public static int getCapacity(ServerPlayer player) { return capacityForLevel(getLevel(player)); }

    public static RiftvaultPlayerData getData(ServerPlayer player) {
        return player.getAttachedOrElse(PLAYER_DATA, RiftvaultPlayerData.empty());
    }

    public static int getUsedSlots(ServerPlayer player) {
        return (int) getData(player).slots().stream().filter(stack -> !stack.isEmpty()).count();
    }

    public static void onJoin(ServerPlayer player) {
        if (player != null && !player.isRemoved()) ensureCapacity(player);
    }

    private static void ensureCapacity(ServerPlayer player) {
        RiftvaultPlayerData current = getData(player);
        RiftvaultPlayerData resized = current.withCapacity(getCapacity(player));
        if (!resized.equals(current)) player.setAttached(PLAYER_DATA, resized);
    }


    public static void open(ServerPlayer player) {
        if (player == null || player.isRemoved()) return;
        int capacity = getCapacity(player);
        if (capacity <= 0) {
            player.sendSystemMessage(Component.literal("Riftvault terkunci. Buka node Riftvault I di Talent Tree terlebih dahulu."), true);
            return;
        }
        if (!ServerPlayNetworking.canSend(player, RiftvaultMenuDataPayload.TYPE)) return;
        ServerPlayNetworking.send(player, new RiftvaultMenuDataPayload(capacity));
        player.openMenu(new SimpleMenuProvider(
                (containerId, inventory, owner) -> new RiftvaultMenu(containerId, inventory, player),
                Component.literal("Riftvault")));
    }

    public static boolean unlock(ServerPlayer player, int requestedLevel) {
        if (player == null || player.isRemoved()) return false;
        int current = getLevel(player), next = current + 1;
        if (requestedLevel != next || next > 7) {
            player.sendSystemMessage(Component.literal(next > 7
                    ? "Riftvault sudah mencapai Level VII."
                    : "Riftvault: buka node sebelumnya terlebih dahulu."), true);
            return false;
        }
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(nodeId(next));
        if (holder == null) {
            player.sendSystemMessage(Component.literal("Riftvault: node Talent tidak ditemukan."), true);
            return false;
        }
        player.getAdvancements().award(holder, "unlock");
        ensureCapacity(player);
        TalentProgressSyncService.syncPlayer(player);
        player.sendSystemMessage(Component.literal("Riftvault Level " + next + " terbuka — "
                + capacityForLevel(next) + " slot (" + next + " × 9)."), true);
        return true;
    }
}
