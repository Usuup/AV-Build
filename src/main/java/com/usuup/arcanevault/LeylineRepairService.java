package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Server-authoritative Leyline Active Repair for registered damageable items.
 */
public final class LeylineRepairService {
    private static final ResourceKey<Enchantment> UNBREAKING = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath("minecraft", "unbreaking")
    );

    private static final int INPUT_COOLDOWN_TICKS = 10;
    private static final int CHANNEL_START_DELAY_TICKS = 10;
    private static final int CHANNEL_INTERVAL_TICKS = 2;

    private static final Map<UUID, RepairSession> ACTIVE = new HashMap<>();
    private static final Map<UUID, Long> LAST_START = new HashMap<>();

    private LeylineRepairService() {
    }

    public static void register() {
        UseBlockCallback.EVENT.register(LeylineRepairService::onUseBlock);
        ServerTickEvents.END_SERVER_TICK.register(LeylineRepairService::tick);
    }

    public static boolean isCandidate(ItemStack stack) {
        return LeylineEnchantment.isEligibleLeylineStack(stack) && hasUnbreaking(stack);
    }

    private static boolean hasUnbreaking(ItemStack stack) {
        if (stack == null || stack.isEmpty()) {
            return false;
        }
        ItemEnchantments enchantments = stack.getOrDefault(
                net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                ItemEnchantments.EMPTY);
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(UNBREAKING) && enchantments.getLevel(holder) >= 1) {
                return true;
            }
        }
        return false;
    }

    private static InteractionResult onUseBlock(
            net.minecraft.world.entity.player.Player player,
            Level level,
            InteractionHand hand,
            net.minecraft.world.phys.BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND
                || !player.isShiftKeyDown()
                || !isAnvilState(level.getBlockState(hit.getBlockPos()))
                || !isCandidate(player.getMainHandItem())) {
            return InteractionResult.PASS;
        }

        // Shift is required only for this initial activation. The client tracks
        // the right mouse button and sends a release payload when it is released.
        if (!level.isClientSide() && player instanceof ServerPlayer serverPlayer) {
            begin(serverPlayer, hit.getBlockPos());
        }
        return InteractionResult.SUCCESS;
    }

    public static boolean isAnvilState(BlockState state) {
        return state.is(Blocks.ANVIL)
                || state.is(Blocks.CHIPPED_ANVIL)
                || state.is(Blocks.DAMAGED_ANVIL);
    }

    private static void begin(ServerPlayer player, BlockPos pos) {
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

        // Validation priority: item/enchant -> reach -> durability -> bank.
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

        // A completed Single Tap does not start Channeling and therefore has no
        // Channeling completion cue.
        if (target.getDamageValue() > 0) {
            ACTIVE.put(id, new RepairSession(
                    pos.immutable(), (ServerLevel) player.level(), target, gameTime, gameTime));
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
            long rightClickHeldTicks = gameTime - session.startedAt();
            if (rightClickHeldTicks < CHANNEL_START_DELAY_TICKS
                    || gameTime - session.lastPulseAt() < CHANNEL_INTERVAL_TICKS) {
                continue;
            }

            ItemStack target = player.getMainHandItem();
            if (target.getDamageValue() <= 0) {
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

    public static void release(ServerPlayer player) {
        if (player != null) {
            ACTIVE.remove(player.getUUID());
        }
    }

    /**
     * The ACTIVE session exists only while the client has not sent the
     * right-button release payload. Shift is intentionally not part of this
     * check: it is an activation modifier, not the Channeling input.
     */
    static boolean isChannelingSessionValid(
            ServerPlayer player, ServerLevel sessionLevel, BlockPos anvilPos, ItemStack targetStack) {
        return player != null
                && !player.isRemoved()
                && player.level() == sessionLevel
                && player.getMainHandItem() == targetStack
                && isCandidate(player.getMainHandItem())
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
            // During Channeling the depleted bank ends the session without another unit.
            return false;
        }

        target.setDamageValue(target.getDamageValue() - repaired);
        player.getInventory().setChanged();
        player.containerMenu.broadcastChanges();

        ServerLevel level = (ServerLevel) player.level();
        if (channeling) {
            level.playSound(null, anvilPos, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
            emitParticles(level, anvilPos, true);
        } else {
            level.playSound(null, anvilPos, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 1.0F, 1.0F);
            emitParticles(level, anvilPos, false);
        }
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

    private static void emitParticles(ServerLevel level, BlockPos anvilPos, boolean channeling) {
        double x = anvilPos.getX() + 0.5D;
        double y = anvilPos.getY() + 1.05D;
        double z = anvilPos.getZ() + 0.5D;
        level.sendParticles(ParticleTypes.LAVA, x, y, z, 1, 0.12D, 0.06D, 0.12D, 0.0D);
        if (channeling) {
            level.sendParticles(ParticleTypes.SMALL_FLAME, x, y, z, 1, 0.16D, 0.08D, 0.16D, 0.0D);
        }
    }

    private static void playCompletionCue(ServerLevel level, BlockPos anvilPos) {
        level.playSound(null, anvilPos, SoundEvents.AMETHYST_BLOCK_RESONATE,
                SoundSource.BLOCKS, 1.0F, 1.3F);
        level.sendParticles(ParticleTypes.ENCHANT,
                anvilPos.getX() + 0.5D, anvilPos.getY() + 1.05D, anvilPos.getZ() + 0.5D,
                6, 0.24D, 0.12D, 0.24D, 0.0D);
    }

    private static void failAlreadyFull(ServerPlayer player, BlockPos pos) {
        player.sendOverlayMessage(Component.translatable(
                        "message.arcanevault.leyline.item_already_full")
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0x55FF55))));
        player.level().playSound(null, pos, SoundEvents.ANVIL_LAND,
                SoundSource.BLOCKS, 0.4F, 1.45F);
    }

    private static void failInsufficientXp(ServerPlayer player, BlockPos pos) {
        player.sendOverlayMessage(Component.translatable(
                        "message.arcanevault.leyline.insufficient_xp")
                .setStyle(Style.EMPTY.withColor(TextColor.fromRgb(0xFF5555))));
        player.level().playSound(null, pos, SoundEvents.WITHER_BREAK_BLOCK,
                SoundSource.BLOCKS, 0.35F, 1.0F);
    }

    private static final class RepairSession {
        private final BlockPos anvilPos;
        private final ServerLevel level;
        private final ItemStack targetStack;
        private final long startedAt;
        private long lastPulseAt;

        private RepairSession(
                BlockPos anvilPos, ServerLevel level, ItemStack targetStack,
                long startedAt, long lastPulseAt) {
            this.anvilPos = anvilPos;
            this.level = level;
            this.targetStack = targetStack;
            this.startedAt = startedAt;
            this.lastPulseAt = lastPulseAt;
        }

        private BlockPos anvilPos() {
            return anvilPos;
        }

        private ServerLevel level() {
            return level;
        }

        private ItemStack targetStack() {
            return targetStack;
        }

        private long startedAt() {
            return startedAt;
        }

        private long lastPulseAt() {
            return lastPulseAt;
        }

        private void setLastPulseAt(long tick) {
            lastPulseAt = tick;
        }
    }
}
