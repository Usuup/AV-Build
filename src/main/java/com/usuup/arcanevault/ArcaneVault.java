package com.usuup.arcanevault;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityWorldChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Origin 1.0.0: vanilla enchantment progression, with no Quest, boss, or Talent runtime. */
public final class ArcaneVault implements ModInitializer {
    public static final String MOD_ID = "arcanevault";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        // Keep legacy item registry IDs loadable for existing worlds; their
        // old progression services and acquisition routes remain disabled.
        ElsewhereContent.register();
        ElsewhereReplicationService.register();
        WellspringVesselItem.register();
        MagnetismItems.register();

        PhotosynthesisService.register();
        GroundItemClumpService.register();

        ElytraEnchantments.register();
        TailwindTraderTrades.register();
        QuarryEnchantment.register();
        PreservationEnchantment.register();
        GlowcapService.register();
        EcholocatorService.register();
        MagnetismService.register();
        SmartMineSelectorService.register();
        BroadworkService.register();
        // These are always-on Origin tool mechanics, not Talent Tree unlocks.
        ToolTalentsService.register();

        LeylineItemFlexData.register();
        LeylineItemFlexCommands.register();
        LeylineNetworking.register();
        LeylineLoot.register();
        AlveusRepairService.register();

        ParryParticles.register();
        OathstrikeSounds.register();
        OathstrikeService.register();
        OathstrikeNetworking.register();
        OathvolleyService.register();

        ServerLifecycleEvents.SERVER_STARTED.register(server -> ElsewhereDiagnostics.onDimensionLoaded(server));
        ServerEntityWorldChangeEvents.AFTER_PLAYER_CHANGE_WORLD.register((player, origin, destination) ->
                ElsewhereDiagnostics.onPlayerDimensionChanged(player, destination));

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ElsewhereDiagnostics.onPlayerJoin(handler.getPlayer());
            ServerPlayer player = handler.getPlayer();
            PenchantProgressIntegration.onPlayerJoin(player);
            SmartMineSelectorService.onJoin(player);
            BroadworkService.onJoin(player);
            ToolTalentsService.onJoin(player);
            PhotosynthesisService.onJoin(player);
            GlowcapService.onJoin(player);
            EcholocatorService.onJoin(player);
        });
        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            SmartMineSelectorService.onRespawn(newPlayer);
            BroadworkService.onRespawn(newPlayer);
            GlowcapService.onJoin(newPlayer);
            EcholocatorService.onJoin(newPlayer);
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            AlveusRepairService.release(handler.getPlayer());
            OathstrikeService.onDisconnect(handler.getPlayer());
            PenchantProgressIntegration.onPlayerDisconnect(handler.getPlayer());
            SmartMineSelectorService.onDisconnect(handler.getPlayer());
            BroadworkService.onDisconnect(handler.getPlayer());
            ToolTalentsService.onDisconnect(handler.getPlayer());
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
            if (blocked) PreservationEnchantment.onSuccessfulBlock(entity, source);
        });
        LOGGER.info("ArcaneVault Origin 1.0.0 initialized (vanilla enchantment progression; no Quest, boss, or Talent runtime).");
    }
}
