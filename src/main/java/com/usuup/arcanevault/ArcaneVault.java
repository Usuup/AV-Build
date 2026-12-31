package com.usuup.arcanevault;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Origin edition bootstrap.
 *
 * Origin registers enchantments, built-in mechanics, and the preserved Oathbound forging path. Legacy Talent/progression runtime remains inactive.
 */
public final class ArcaneVault implements ModInitializer {
    public static final String MOD_ID = "arcanevault";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        WellspringVesselItem.register(); // legacy item retained for existing saves/reference; its service is inactive.
        DamagedHeirloomItem.register();
        OathkeepersHeirloomItem.register();
        OathkeepersSigilItem.register();
        MagnetismItems.register();
        EnchantmentUpgradeItems.register();
        EnchantmentUpgradeCatalog.register();
        EnchantmentUpgradeMenu.register();
        EnchantmentUpgradeNetworking.register();
        PhotosynthesisService.register();
        GroundItemClumpService.register();

        ElytraEnchantments.register();
        TailwindTraderTrades.register();
        QuarryEnchantment.register();
        PreservationEnchantment.register();
        GlowcapService.register();
        EcholocatorService.register();
        MagnetismService.register();
        MagnetismLoot.register();
        ToolTalentsService.register();
        BroadworkService.register();

        LeylineItemFlexData.register();
        LeylineItemFlexCommands.register();
        LeylineNetworking.register();
        LeylineLoot.register();
        AlveusRepairService.register();

        OathstrikeSounds.register();
        OathstrikeService.register();
        OathstrikeNetworking.register();
        OathvolleyService.register();
        OathboundQuestNetworking.register();
        OathboundQuestService.register();
        OathboundRemnantService.register();
        OathkeeperFinalForgingService.register();
        OathkeeperStage3Service.register();

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            OathboundService.restoreSoulbound(player);
            OathkeeperStage3Service.onJoin(player);
            OathboundQuestService.syncPlayer(player);
            PenchantProgressIntegration.onPlayerJoin(player);
            ToolTalentsService.onJoin(player);
            BroadworkService.onJoin(player);
            PhotosynthesisService.onJoin(player);
            GlowcapService.onJoin(player);
            EcholocatorService.onJoin(player);
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            OathboundService.restoreSoulbound(newPlayer);
            OathkeeperStage3Service.onJoin(newPlayer);
            OathboundQuestService.syncPlayer(newPlayer);
            ToolTalentsService.onRespawn(newPlayer);
            BroadworkService.onRespawn(newPlayer);
            GlowcapService.onJoin(newPlayer);
            EcholocatorService.onJoin(newPlayer);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            AlveusRepairService.release(handler.getPlayer());
            OathstrikeService.onDisconnect(handler.getPlayer());
            OathkeeperStage3Service.onDisconnect(handler.getPlayer());
            OathboundQuestService.onDisconnect(handler.getPlayer());
            PenchantProgressIntegration.onPlayerDisconnect(handler.getPlayer());
            ToolTalentsService.onDisconnect(handler.getPlayer());
            BroadworkService.onDisconnect(handler.getPlayer());
            PhotosynthesisService.onDisconnect(handler.getPlayer());
            GlowcapService.onDisconnect(handler.getPlayer());
            EcholocatorService.onDisconnect(handler.getPlayer());
        });

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel serverLevel) {
                QuarryEnchantment.onBlockBroken(serverPlayer, serverLevel, pos, state);
            }
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamageTaken, damageTaken, blocked) -> {
            if (blocked) {
                PreservationEnchantment.onSuccessfulBlock(entity, source);
                if (entity instanceof ServerPlayer player) OathboundQuestService.onSuccessfulShieldBlock(player);
            }
        });

        LOGGER.info("ArcaneVault Origin initialized (enchantments and built-in mechanics; legacy Talent runtime inactive).");
    }
}
