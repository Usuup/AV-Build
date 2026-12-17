package com.usuup.arcanevault;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Iterator;
import java.util.UUID;

/**
 * Server-side XP accounting.
 *
 * An XP orb is accounted in full before vanilla Mending allocates part of it.
 * The later player award is identified by its active orb context, not by
 * comparing XP values. This remains correct if a later processing stage
 * changes the remainder amount (for example, a Player XP multiplier).
 */
public final class LeylineXpAccounting {
    private static final ThreadLocal<Deque<PendingOrbAward>> PENDING_ORB_AWARDS =
            ThreadLocal.withInitial(ArrayDeque::new);

    private LeylineXpAccounting() {
    }

    public static void onExperienceOrbPickup(ServerPlayer player, int fullOrbValue) {
        if (player == null || fullOrbValue <= 0) {
            return;
        }

        // Penchant progress is independent of orb XP value and Wellspring.
        // Its availability was resolved once during this player's login flow.
        PenchantProgressIntegration.onExperienceOrbAbsorbed(player);

        // Samsara reads the raw orb value before Wellspring's Leyline accounting multiplier (and before any future Alveus XP modifier).
        // The player's normal XP award path remains unchanged.
        OathstrikeService.onSamsaraOrbAbsorbed(player, fullOrbValue);

        // Create the context even when Leyline is currently inactive for this
        // player. The same orb remainder must still be classified correctly.
        PENDING_ORB_AWARDS.get().push(new PendingOrbAward(player.getUUID()));
        recordPlayerXp(player, WellspringVesselService.applyLeylineOrbMultiplier(player, fullOrbValue));
    }

    public static void captureOrbRemainder(ServerPlayer player, int remainingXp) {
        if (player == null) {
            return;
        }

        PendingOrbAward pending = findPending(player.getUUID(), OrbAwardState.ORB_RECORDED);
        if (pending != null) {
            pending.remainingXp = Math.max(0, remainingXp);
            pending.state = OrbAwardState.MENDING_RESOLVED;
        }
    }

    /**
     * Processes the amount about to be granted by ServerPlayer.giveExperiencePoints.
     *
     * If it is the remainder from the active XP-orb pickup, Leyline has already
     * counted the full orb and must not count the player remainder again. The
     * amount is deliberately not compared with the captured vanilla remainder:
     * a Player multiplier may have changed it by this point.
     *
     * A direct XP award without a resolved orb context is a new award and is
     * therefore counted normally by Leyline.
     *
     * The returned value is passed unchanged to vanilla. Wellspring's Player
     * multiplier is intentionally not activated here until its per-player level
     * source and persistence rules have been separately designed.
     */
    public static int processPlayerExperienceAward(ServerPlayer player, int amount) {
        if (player == null || amount <= 0) {
            return amount;
        }

        int awardedAmount = WellspringVesselService.applyPlayerExperienceMultiplier(player, amount);
        PendingOrbAward pending = findPending(player.getUUID(), OrbAwardState.MENDING_RESOLVED);
        if (pending != null) {
            // Leyline already accounted the full orb before Mending. Wellspring
            // still multiplies the actual player remainder and stores that
            // awarded amount in the Vessel, without counting the orb twice.
            pending.state = OrbAwardState.PLAYER_REMAINDER_PROCESSED;
            WellspringVesselService.recordExperience(player, awardedAmount);
            return awardedAmount;
        }

        recordPlayerXp(player, awardedAmount);
        WellspringVesselService.recordExperience(player, awardedAmount);
        return awardedAmount;
    }

    /**
     * Compatibility signature for the legacy Player mixin source file.
     *
     * PlayerLeylineExperienceMixin is intentionally absent from
     * arcanevault.mixins.json. ServerPlayerLeylineExperienceMixin is the
     * sole active award hook; invoking both would risk processing one award
     * twice. Keep this method inert so the inactive legacy source file can
     * still compile without being registered at runtime.
     *
     * @deprecated Do not register PlayerLeylineExperienceMixin.
     */
    @Deprecated
    public static void onGiveExperiencePoints(Player player, int amount) {
        // Intentionally empty. Active server-side processing is centralized below.
    }

    public static void clearOrbPickup(Player player) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }

        Deque<PendingOrbAward> pendingAwards = PENDING_ORB_AWARDS.get();
        Iterator<PendingOrbAward> iterator = pendingAwards.iterator();
        while (iterator.hasNext()) {
            PendingOrbAward pending = iterator.next();
            if (pending.playerId.equals(serverPlayer.getUUID())) {
                iterator.remove();
                break;
            }
        }

        if (pendingAwards.isEmpty()) {
            PENDING_ORB_AWARDS.remove();
        }
    }

    private static PendingOrbAward findPending(UUID playerId, OrbAwardState requiredState) {
        for (PendingOrbAward pending : PENDING_ORB_AWARDS.get()) {
            if (pending.playerId.equals(playerId) && pending.state == requiredState) {
                return pending;
            }
        }
        return null;
    }

    private static void recordPlayerXp(ServerPlayer player, int gainedXp) {
        int capacity = LeylineEnchantment.getCapacity(player);
        if (capacity <= 0) {
            return;
        }

        LeylineSavedData.get(player.level().getServer())
                .recordExperience(player.getUUID(), gainedXp, capacity);
    }

    private enum OrbAwardState {
        ORB_RECORDED,
        MENDING_RESOLVED,
        PLAYER_REMAINDER_PROCESSED
    }

    private static final class PendingOrbAward {
        private final UUID playerId;
        private OrbAwardState state = OrbAwardState.ORB_RECORDED;
        @SuppressWarnings("unused")
        private int remainingXp;

        private PendingOrbAward(UUID playerId) {
            this.playerId = playerId;
        }
    }
}
