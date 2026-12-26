package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Quest progression and Advancement-gated level unlocks for Sword Oathstrike. */
public final class OathstrikeProgressionService {
    private static final int PARRY_GOAL = 50, COUNTER_KILL_GOAL = 20;
    private static final int STRIKE_KILL_GOAL = 250, LUNGE_DISTANCE_GOAL = 1000;
    private static final int WHIRLWIND_KILL_GOAL = 200;
    private static final Map<UUID, MarkedKill> COUNTER_KILLS = new HashMap<>();
    private static final Map<UUID, MarkedKill> STRIKE_KILLS = new HashMap<>();
    private static final Map<UUID, MarkedKill> WHIRLWIND_KILLS = new HashMap<>();
    private static final Map<UUID, LungeTravel> LUNGE_TRAVEL = new HashMap<>();
    private static final Map<UUID, WeaponState> LAST_WEAPON_STATES = new HashMap<>();
    private static int weaponSyncTick;

    private OathstrikeProgressionService() {}

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(OathstrikeUnlockPayload.TYPE, OathstrikeUnlockPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(OathstrikeUnlockPayload.TYPE,
                (payload, context) -> unlock(context.player(), payload.advancementId()));
        ServerTickEvents.END_SERVER_TICK.register(OathstrikeProgressionService::tickWeaponSync);
    }

    public static void onDisconnect(ServerPlayer player) {
        if (player != null) LAST_WEAPON_STATES.remove(player.getUUID());
    }

    /** Called only after the Final Forge transaction has committed successfully. */
    public static void onFinalForge(ServerPlayer player, ItemStack sword) {
        if (player == null || sword == null || sword.isEmpty()) return;
        OathstrikeQuestSavedData data = OathstrikeQuestSavedData.get(player.level().getServer());
        if (data != null) data.reset(player.getUUID());
        award(player, "talent_tree/skill/offensive/oathstrike");
        syncPlayer(player);
        notify(player, "Sword Oathstrike I unlocked. Master Parry to progress.");
    }

    private static boolean isProgressionWeapon(ServerPlayer player, int requiredLevel) {
        if (player == null || player.isRemoved()) return false;
        ItemStack weapon = player.getMainHandItem();
        return OathboundService.isOwnedSword(player, weapon)
                && OathkeeperFinalForgingService.isStage4Forged(player, weapon)
                && OathstrikeEnchantment.getLevel(weapon) >= requiredLevel;
    }

    public static void recordParry(ServerPlayer player) {
        if (!isProgressionWeapon(player, 1)) return;
        OathstrikeQuestSavedData data = OathstrikeQuestSavedData.get(player.level().getServer());
        OathstrikeQuestSavedData.PlayerProgress progress = data.get(player.getUUID());
        if (progress.parries < PARRY_GOAL) {
            progress.parries++;
            data.markDirty();
            syncPlayer(player);
            if (progress.parries == PARRY_GOAL) notify(player, "Parry mastery complete: 50 / 50.");
        }
    }

    public static void markCounterAttack(ServerPlayer player, LivingEntity target) {
        if (target != null && isProgressionWeapon(player, 1)) {
            COUNTER_KILLS.put(target.getUUID(), new MarkedKill(player.getUUID(), target.level().getGameTime() + 1L));
        }
    }

    public static void cancelCounterAttackMark(LivingEntity target) {
        if (target != null) COUNTER_KILLS.remove(target.getUUID());
    }

    public static void markStrikeProc(ServerPlayer player, LivingEntity target) {
        if (target != null && isProgressionWeapon(player, 2)) {
            STRIKE_KILLS.put(target.getUUID(), new MarkedKill(player.getUUID(), target.level().getGameTime() + 1L));
        }
    }

