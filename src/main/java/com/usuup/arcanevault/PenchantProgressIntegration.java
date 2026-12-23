package com.usuup.arcanevault;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Optional Penchant bridge. Penchant methods are resolved lazily and cached.
 * No Penchant classes are linked at compile time.
 */
public final class PenchantProgressIntegration {
    private static final Set<UUID> ENABLED_PLAYERS = ConcurrentHashMap.newKeySet();
    private static volatile Method addToProgress;
    private static volatile boolean resolutionAttempted;
    private static volatile Method onDurabilityDamage;
    private static volatile boolean durabilityResolutionAttempted;

    private static final EquipmentSlot[] EQUIPMENT_SLOTS = {
            EquipmentSlot.MAINHAND,
            EquipmentSlot.OFFHAND,
            EquipmentSlot.HEAD,
            EquipmentSlot.CHEST,
            EquipmentSlot.LEGS,
            EquipmentSlot.FEET
    };

    private PenchantProgressIntegration() {
    }

    /** Called once for this player during the server login flow. */
    public static void onPlayerJoin(ServerPlayer player) {
        if (player == null) {
            return;
        }

        UUID playerId = player.getUUID();
        ENABLED_PLAYERS.remove(playerId);

        if (!FabricLoader.getInstance().isModLoaded("penchant")) {
            return;
        }

        Method method = resolveProgressMethod();
        if (method != null) {
            ENABLED_PLAYERS.add(playerId);
            ArcaneVault.LOGGER.info("Penchant progress integration enabled for {}.", player.getGameProfile().name());
        }
    }

    /** Clears session state when the player disconnects. */
    public static void onPlayerDisconnect(ServerPlayer player) {
        if (player != null) {
            ENABLED_PLAYERS.remove(player.getUUID());
        }
    }

    /**
     * Gives +2 progress to every levelable Penchant enchantment on each of the
     * six equipment slots. This is per absorbed orb, not per XP point.
     */
    public static void onExperienceOrbAbsorbed(ServerPlayer player) {
        if (player == null || !ENABLED_PLAYERS.contains(player.getUUID())) {
            return;
        }

        Method method = addToProgress;
        if (method == null) {
            return;
        }

        for (EquipmentSlot slot : EQUIPMENT_SLOTS) {
            ItemStack stack = player.getItemBySlot(slot);
            if (stack.isEmpty()) {
                continue;
            }

            try {
                method.invoke(null, stack, 2, player);
            } catch (IllegalAccessException | InvocationTargetException exception) {
                ENABLED_PLAYERS.remove(player.getUUID());
                ArcaneVault.LOGGER.error(
                        "Penchant progress integration disabled for {} after an invocation failure.",
                        player.getGameProfile().name(), exception);
                return;
            }
        }
    }

    /**
     * Penchant applies this hook at the head of ItemStack.hurtAndBreak. If that
     * call breaks and empties the stack, its updated component data is discarded
     * with the stack. The block-break durability guard restores a pre-call copy;
     * replay the exact Penchant hook once on that copy so the surviving tool
     * retains the progress earned by the one normal damage event.
     */
    static void preserveBrokenToolProgress(ItemStack restoredStack, int damageAmount, ServerPlayer player) {
        if (restoredStack == null || restoredStack.isEmpty() || player == null
                || !FabricLoader.getInstance().isModLoaded("penchant")) {
            return;
        }

        Method method = resolveDurabilityDamageMethod();
        if (method == null) return;

        try {
            method.invoke(null, restoredStack, damageAmount, player);
        } catch (IllegalAccessException | InvocationTargetException exception) {
            ArcaneVault.LOGGER.error(
                    "Could not preserve Penchant durability progress on a restored block-breaking tool.",
                    exception);
        }
    }

    private static Method resolveDurabilityDamageMethod() {
        if (durabilityResolutionAttempted) return onDurabilityDamage;

        synchronized (PenchantProgressIntegration.class) {
            if (durabilityResolutionAttempted) return onDurabilityDamage;

            try {
                Class<?> progressClass = Class.forName(
                        "archives.tater.penchant.component.EnchantmentProgress",
                        false,
                        PenchantProgressIntegration.class.getClassLoader());
                onDurabilityDamage = progressClass.getMethod(
                        "onDurabilityDamage", ItemStack.class, int.class, LivingEntity.class);
            } catch (ReflectiveOperationException | LinkageError exception) {
                ArcaneVault.LOGGER.warn(
                        "Penchant is present, but its durability progress hook could not be resolved.",
                        exception);
                onDurabilityDamage = null;
            }

            durabilityResolutionAttempted = true;
            return onDurabilityDamage;
        }
    }

    private static Method resolveProgressMethod() {
        if (resolutionAttempted) {
            return addToProgress;
        }

        synchronized (PenchantProgressIntegration.class) {
            if (resolutionAttempted) {
                return addToProgress;
            }

            try {
                Class<?> progressClass = Class.forName(
                        "archives.tater.penchant.component.EnchantmentProgress",
                        false,
                        PenchantProgressIntegration.class.getClassLoader());
                addToProgress = progressClass.getMethod(
                        "addToProgress", ItemStack.class, int.class, LivingEntity.class);
            } catch (ReflectiveOperationException | LinkageError exception) {
                ArcaneVault.LOGGER.warn(
                        "Penchant is present, but its progress API could not be resolved. "
                                + "Optional integration will remain disabled.",
                        exception);
                addToProgress = null;
            }

            resolutionAttempted = true;
            return addToProgress;
        }
    }
}
