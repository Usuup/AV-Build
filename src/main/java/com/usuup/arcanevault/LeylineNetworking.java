package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

public final class LeylineNetworking {
    private static final Map<UUID, Snapshot> LAST_SENT = new HashMap<>();
    private static final Map<UUID, java.util.List<String>> LAST_SENT_FLEX_ITEMS = new HashMap<>();

    private LeylineNetworking() {
    }

    public static void register() {
        PayloadTypeRegistry.clientboundPlay().register(
                LeylineSyncPayload.TYPE, LeylineSyncPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(
                LeylineFlexSyncPayload.TYPE, LeylineFlexSyncPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(
                LeylineReleasePayload.TYPE, LeylineReleasePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                LeylineReleasePayload.TYPE,
                (payload, context) -> AlveusRepairService.handleInputState(context.player(), payload.released())
        );
        ServerTickEvents.END_SERVER_TICK.register(LeylineNetworking::syncOnlinePlayers);
    }

    private static void syncOnlinePlayers(MinecraftServer server) {
        LeylineItemFlexData.get(server);
        java.util.List<String> supportedItemIds = LeylineItemFlexState.snapshot();
        Set<UUID> online = new HashSet<>();

        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            UUID playerId = player.getUUID();
            online.add(playerId);

            if (!supportedItemIds.equals(LAST_SENT_FLEX_ITEMS.get(playerId))) {
                ServerPlayNetworking.send(player, new LeylineFlexSyncPayload(supportedItemIds));
                LAST_SENT_FLEX_ITEMS.put(playerId, supportedItemIds);
            }

            int countedStacks = LeylineEnchantment.countEligibleStacks(player);
            boolean visible = countedStacks > 0;
            LeylineSavedData.PlayerBalance balance =
                    LeylineSavedData.get(server).getBalance(playerId);

            Snapshot snapshot = new Snapshot(
                    visible,
                    balance.bank(),
                    LeylineEnchantment.capacityForCount(countedStacks),
                    balance.remainder()
            );

            if (!snapshot.equals(LAST_SENT.get(playerId))) {
                ServerPlayNetworking.send(player, new LeylineSyncPayload(
                        snapshot.visible(),
                        snapshot.bank(),
                        snapshot.capacity(),
                        snapshot.remainder()
                ));
                LAST_SENT.put(playerId, snapshot);
            }
        }

        LAST_SENT.keySet().retainAll(online);
        LAST_SENT_FLEX_ITEMS.keySet().retainAll(online);
    }

    private record Snapshot(boolean visible, int bank, int capacity, int remainder) {
    }
}
