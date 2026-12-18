package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative Active Repair implementation owned by the Alveus Talent.
 * Leyline is only the XP bank and equipment-count source.
 */
public final class AlveusRepairService {
    private static final int INPUT_COOLDOWN_TICKS = 2;
    private static final int CHANNEL_INTERVAL_TICKS = 2;
    private static final int INPUT_HEARTBEAT_TIMEOUT_TICKS = 4;
    private static final int CHANNEL_START_TIMEOUT_TICKS = 12;

    private static final Map<UUID, RepairSession> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> LAST_START = new HashMap<>();

    private AlveusRepairService() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register(AlveusRepairService::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(AlveusRepairService::tick);
    }

    /** A repair candidate is any supported, damageable item carrying Leyline. */
    public static boolean isCandidate(ItemStack stack) {
        return LeylineEnchantment.isEligibleLeylineStack(stack);
    }

    private static InteractionResult onUseBlock(
            net.minecraft.world.entity.player.Player player,
            Level level,
            InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        ItemStack held = player.getMainHandItem();
        if (hand != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown()
                || !isAnvilState(level.getBlockState(hit.getBlockPos()))
                || !isCandidate(player.getMainHandItem())) {
            return InteractionResult.PASS;
        }

        if (level.isClientSide()) {
            // Suppress the vanilla Anvil screen; the server decides whether
            // Alveus repairs the item or Stage 3 receives the interaction.
            return InteractionResult.SUCCESS;
        }
        if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;

        if (OathboundQuestService.canUnlockStage3(serverPlayer, held)) {
            if (isChanneling(serverPlayer)) return InteractionResult.SUCCESS;
            int damageBefore = held.getDamageValue();
            begin(serverPlayer, hit.getBlockPos());
            if (held.getDamageValue() < damageBefore || isChanneling(serverPlayer)) {
                return InteractionResult.SUCCESS;
            }
            // Alveus did not actually repair durability, so let Stage 3
            // consume the same Anvil interaction.
            return InteractionResult.PASS;
        }

        // Preserve the existing Alveus interaction for every other item.
        begin(serverPlayer, hit.getBlockPos());
        return InteractionResult.SUCCESS;
    }

    public static boolean isAnvilState(BlockState state) {
        return state.is(Blocks.ANVIL)
                || state.is(Blocks.CHIPPED_ANVIL)
                || state.is(Blocks.DAMAGED_ANVIL);
    }

    static void begin(ServerPlayer player, BlockPos pos) {
        UUID id = player.getUUID();
        if (ACTIVE.containsKey(id)) {
            return;
        }

        long gameTime = player.level().getGameTime();
        long previousStart = LAST_START.getOrDefault(id, Long.MIN_VALUE / 2);
        if (gameTime - previousStart < INPUT_COOLDOWN_TICKS) {
            return;
        }
        LAST_START.put(id, gameTime);

        ItemStack target = player.getMainHandItem();
        if (!isCandidate(target) || !isWithinInteractionRange(player, pos)) {
            return;
        }

        if (!WellspringVesselService.isAlveusUnlocked(player)) {
            failMissingTalent(player, pos);
            return;
        }
        if (WellspringVesselService.getPlayerUnlockedLevel(player) < 1) {
            failMissingWellspring(player, pos);
            return;
        }
        if (LeylineEnchantment.countEligibleStacks(player) < 1) {
            failMissingLeyline(player, pos);
            return;
        }
        if (target.getDamageValue() <= 0) {
            failAlreadyFull(player, pos);
            return;
        }

        LeylineSavedData bank = LeylineSavedData.get(player.level().getServer());
        if (bank.getBalance(id).bank() < 1) {
            failInsufficientXp(player, pos);
            return;
        }

        if (!repairOneUnit(player, pos, false)) {
            return;
        }

        // The first unit is the complete single-tap action. A channel session
        // is only a dormant candidate until the client confirms a continuous
        // physical hold for 0.5 seconds. No confirmation means no repeat repair.
        if (target.getDamageValue() > 0) {
            ACTIVE.put(id, new RepairSession(
                    pos.immutable(), (ServerLevel) player.level(), target, gameTime));
        }
    }

