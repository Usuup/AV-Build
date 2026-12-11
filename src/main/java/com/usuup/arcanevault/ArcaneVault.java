package com.usuup.arcanevault;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ArcaneVault implements ModInitializer {
    public static final String MOD_ID = "arcanevault";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ElytraEnchantments.register();
        TailwindTraderTrades.register();
        QuarryEnchantment.register();
        PreservationEnchantment.register();
        LeylineItemFlexData.register();
        LeylineItemFlexCommands.register();
        LeylineNetworking.register();
        LeylineLoot.register();
        LeylineRepairService.register();

        // Unlock the vanilla Talent Tree tab when a player joins the world.
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            ResourceLocation rootId = ResourceLocation.fromNamespaceAndPath(MOD_ID, "talent_tree/root");
            AdvancementHolder root = server.getAdvancements().get(rootId);
            if (root != null) {
                player.getAdvancements().award(root, "unimplemented");
            }
        });

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
                QuarryEnchantment.onBlockBroken(serverPlayer, serverLevel, pos, state);
            }
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                (entity, source, baseDamageTaken, damageTaken, blocked) -> {
                    if (entity instanceof ServerPlayer player && blocked) {
                        PreservationEnchantment.onSuccessfulBlock(player);
                    }
                });

        LOGGER.info("ArcaneVault initialized (Thermal Glide, Tailwind, Quarry, Preservation, Leyline).");
    }
}
