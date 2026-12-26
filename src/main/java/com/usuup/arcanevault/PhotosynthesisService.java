package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Server-authoritative unlock and sunlight-driven effects for Photosynthesis. */
public final class PhotosynthesisService {
    public static final int SUNLIGHT_INTERVAL_TICKS = 600;
    private static final float DURABILITY_REPAIR_FRACTION = 0.05F;
    private static final float HEALTH_RESTORED = 2.0F;
    private static final int MIN_DIRECT_SUNLIGHT_LEVEL = 12;
    private static final Identifier NODE_ID = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "talent_tree/passive/global_passive/photosynthesis");
    private static final Identifier LEGACY_NODE_ID = Identifier.fromNamespaceAndPath(
            ArcaneVault.MOD_ID, "talent_tree/passive/survival/photosynthesis");
    private static final Map<UUID, Integer> SUNLIGHT_TICKS = new HashMap<>();
    private PhotosynthesisService() { }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(PhotosynthesisUnlockPayload.TYPE, PhotosynthesisUnlockPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PhotosynthesisUnlockPayload.TYPE,
                (payload, context) -> unlock(context.player()));
        ServerTickEvents.END_SERVER_TICK.register(PhotosynthesisService::tick);
    }

    public static void onJoin(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return;
        MinecraftServer server = player.level().getServer();
        AdvancementHolder current = server.getAdvancements().get(NODE_ID);
        AdvancementHolder legacy = server.getAdvancements().get(LEGACY_NODE_ID);
        if (current != null && legacy != null
                && !player.getAdvancements().getOrStartProgress(current).isDone()
                && player.getAdvancements().getOrStartProgress(legacy).isDone()) {
            player.getAdvancements().award(current, "unlock");
        }
        if (isUnlocked(player)) PhotosynthesisWorldData.get(server).enable();
    }
    public static void onDisconnect(ServerPlayer player) {
        if (player != null) SUNLIGHT_TICKS.remove(player.getUUID());
    }
    public static boolean isUnlocked(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) return false;
        AdvancementHolder holder = player.level().getServer().getAdvancements().get(NODE_ID);
        return holder != null && player.getAdvancements().getOrStartProgress(holder).isDone();
    }

    public static boolean unlock(ServerPlayer player) {
        if (player == null || player.isRemoved()) return false;
        MinecraftServer server = player.level().getServer();
        if (server == null) return false;
        if (isUnlocked(player)) {
            PhotosynthesisWorldData.get(server).enable();
            player.sendSystemMessage(Component.translatable("message.arcanevault.photosynthesis.already_unlocked"), true);
            return false;
        }
        if (RiftvaultService.getLevel(player) < 1) {
            player.sendSystemMessage(Component.translatable("message.arcanevault.photosynthesis.requires_riftvault"), true);
            return false;
        }
        AdvancementHolder holder = server.getAdvancements().get(NODE_ID);
        if (holder == null) {
            ArcaneVault.LOGGER.error("Cannot unlock Photosynthesis: advancement is not registered.");
            return false;
        }
        player.getAdvancements().award(holder, "unlock");
        PhotosynthesisWorldData.get(server).enable();
        TalentProgressSyncService.syncPlayer(player);
        player.sendSystemMessage(Component.translatable("message.arcanevault.photosynthesis.unlocked"), true);
        return true;
    }

    private static void tick(MinecraftServer server) {
        Set<UUID> online = new HashSet<>();
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            online.add(player.getUUID());
            tickPlayer(player, isInDirectSunlight(player));
        }
        SUNLIGHT_TICKS.keySet().removeIf(id -> !online.contains(id));
    }

    private static void tickPlayer(ServerPlayer player, boolean directSunlight) {
        if (player == null) return;
        UUID id = player.getUUID();
        if (!isUnlocked(player) || !directSunlight || !player.isAlive()) {
            SUNLIGHT_TICKS.remove(id);
            return;
        }
        int ticks = SUNLIGHT_TICKS.getOrDefault(id, 0) + 1;
        if (ticks < SUNLIGHT_INTERVAL_TICKS) {
            SUNLIGHT_TICKS.put(id, ticks);
            return;
        }
        SUNLIGHT_TICKS.put(id, 0);
        applySunlightCycle(player);
    }

    private static boolean isInDirectSunlight(ServerPlayer player) {
        if (player == null || !(player.level() instanceof ServerLevel level)
                || level.isRaining()) return false;
        BlockPos pos = player.blockPosition();
        return level.canSeeSky(pos) && level.getEffectiveSkyBrightness(pos) >= MIN_DIRECT_SUNLIGHT_LEVEL;
    }

    private static void applySunlightCycle(ServerPlayer player) {
        repair(player.getItemBySlot(EquipmentSlot.MAINHAND));
        repair(player.getItemBySlot(EquipmentSlot.HEAD));
        repair(player.getItemBySlot(EquipmentSlot.CHEST));
        repair(player.getItemBySlot(EquipmentSlot.LEGS));
        repair(player.getItemBySlot(EquipmentSlot.FEET));
        if (player.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                && player.getHealth() < player.getMaxHealth()) player.heal(HEALTH_RESTORED);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    private static void repair(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !stack.isDamageableItem() || stack.getDamageValue() <= 0) return;
        int amount = Math.max(1, Math.round(stack.getMaxDamage() * DURABILITY_REPAIR_FRACTION));
        stack.setDamageValue(Math.max(0, stack.getDamageValue() - amount));
    }

    public static float scaleCropGrowthSpeed(float base, ServerLevel level) {
        return level != null && PhotosynthesisWorldData.isEnabled(level.getServer()) ? base * 1.4F : base;
    }

    static void tickPlayerForGameTest(ServerPlayer player, boolean directSunlight) {
        tickPlayer(player, directSunlight);
    }
    static int repairAmountForGameTest(ItemStack stack) {
        return stack == null || stack.isEmpty() || stack.getMaxDamage() <= 0
                ? 0 : Math.max(1, Math.round(stack.getMaxDamage() * DURABILITY_REPAIR_FRACTION));
    }
}