    public static void markWhirlwindHit(LivingEntity attacker, LivingEntity target) {
        if (attacker instanceof ServerPlayer player && target != null && isProgressionWeapon(player, 4)) {
            WHIRLWIND_KILLS.put(target.getUUID(), new MarkedKill(player.getUUID(), target.level().getGameTime() + 1L));
        }
    }

    /** Called synchronously from AFTER_DEATH; only final blows from the marked ability count. */
    public static void onEntityDeath(ServerPlayer killer, LivingEntity entity) {
        if (killer == null || entity == null || !(entity instanceof Enemy)) return;
        UUID killerId = killer.getUUID();
        long now = entity.level().getGameTime();
        MarkedKill counter = COUNTER_KILLS.remove(entity.getUUID());
        if (matches(counter, killerId, now)) increment(killer, 1);
        MarkedKill strike = STRIKE_KILLS.remove(entity.getUUID());
        if (matches(strike, killerId, now)) increment(killer, 2);
        MarkedKill whirlwind = WHIRLWIND_KILLS.remove(entity.getUUID());
        if (matches(whirlwind, killerId, now)) increment(killer, 4);
    }

    private static boolean matches(MarkedKill marked, UUID killer, long now) {
        return marked != null && marked.owner().equals(killer) && now <= marked.expiresAt();
    }

    private static void increment(ServerPlayer player, int level) {
        OathstrikeQuestSavedData data = OathstrikeQuestSavedData.get(player.level().getServer());
        OathstrikeQuestSavedData.PlayerProgress p = data.get(player.getUUID());
        switch (level) {
            case 1 -> p.counterKills = Math.min(COUNTER_KILL_GOAL, p.counterKills + 1);
            case 2 -> p.strikeKills = Math.min(STRIKE_KILL_GOAL, p.strikeKills + 1);
            case 4 -> p.whirlwindKills = Math.min(WHIRLWIND_KILL_GOAL, p.whirlwindKills + 1);
            default -> { return; }
        }
        data.markDirty();
        if (level == 1 && p.counterKills == COUNTER_KILL_GOAL) notify(player, "Attack Counter mastery complete: 20 / 20.");
        if (level == 2 && p.strikeKills == STRIKE_KILL_GOAL) notify(player, "Strike mastery complete: 250 / 250.");
        if (level == 4 && p.whirlwindKills == WHIRLWIND_KILL_GOAL) notify(player, "Whirlwind mastery complete: 200 / 200.");
        syncPlayer(player);
    }

    public static void beginLunge(ServerPlayer player, long now) {
        if (isProgressionWeapon(player, 3)) {
            LUNGE_TRAVEL.put(player.getUUID(), new LungeTravel(player.getX(), player.getZ(), now + 40L));
        }
    }

    public static void tickLunge(ServerPlayer player, long now) {
        if (player == null) return;
        LungeTravel travel = LUNGE_TRAVEL.get(player.getUUID());
        if (travel == null) return;
        double dx = player.getX() - travel.lastX, dz = player.getZ() - travel.lastZ;
        double distance = Math.sqrt(dx * dx + dz * dz);
        travel.lastX = player.getX();
        travel.lastZ = player.getZ();
        if (distance >= 0.45D && distance <= 8.0D) {
            OathstrikeQuestSavedData data = OathstrikeQuestSavedData.get(player.level().getServer());
            OathstrikeQuestSavedData.PlayerProgress progress = data.get(player.getUUID());
            double previous = progress.lungeDistance;
            progress.lungeDistance = Math.min(LUNGE_DISTANCE_GOAL, previous + distance);
            if (progress.lungeDistance != previous) {
                data.markDirty();
                if ((int) previous != (int) progress.lungeDistance || progress.lungeDistance >= LUNGE_DISTANCE_GOAL) syncPlayer(player);
            }
            if (previous < LUNGE_DISTANCE_GOAL && progress.lungeDistance >= LUNGE_DISTANCE_GOAL) {
                notify(player, "Lunge mastery complete: 1000 / 1000 blocks.");
            }
        }
        if (now >= travel.expiresAt) LUNGE_TRAVEL.remove(player.getUUID());
    }

