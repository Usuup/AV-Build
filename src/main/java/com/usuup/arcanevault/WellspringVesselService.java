package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.phys.BlockHitResult;

public final class WellspringVesselService {
    private static final String XP_KEY = "arcanevault_wellspring_xp";
    private static final String LEVEL_KEY = "arcanevault_wellspring_level";
    private static final int EXPERIENCE_BOTTLE_COST = 7;
    public static final int ALVEUS_UNLOCK_COST = 3_000;

    private WellspringVesselService() {
    }

    public static void register() {
        PayloadTypeRegistry.serverboundPlay().register(
                WellspringUnlockPayload.TYPE, WellspringUnlockPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                WellspringUnlockPayload.TYPE,
                (payload, context) -> unlock(context.player(), payload.advancementId())
        );
        PayloadTypeRegistry.serverboundPlay().register(
                AlveusUnlockPayload.TYPE, AlveusUnlockPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(
                AlveusUnlockPayload.TYPE,
                (payload, context) -> unlockAlveus(context.player())
        );

        UseBlockCallback.EVENT.register(WellspringVesselService::onAnvilUse);
        ServerTickEvents.END_SERVER_TICK.register(WellspringVesselService::syncOnlinePlayers);
    }

    /**
     * Creates a vanilla Experience Bottle by sneaking + right-clicking an anvil
     * while holding an empty Glass Bottle. Seven raw XP points are the average
     * experience yield of a vanilla Experience Bottle.
     */
    private static InteractionResult onAnvilUse(
            Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown()
                || !player.getItemInHand(hand).is(Items.GLASS_BOTTLE)
                || !(level.getBlockState(hit.getBlockPos()).getBlock() instanceof AnvilBlock)) {
            return InteractionResult.PASS;
        }

        // Consume the interaction on both sides so the vanilla Anvil screen
        // does not open for this dedicated bottle-crafting gesture.
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        boolean creative = serverPlayer.getAbilities().instabuild;
        if (!creative && serverPlayer.totalExperience < EXPERIENCE_BOTTLE_COST) {
            serverPlayer.sendSystemMessage(
                    Component.translatable("message.arcanevault.wellspring.bottle_insufficient_xp"), true);
            return InteractionResult.SUCCESS;
        }

        if (!creative) {
            serverPlayer.giveExperiencePoints(-EXPERIENCE_BOTTLE_COST);
        }

        ItemStack glassBottle = serverPlayer.getItemInHand(hand);
        if (!creative) {
            glassBottle.shrink(1);
        }

        ItemStack experienceBottle = new ItemStack(Items.EXPERIENCE_BOTTLE);
        if (glassBottle.isEmpty()) {
            serverPlayer.setItemInHand(hand, experienceBottle);
        } else if (!serverPlayer.getInventory().add(experienceBottle)) {
            // This is an ordinary vanilla Experience Bottle, not the protected Vessel.
            serverPlayer.drop(experienceBottle, false, Prediction.SERVER_ONLY);
        }

        serverPlayer.sendSystemMessage(Component.translatable("message.arcanevault.wellspring.bottle_crafted"), true);
        return InteractionResult.SUCCESS;
    }