    private static void tick(MinecraftServer server) {
        Iterator<Map.Entry<UUID, RepairSession>> iterator = ACTIVE.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<UUID, RepairSession> entry = iterator.next();
            ServerPlayer player = server.getPlayerList().getPlayer(entry.getKey());
            RepairSession session = entry.getValue();

            if (!isChannelingSessionValid(
                    player, session.level(), session.anvilPos(), session.targetStack())) {
                iterator.remove();
                continue;
            }

            long gameTime = player.level().getGameTime();
            if (!session.channeling()) {
                // A short tap leaves a dormant candidate only until the client
                // either releases or reaches the 0.5-second hold threshold.
                if (gameTime - session.lastInputAt() > CHANNEL_START_TIMEOUT_TICKS) {
                    iterator.remove();
                }
                continue;
            }
            if (gameTime - session.lastInputAt() > INPUT_HEARTBEAT_TIMEOUT_TICKS) {
                iterator.remove();
                continue;
            }
            if (gameTime - session.lastPulseAt() < CHANNEL_INTERVAL_TICKS) {
                continue;
            }

            if (player.getMainHandItem().getDamageValue() <= 0) {
                iterator.remove();
                continue;
            }

            if (!repairOneUnit(player, session.anvilPos(), true)) {
                iterator.remove();
                continue;
            }

            session.setLastPulseAt(gameTime);
            if (player.getMainHandItem().getDamageValue() <= 0) {
                playCompletionCue((ServerLevel) player.level(), session.anvilPos());
                iterator.remove();
            }
        }

