package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/**
 * Server-authoritative Shield support for Preservation.
 * Raising a Preservation Shield maintains Speed I; a successful block grants
 * level-matched Resistance and Absorption for two seconds.
 */
public final class PreservationEnchantment {
    private static final ResourceKey<Enchantment> PRESERVATION = ResourceKey.create(
            Registries.ENCHANTMENT,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "preservation")
    );
    private static final int EFFECT_DURATION_TICKS = 40;
    private static final int SPEED_REFRESH_THRESHOLD_TICKS = EFFECT_DURATION_TICKS / 2;

    private PreservationEnchantment() {
    }

    public static void register() {
        ServerTickEvents.END_SERVER_TICK.register(PreservationEnchantment::onEndServerTick);
    }

    private static void onEndServerTick(MinecraftServer server) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            tickPlayer(player);
        }
    }

    /**
     * Keeps Speed I active while the player is actively using a Preservation Shield.
     * Refreshing at half duration avoids sending an effect update every server tick.
     */
    static void tickPlayer(ServerPlayer player) {
        if (player == null || player.isRemoved() || !player.isUsingItem()) {
            return;
        }

        ItemStack activeStack = player.getUseItem();
        if (getPreservationLevel(activeStack) <= 0) {
            return;
        }

        MobEffectInstance currentSpeed = player.getEffect(MobEffects.SPEED);
        if (currentSpeed != null
                && (currentSpeed.getAmplifier() > 0
                || currentSpeed.getDuration() > SPEED_REFRESH_THRESHOLD_TICKS)) {
            return;
        }

        refreshUnlessStronger(player, MobEffects.SPEED, 0);
    }

    static void onSuccessfulBlock(ServerPlayer player) {
        if (player == null || player.isRemoved()) {
            return;
        }
        applyForSuccessfulBlock(player, player.getUseItem());
    }

    static void applyForSuccessfulBlock(ServerPlayer player, ItemStack blockingStack) {
        if (player == null || player.isRemoved()) {
            return;
        }

        int level = getPreservationLevel(blockingStack);
        if (level <= 0) {
            return;
        }

        int amplifier = level - 1;
        refreshUnlessStronger(player, MobEffects.RESISTANCE, amplifier);
        refreshUnlessStronger(player, MobEffects.ABSORPTION, amplifier);
    }

    private static int getPreservationLevel(ItemStack shield) {
        if (shield == null || shield.isEmpty() || !shield.is(Items.SHIELD)) {
            return 0;
        }

        ItemEnchantments enchantments = shield.getOrDefault(
                DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        for (Holder<Enchantment> holder : enchantments.keySet()) {
            if (holder.is(PRESERVATION)) {
                return Math.min(3, enchantments.getLevel(holder));
            }
        }
        return 0;
    }

    private static void refreshUnlessStronger(
            ServerPlayer player, Holder<MobEffect> effect, int amplifier) {
        MobEffectInstance current = player.getEffect(effect);
        if (current != null && (current.getAmplifier() > amplifier
                || (current.getAmplifier() == amplifier
                && current.getDuration() > EFFECT_DURATION_TICKS))) {
            return;
        }
        if (current != null) {
            player.removeEffect(effect);
        }
        player.addEffect(new MobEffectInstance(effect, EFFECT_DURATION_TICKS, amplifier));
    }
}