    private static void syncOnlinePlayers(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            syncVesselAndAdvancements(player);
        }
    }

    private static void syncVesselAndAdvancements(ServerPlayer player) {
        ItemStack vessel = findVessel(player);
        if (vessel.isEmpty()) {
            return;
        }

        int itemLevel = getStoredLevel(vessel);
        int playerLevel = getPlayerUnlockedLevel(player);

        if (itemLevel > playerLevel) {
            for (int level = playerLevel + 1; level <= itemLevel; level++) {
                awardAdvancement(player, level);
            }
        } else if (playerLevel > itemLevel) {
            setStoredLevel(vessel, playerLevel);
        }
    }

    /**
     * Adds XP actually awarded to the player. Only the first Vessel carried in
     * the inventory or off-hand receives progress. A Vessel in a chest or
     * another container does not collect XP.
     */
    public static void recordExperience(ServerPlayer player, int amount) {
        if (player == null || amount <= 0 || player.isRemoved()) {
            return;
        }

        ItemStack vessel = findVessel(player);
        if (vessel.isEmpty()) {
            return;
        }

        syncVesselAndAdvancements(player);
        int level = getStoredLevel(vessel);
        int current = getStoredExperience(vessel);
        long updated;
        if (level >= 3) {
            if (isAlveusUnlocked(player)) {
                return;
            }
            // After Wellspring III, the same Vessel XP reserve can accumulate
            // toward the one-time Alveus unlock cost.
            updated = Math.min(Integer.MAX_VALUE, (long) current + amount);
        } else {
            int target = requiredExperience(level + 1);
            if (current >= target) {
                return;
            }
            updated = Math.min((long) target, (long) current + amount);
        }
        CustomData.update(DataComponents.CUSTOM_DATA, vessel,
                tag -> tag.putInt(XP_KEY, (int) updated));
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
    }

    /**
     * Server-authoritative unlock. The item and its progress remain intact;
     * only the required XP is consumed and the player's Advancement is awarded.
     */
    public static boolean unlock(ServerPlayer player, String requestedAdvancementId) {
        int requestedLevel = requestedWellspringLevel(requestedAdvancementId);
        if (player == null || player.isRemoved() || requestedLevel < 1 || requestedLevel > 3) {
            return false;
        }

        ItemStack vessel = findVessel(player);
        if (vessel.isEmpty()) {
            player.sendSystemMessage(
                    Component.translatable("message.arcanevault.wellspring.vessel_missing"), true);
            return false;
        }

        syncVesselAndAdvancements(player);
        int currentLevel = getStoredLevel(vessel);
        if (requestedLevel != currentLevel + 1) {
            player.sendSystemMessage(
                    Component.translatable("message.arcanevault.wellspring.invalid_unlock"), true);
            return false;
        }

        int required = requiredExperience(requestedLevel);
        int stored = getStoredExperience(vessel);
        if (stored < required) {
            player.sendSystemMessage(
                    Component.translatable("message.arcanevault.wellspring.progress", stored, required), true);
            return false;
        }

        MinecraftServer server = player.level().getServer();
        if (server == null
                || server.getAdvancements().get(advancementId(requestedLevel)) == null) {
            ArcaneVault.LOGGER.error("Cannot unlock Wellspring {}: advancement is not registered.", requestedLevel);
            return false;
        }

        // Commit the item state only after all server-side requirements pass.
        CustomData.update(DataComponents.CUSTOM_DATA, vessel, tag -> {
            tag.putInt(LEVEL_KEY, requestedLevel);
            tag.putInt(XP_KEY, 0);
        });

        awardAdvancement(player, requestedLevel);
        TalentProgressSyncService.syncPlayer(player);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        player.sendSystemMessage(
                Component.translatable("message.arcanevault.wellspring.unlocked", roman(requestedLevel)), true);
        return true;
    }

    private static int requestedWellspringLevel(String advancementId) {
        if (advancementId == null) {
            return 0;
        }
        return switch (advancementId) {
            case "arcanevault:talent_tree/passive/resource/wellspring_1" -> 1;
            case "arcanevault:talent_tree/passive/resource/wellspring_2" -> 2;
            case "arcanevault:talent_tree/passive/resource/wellspring_3" -> 3;
            default -> 0;
        };
    }

    /**
     * Unlocks Alveus by consuming 3,000 XP stored in the player's Wellspring Vessel.
     * The Talent has no separate currency or bank; it shares the Vessel's existing XP reserve.
     */
    public static boolean unlockAlveus(ServerPlayer player) {
        if (player == null || player.isRemoved()) {
            return false;
        }
        ItemStack vessel = findVessel(player);
        if (vessel.isEmpty()) {
            player.sendSystemMessage(
                    Component.translatable("message.arcanevault.wellspring.vessel_missing"), true);
            return false;
        }
        syncVesselAndAdvancements(player);
        if (isAlveusUnlocked(player)) {
            player.sendSystemMessage(Component.translatable("message.arcanevault.alveus.already_unlocked"), true);
            return false;
        }
        int stored = getStoredExperience(vessel);
        if (stored < ALVEUS_UNLOCK_COST) {
            player.sendSystemMessage(Component.translatable(
                    "message.arcanevault.alveus.progress", stored, ALVEUS_UNLOCK_COST), true);
            return false;
        }
        MinecraftServer server = player.level().getServer();
        var advancement = server == null ? null : server.getAdvancements().get(alveusAdvancementId());
        if (advancement == null) {
            ArcaneVault.LOGGER.error("Cannot unlock Alveus: advancement is not registered.");
            return false;
        }

        CustomData.update(DataComponents.CUSTOM_DATA, vessel,
                tag -> tag.putInt(XP_KEY, stored - ALVEUS_UNLOCK_COST));
        player.getAdvancements().award(advancement, "unlock");
        TalentProgressSyncService.syncPlayer(player);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();
        player.sendSystemMessage(Component.translatable("message.arcanevault.alveus.unlocked"), true);
        return true;
    }

    public static boolean isAlveusUnlocked(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) {
            return false;
        }
        var advancement = player.level().getServer().getAdvancements().get(alveusAdvancementId());
        return advancement != null && player.getAdvancements().getOrStartProgress(advancement).isDone();
    }

    public static int requiredExperience(int level) {
        return switch (level) {
            case 1 -> 1_500;
            case 2 -> 3_000;
            case 3 -> 5_500;
            default -> 0;
        };
    }

    public static int getStoredExperience(ItemStack vessel) {
        if (!isVessel(vessel)) {
            return 0;
        }
        CustomData data = vessel.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return 0;
        }
        return Math.max(0, data.copyTag().getIntOr(XP_KEY, 0));
    }

    public static int getStoredLevel(ItemStack vessel) {
        if (!isVessel(vessel)) {
            return 0;
        }
        CustomData data = vessel.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return 0;
        }
        return Math.max(0, Math.min(3, data.copyTag().getIntOr(LEVEL_KEY, 0)));
    }

    public static int getPlayerUnlockedLevel(ServerPlayer player) {
        if (player == null || player.level().getServer() == null) {
            return 0;
        }

        int level = 0;
        for (int candidate = 1; candidate <= 3; candidate++) {
            var advancement = player.level().getServer().getAdvancements().get(advancementId(candidate));
            if (advancement == null
                    || !player.getAdvancements().getOrStartProgress(advancement).isDone()) {
                break;
            }
            level = candidate;
        }
        return level;
    }

    /** Wellspring I/II/III add +100%/+200%/+300% to player XP awards. */
    public static int applyPlayerExperienceMultiplier(ServerPlayer player, int amount) {
        if (amount <= 0) {
            return amount;
        }
        int multiplier = 1 + getPlayerUnlockedLevel(player);
        return multiplySafely(amount, multiplier);
    }

    /** Wellspring I/II/III add +200%/+400%/+600% to Leyline's orb XP accounting. */
    public static int applyLeylineOrbMultiplier(ServerPlayer player, int amount) {
        if (amount <= 0) {
            return amount;
        }
        int multiplier = 1 + (2 * getPlayerUnlockedLevel(player));
        return multiplySafely(amount, multiplier);
    }

    private static int multiplySafely(int amount, int multiplier) {
        return (int) Math.min(Integer.MAX_VALUE, (long) amount * multiplier);
    }

    public static void appendTooltip(ItemStack stack, java.util.List<Component> lines) {
        if (!isVessel(stack)) {
            return;
        }
        lines.add(Component.literal("A vessel that stores experience."));
        int level = getStoredLevel(stack);
        if (level >= 3) {
            lines.add(Component.literal("Wellspring III: UNLOCKED"));
            lines.add(Component.literal("Stored XP reserve: " + getStoredExperience(stack) + " XP"));
            return;
        }

        int nextLevel = level + 1;
        int target = requiredExperience(nextLevel);
        int progress = Math.min(target, getStoredExperience(stack));
        lines.add(Component.literal("Progress: " + progress + " / " + target + " XP"));
        lines.add(Component.literal("Wellspring " + roman(nextLevel) + ": LOCKED"));
    }

    private static void awardAdvancement(ServerPlayer player, int level) {
        var advancement = player.level().getServer().getAdvancements().get(advancementId(level));
        if (advancement != null) {
            player.getAdvancements().award(advancement, "unlock");
        }
    }

    private static Identifier alveusAdvancementId() {
        return Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "talent_tree/skill/utility/alveus");
    }

    private static Identifier advancementId(int level) {
        return Identifier.fromNamespaceAndPath(
                ArcaneVault.MOD_ID, "talent_tree/passive/resource/wellspring_" + level);
    }

    private static String roman(int level) {
        return switch (level) {
            case 1 -> "I";
            case 2 -> "II";
            case 3 -> "III";
            default -> "?";
        };
    }

    /**
     * Shared client/server lookup for the first carried Vessel. The explicit
     * off-hand check keeps lookup consistent even if the inventory container
     * implementation does not expose its separate off-hand list by index.
     */
    public static ItemStack findVessel(Player player) {
        if (player == null) {
            return ItemStack.EMPTY;
        }
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (isVessel(stack)) {
                return stack;
            }
        }
        ItemStack offhand = player.getOffhandItem();
        return isVessel(offhand) ? offhand : ItemStack.EMPTY;
    }

    private static boolean isVessel(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.is(WellspringVesselItem.INSTANCE);
    }

    private static void setStoredLevel(ItemStack vessel, int level) {
        CustomData.update(DataComponents.CUSTOM_DATA, vessel,
                tag -> tag.putInt(LEVEL_KEY, Math.max(0, Math.min(3, level))));
    }
}