        LAST_START.keySet().removeIf(id -> server.getPlayerList().getPlayer(id) == null);
    }

    /**
     * Receives client input state. released=true always cancels; released=false
     * is a hold/heartbeat confirmation sent only after the client has observed
     * Shift + Right Click continuously for the 0.5-second threshold.
     */
    static void handleInputState(ServerPlayer player, boolean released) {
        if (player == null) {
            return;
        }
        UUID id = player.getUUID();
        if (released) {
            ACTIVE.remove(id);
            return;
        }
        RepairSession session = ACTIVE.get(id);
        if (session == null || !isChannelingSessionValid(
                player, session.level(), session.anvilPos(), session.targetStack())) {
            ACTIVE.remove(id);
            return;
        }
        session.setChanneling(true);
        session.setLastInputAt(player.level().getGameTime());
    }

    public static void release(ServerPlayer player) {
        if (player != null) {
            ACTIVE.remove(player.getUUID());
        }
    }

    static boolean hasActiveSession(ServerPlayer player) {
        return player != null && ACTIVE.containsKey(player.getUUID());
    }

    static boolean isChanneling(ServerPlayer player) {
        RepairSession session = player == null ? null : ACTIVE.get(player.getUUID());
        return session != null && session.channeling();
    }

    /** Shift and Right Click must remain held for Channeling to stay valid. */
    static boolean isChannelingSessionValid(
            ServerPlayer player, ServerLevel sessionLevel, BlockPos anvilPos, ItemStack targetStack) {
        return player != null
                && !player.isRemoved()
                && player.level() == sessionLevel
                && player.isShiftKeyDown()
                && player.getMainHandItem() == targetStack
                && isCandidate(player.getMainHandItem())
                && WellspringVesselService.isAlveusUnlocked(player)
                && WellspringVesselService.getPlayerUnlockedLevel(player) >= 1
                && LeylineEnchantment.countEligibleStacks(player) >= 1
                && isAnvilState(sessionLevel.getBlockState(anvilPos))
                && isWithinInteractionRange(player, anvilPos);
    }

    static boolean repairOneUnit(ServerPlayer player, BlockPos anvilPos, boolean channeling) {
        ItemStack target = player.getMainHandItem();
        if (!isCandidate(target) || target.getDamageValue() <= 0) {
            return false;
        }

        int countedStacks = LeylineEnchantment.countEligibleStacks(player);
        int durabilityPerUnit = 2 * (15 + countedStacks);
        int repaired = Math.min(target.getDamageValue(), durabilityPerUnit);

        LeylineSavedData bank = LeylineSavedData.get(player.level().getServer());
        if (!bank.spend(player.getUUID(), 1)) {
            return false;
        }

        target.setDamageValue(target.getDamageValue() - repaired);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();

        ServerLevel level = (ServerLevel) player.level();
        level.playSound(null, anvilPos, SoundEvents.ANVIL_USE,
                SoundSource.BLOCKS, 1.0F, channeling ? 0.9F : 1.0F);
        emitParticles(level, anvilPos);
        return true;
    }

    private static boolean isWithinInteractionRange(ServerPlayer player, BlockPos pos) {
        double reach = Math.max(0.0D, player.getAttributeValue(Attributes.BLOCK_INTERACTION_RANGE));
        Vec3 eye = player.getEyePosition();

        double closestX = Math.max(pos.getX(), Math.min(eye.x, pos.getX() + 1.0D));
        double closestY = Math.max(pos.getY(), Math.min(eye.y, pos.getY() + 1.0D));
        double closestZ = Math.max(pos.getZ(), Math.min(eye.z, pos.getZ() + 1.0D));
        double dx = eye.x - closestX;
        double dy = eye.y - closestY;
        double dz = eye.z - closestZ;
        return dx * dx + dy * dy + dz * dz <= reach * reach;
    }

    private static void emitParticles(ServerLevel level, BlockPos anvilPos) {
        level.sendParticles(ParticleTypes.LAVA,
                anvilPos.getX() + 0.5D, anvilPos.getY() + 1.05D, anvilPos.getZ() + 0.5D,
                1, 0.12D, 0.06D, 0.12D, 0.0D);
    }

    private static void playCompletionCue(ServerLevel level, BlockPos anvilPos) {
        level.playSound(null, anvilPos, SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.BLOCKS, 1.0F, 1.3F);
        level.sendParticles(ParticleTypes.ENCHANT,
                anvilPos.getX() + 0.5D, anvilPos.getY() + 1.05D, anvilPos.getZ() + 0.5D,
                6, 0.24D, 0.12D, 0.24D, 0.0D);
    }

    private static void failMissingTalent(ServerPlayer player, BlockPos pos) {
        fail(player, pos, "message.arcanevault.alveus.requires_unlock");
    }

    private static void failMissingWellspring(ServerPlayer player, BlockPos pos) {
        fail(player, pos, "message.arcanevault.alveus.requires_wellspring");
    }

    private static void failMissingLeyline(ServerPlayer player, BlockPos pos) {
        fail(player, pos, "message.arcanevault.alveus.requires_leyline");
    }

    private static void failAlreadyFull(ServerPlayer player, BlockPos pos) {
        fail(player, pos, "message.arcanevault.leyline.item_already_full");
    }

    private static void failInsufficientXp(ServerPlayer player, BlockPos pos) {
        fail(player, pos, "message.arcanevault.leyline.insufficient_xp");
    }

    private static void fail(ServerPlayer player, BlockPos pos, String messageKey) {
        player.sendOverlayMessage(Component.translatable(messageKey)
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFF7B7B))));
        player.level().playSound(null, pos, SoundEvents.ANVIL_LAND,
                SoundSource.BLOCKS, 0.7F, 1.1F);
    }

    private static final class RepairSession {
        private final BlockPos anvilPos;
        private final ServerLevel level;
        private final ItemStack targetStack;
        private boolean channeling;
        private long lastInputAt;
        private long lastPulseAt;

        private RepairSession(BlockPos anvilPos, ServerLevel level, ItemStack targetStack, long startedAt) {
            this.anvilPos = anvilPos;
            this.level = level;
            this.targetStack = targetStack;
            this.lastInputAt = startedAt;
            this.lastPulseAt = startedAt;
        }

        private BlockPos anvilPos() { return anvilPos; }
        private ServerLevel level() { return level; }
        private ItemStack targetStack() { return targetStack; }
        private boolean channeling() { return channeling; }
        private long lastInputAt() { return lastInputAt; }
        private long lastPulseAt() { return lastPulseAt; }
        private void setChanneling(boolean value) { channeling = value; }
        private void setLastInputAt(long tick) { lastInputAt = tick; }
        private void setLastPulseAt(long tick) { lastPulseAt = tick; }
    }
}