    public static boolean unlock(ServerPlayer player, String requestedAdvancementId) {
        int masteredLevel = requestedLevel(requestedAdvancementId);
        if (player == null || player.isRemoved() || masteredLevel < 1 || masteredLevel > 4) return false;
        ItemStack sword = findFinalSword(player);
        if (sword.isEmpty() || OathstrikeEnchantment.getLevel(sword) != masteredLevel) {
            notify(player, "Hold your Sword Oathstrike and complete the current mastery level first.");
            return false;
        }

        OathstrikeQuestSavedData data = OathstrikeQuestSavedData.get(player.level().getServer());
        OathstrikeQuestSavedData.PlayerProgress progress = data.get(player.getUUID());
        boolean complete = switch (masteredLevel) {
            case 1 -> progress.parries >= PARRY_GOAL && progress.counterKills >= COUNTER_KILL_GOAL;
            case 2 -> progress.strikeKills >= STRIKE_KILL_GOAL;
            case 3 -> progress.lungeDistance >= LUNGE_DISTANCE_GOAL;
            case 4 -> progress.whirlwindKills >= WHIRLWIND_KILL_GOAL;
            default -> false;
        };
        if (!complete) {
            notify(player, progressText(masteredLevel, progress));
            return false;
        }

        MinecraftServer server = player.level().getServer();
        String currentPath = "talent_tree/skill/offensive/oathstrike_" + masteredLevel;
        String nextPath = "talent_tree/skill/offensive/oathstrike_" + (masteredLevel + 1);
        AdvancementHolder current = server == null ? null : server.getAdvancements().get(id(currentPath));
        AdvancementHolder next = masteredLevel == 4 && server != null ? server.getAdvancements().get(id(nextPath)) : null;
        if (current == null || (masteredLevel == 4 && next == null)) {
            ArcaneVault.LOGGER.error("Cannot unlock Sword Oathstrike level {}: Advancement is missing.", masteredLevel + 1);
            return false;
        }

        Holder<Enchantment> holder = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(
                sword.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        enchantments.set(holder, masteredLevel + 1);
        sword.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        player.getAdvancements().award(current, "mastery_complete");
        if (masteredLevel == 4) player.getAdvancements().award(next, "automatic_samsara_unlock");
        TalentProgressSyncService.syncPlayer(player);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        notify(player, masteredLevel == 4
                ? "Sword Oathstrike V unlocked: Samsara. Oathstrike progression complete."
                : "Sword Oathstrike " + (masteredLevel + 1) + " unlocked.");
        syncPlayer(player);
        return true;
    }

    private static ItemStack findFinalSword(ServerPlayer player) {
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (OathboundService.isOwnedSword(player, stack)
                    && OathkeeperFinalForgingService.isStage4Forged(player, stack)
                    && OathstrikeEnchantment.getLevel(stack) > 0) return stack;
        }
        ItemStack offhand = player.getOffhandItem();
        return OathboundService.isOwnedSword(player, offhand)
                && OathkeeperFinalForgingService.isStage4Forged(player, offhand)
                && OathstrikeEnchantment.getLevel(offhand) > 0 ? offhand : ItemStack.EMPTY;
    }

