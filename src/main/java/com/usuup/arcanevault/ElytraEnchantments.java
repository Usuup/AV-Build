package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Server-authoritative movement effects for the Elytra enchantments.
 *
 * Both enchantments are data-driven registry entries. This class only handles
 * their active gameplay effects and deliberately does not depend on Penchant's
 * Java API, so Penchant remains an optional integration.
 */
public final class ElytraEnchantments {
    private static final ResourceKey<Enchantment> THERMAL_GLIDE = enchantmentKey("thermal_glide");
    private static final ResourceKey<Enchantment> TAILWIND = enchantmentKey("tailwind");
    private static final TagKey<Block> THERMAL_SOURCES = TagKey.create(
            Registries.BLOCK,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "thermal_sources")
    );

    private static final long PLAYER_PROCESS_INTERVAL = 5L;
    private static final long THERMAL_CHECK_INTERVAL = 10L;
    private static final long TAILWIND_FEEDBACK_INTERVAL = 6L;

    private static final int THERMAL_SCAN_RADIUS = 10;
    private static final int THERMAL_SCAN_RADIUS_SQUARED = THERMAL_SCAN_RADIUS * THERMAL_SCAN_RADIUS;
    private static final List<ThermalOffset> THERMAL_SCAN_OFFSETS = createThermalScanOffsets();
    private static final double THERMAL_VERTICAL_IMPULSE = 0.025D;
    private static final double THERMAL_MAX_VERTICAL_SPEED = 0.12D;

    private static final double TAILWIND_MIN_HORIZONTAL_SPEED = 0.40D;
    private static final double TAILWIND_MAX_HORIZONTAL_SPEED = 2.15D;
    private static final double TAILWIND_ALIGNMENT_COSINE = Math.cos(Math.toRadians(25.0D));
    private static final double TAILWIND_IMPULSE = 0.0125D;

    private ElytraEnchantments() {
    }

    private static ResourceKey<Enchantment> enchantmentKey(String path) {
        return ResourceKey.create(
                Registries.ENCHANTMENT,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, path)
        );
    }

    public static void register() {
        ServerTickEvents.END_LEVEL_TICK.register(ElytraEnchantments::onEndWorldTick);
    }

    private static void onEndWorldTick(ServerLevel level) {
        long gameTime = level.getGameTime();
        for (ServerPlayer player : level.players()) {
            processPlayer(level, player, gameTime);
        }
    }

    /**
     * Runs the exact server-side Elytra enchantment logic for one player.
     * Package-private so the in-world GameTests can exercise the production path.
     */
    static void processPlayer(ServerLevel level, ServerPlayer player, long gameTime) {
        if (player.isRemoved() || !player.isFallFlying()) {
            return;
        }

        ItemStack chestItem = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chestItem.isEmpty() || !chestItem.is(Items.ELYTRA)) {
            return;
        }

        int thermalLevel = getEnchantmentLevel(chestItem, THERMAL_GLIDE);
        if (gameTime % THERMAL_CHECK_INTERVAL == 0L
                && thermalLevel > 0
                && hasNearbyThermalSource(level, player.blockPosition())) {
            applyThermalGlide(level, player, thermalLevel);
        }

        int tailwindLevel = getEnchantmentLevel(chestItem, TAILWIND);
        if (tailwindLevel > 0) {
            applyTailwind(level, player, gameTime, tailwindLevel);
        }
    }

    private static int getEnchantmentLevel(ItemStack stack, ResourceKey<Enchantment> key) {
        ItemEnchantments enchantments = stack.getOrDefault(
                DataComponents.ENCHANTMENTS,
                ItemEnchantments.EMPTY
        );

        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(key)) {
                return enchantments.getLevel(holder);
            }
        }

        return 0;
    }

    /**
     * Checks only already-loaded block positions. This must never load a
     * neighboring chunk just to determine whether the Elytra is near heat.
     */
    private static List<ThermalOffset> createThermalScanOffsets() {
        List<ThermalOffset> offsets = new ArrayList<>();

        for (int x = -THERMAL_SCAN_RADIUS; x <= THERMAL_SCAN_RADIUS; x++) {
            for (int y = -THERMAL_SCAN_RADIUS; y <= THERMAL_SCAN_RADIUS; y++) {
                for (int z = -THERMAL_SCAN_RADIUS; z <= THERMAL_SCAN_RADIUS; z++) {
                    int distanceSquared = x * x + y * y + z * z;
                    if (distanceSquared <= THERMAL_SCAN_RADIUS_SQUARED) {
                        offsets.add(new ThermalOffset(x, y, z, distanceSquared));
                    }
                }
            }
        }

        // Check nearby blocks first so common positive cases can exit early.
        offsets.sort(Comparator.comparingInt(ThermalOffset::distanceSquared));
        return List.copyOf(offsets);
    }

    private static boolean hasNearbyThermalSource(ServerLevel level, BlockPos center) {
        for (ThermalOffset offset : THERMAL_SCAN_OFFSETS) {
            BlockPos candidate = center.offset(offset.x(), offset.y(), offset.z());
            if (!level.hasChunkAt(candidate)) {
                continue;
            }

            if (level.getBlockState(candidate).is(THERMAL_SOURCES)) {
                return true;
            }
        }

        return false;
    }

    /**
     * Adds a small upward impulse near lava, fire, soul fire, or magma.
     * The effect is intentionally gradual and capped, so it assists a glide
     * rather than launching the player into the air.
     */
    private static void applyThermalGlide(ServerLevel level, ServerPlayer player, int enchantmentLevel) {
        int tier = Math.max(1, Math.min(3, enchantmentLevel));
        double maxVerticalSpeed = THERMAL_MAX_VERTICAL_SPEED + 0.02D * (tier - 1);
        double impulse = THERMAL_VERTICAL_IMPULSE + 0.005D * (tier - 1);
        Vec3 velocity = player.getDeltaMovement();
        if (velocity.y < maxVerticalSpeed) {
            double nextVerticalSpeed = Math.min(
                    maxVerticalSpeed,
                    velocity.y + impulse
            );
            player.setDeltaMovement(velocity.x, nextVerticalSpeed, velocity.z);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }

        // This method is called only after the Elytra, gliding, enchantment,
        // interval, and thermal-radius checks all pass. Emit one clear cue for
        // every activation, even when the vertical-speed cap blocks extra lift.
        level.sendParticles(
                player,
                ParticleTypes.CLOUD,
                false,
                true,
                player.getX(),
                player.getY() - 0.25D,
                player.getZ(),
                1,
                0.12D,
                0.08D,
                0.12D,
                0.01D
        );
    }

    /**
     * Tailwind checks horizontal glide alignment every tick so its Cloud
     * feedback can run every six ticks. The velocity impulse is throttled to
     * the existing five-tick movement interval. Alignment is within 25 degrees
     * of horizontal look, and the impulse follows the current movement vector.
     */
    private static void applyTailwind(ServerLevel level, ServerPlayer player, long gameTime, int enchantmentLevel) {
        int tier = Math.max(1, Math.min(3, enchantmentLevel));
        double maxHorizontalSpeed = TAILWIND_MAX_HORIZONTAL_SPEED + 0.15D * (tier - 1);
        double impulse = TAILWIND_IMPULSE + 0.0025D * (tier - 1);
        Vec3 velocity = player.getDeltaMovement();
        Vec3 horizontalVelocity = new Vec3(velocity.x, 0.0D, velocity.z);
        double speed = horizontalVelocity.length();

        if (speed < TAILWIND_MIN_HORIZONTAL_SPEED
                || speed >= maxHorizontalSpeed) {
            return;
        }

        Vec3 lookVector = player.getLookAngle();
        Vec3 horizontalLook = new Vec3(lookVector.x, 0.0D, lookVector.z);
        double lookLength = horizontalLook.length();
        if (lookLength < 1.0E-4D) {
            return;
        }

        Vec3 lookDirection = horizontalLook.scale(1.0D / lookLength);
        Vec3 flightDirection = horizontalVelocity.scale(1.0D / speed);
        double alignment = flightDirection.dot(lookDirection);
        if (alignment < TAILWIND_ALIGNMENT_COSINE) {
            return;
        }

        if (gameTime % PLAYER_PROCESS_INTERVAL == 0L) {
            Vec3 boostedVelocity = horizontalVelocity.add(flightDirection.scale(impulse));
            double boostedSpeed = boostedVelocity.length();
            if (boostedSpeed > maxHorizontalSpeed) {
                boostedVelocity = boostedVelocity.scale(maxHorizontalSpeed / boostedSpeed);
            }

            player.setDeltaMovement(boostedVelocity.x, velocity.y, boostedVelocity.z);
            player.connection.send(new ClientboundSetEntityMotionPacket(player));
        }

        if (gameTime % TAILWIND_FEEDBACK_INTERVAL == 0L) {
            level.sendParticles(
                    player,
                    ParticleTypes.CLOUD,
                    false,
                    true,
                    player.getX() - flightDirection.x * 0.65D,
                    player.getY() + 0.15D,
                    player.getZ() - flightDirection.z * 0.65D,
                    1,
                    0.06D,
                    0.06D,
                    0.06D,
                    0.005D
            );
        }
    }

    private record ThermalOffset(int x, int y, int z, int distanceSquared) {
    }
}