    private static int requestedLevel(String advancementId) {
        if (advancementId == null) return 0;
        return switch (advancementId) {
            case "arcanevault:talent_tree/skill/offensive/oathstrike_1" -> 1;
            case "arcanevault:talent_tree/skill/offensive/oathstrike_2" -> 2;
            case "arcanevault:talent_tree/skill/offensive/oathstrike_3" -> 3;
            case "arcanevault:talent_tree/skill/offensive/oathstrike_4" -> 4;
            default -> 0;
        };
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path);
    }

    private static void award(ServerPlayer player, String path) {
        MinecraftServer server = player.level().getServer();
        AdvancementHolder advancement = server == null ? null : server.getAdvancements().get(id(path));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "final_forging_complete");
            TalentProgressSyncService.syncPlayer(player);
        } else ArcaneVault.LOGGER.error("Cannot award Sword Oathstrike root Advancement: {}", path);
    }

    private static String progressText(int level, OathstrikeQuestSavedData.PlayerProgress p) {
        return switch (level) {
            case 1 -> "Parry " + p.parries + "/50; Attack Counter kills " + p.counterKills + "/20.";
            case 2 -> "Strike kills while its effect is active: " + p.strikeKills + "/250.";
            case 3 -> "Lunge distance: " + (int) p.lungeDistance + "/1000 blocks.";
            case 4 -> "Whirlwind kills: " + p.whirlwindKills + "/200.";
            default -> "No mastery objective.";
        };
    }

    private static void tickWeaponSync(MinecraftServer server) {
        if (++weaponSyncTick % 20 != 0) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            ItemStack sword = findFinalSword(player);
            WeaponState state = new WeaponState(!sword.isEmpty(),
                    sword.isEmpty() ? 0 : OathstrikeEnchantment.getLevel(sword));
            if (!state.equals(LAST_WEAPON_STATES.get(player.getUUID()))) syncPlayer(player);
        }
        LAST_WEAPON_STATES.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    public static void syncPlayer(ServerPlayer player) {
        if (player == null || player.isRemoved()) return;
        OathstrikeQuestSavedData.PlayerProgress p = OathstrikeQuestSavedData.get(player.level().getServer()).get(player.getUUID());
        ItemStack sword = findFinalSword(player);
        boolean hasSword = !sword.isEmpty();
        int swordLevel = hasSword ? OathstrikeEnchantment.getLevel(sword) : 0;
        LAST_WEAPON_STATES.put(player.getUUID(), new WeaponState(hasSword, swordLevel));
        ServerPlayNetworking.send(player, new OathstrikeQuestSyncPayload(
                p.parries, p.counterKills, p.strikeKills, p.lungeDistance, p.whirlwindKills,
                hasSword, swordLevel));
    }
    public static int getStrikeKillGoalForGameTest() { return STRIKE_KILL_GOAL; }
    public static int getLungeDistanceGoalForGameTest() { return LUNGE_DISTANCE_GOAL; }
    private static void notify(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.GOLD), true);
    }

    private record WeaponState(boolean available, int level) {}
    private record MarkedKill(UUID owner, long expiresAt) {}
    private static final class LungeTravel {
        private double lastX, lastZ;
        private final long expiresAt;
        private LungeTravel(double x, double z, long expiresAt) {
            this.lastX = x;
            this.lastZ = z;
            this.expiresAt = expiresAt;
        }
    }

    static void setQuestProgressForGameTest(ServerPlayer player, int parries, int counterKills,
                                             int strikeKills, double lungeDistance, int whirlwindKills) {
        OathstrikeQuestSavedData.PlayerProgress progress =
                OathstrikeQuestSavedData.get(player.level().getServer()).get(player.getUUID());
        progress.parries = Math.max(0, Math.min(PARRY_GOAL, parries));
        progress.counterKills = Math.max(0, Math.min(COUNTER_KILL_GOAL, counterKills));
        progress.strikeKills = Math.max(0, Math.min(STRIKE_KILL_GOAL, strikeKills));
        progress.lungeDistance = Math.max(0.0D, Math.min(LUNGE_DISTANCE_GOAL, lungeDistance));
        progress.whirlwindKills = Math.max(0, Math.min(WHIRLWIND_KILL_GOAL, whirlwindKills));
        OathstrikeQuestSavedData.get(player.level().getServer()).markDirty();
    }

    static boolean unlockForGameTest(ServerPlayer player, String advancementId) {
        return unlock(player, advancementId);
    }
}