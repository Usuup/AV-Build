package com.usuup.arcanevault;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class ArcaneVault implements ModInitializer {
    public static final String MOD_ID = "arcanevault";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        ResourceLoader.registerBuiltinPack(
                Identifier.fromNamespaceAndPath(MOD_ID, "talent_tree"),
                FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow(),
                Component.literal("ArcaneVault Talent Tree & Oathbound"),
                PackActivationType.DEFAULT_ENABLED
        );

        if (!ResourceLoader.registerBuiltinPack(
                Identifier.fromNamespaceAndPath(MOD_ID, "void_arena"),
                FabricLoader.getInstance().getModContainer(MOD_ID).orElseThrow(),
                Component.literal("ArcaneVault Dimensions (Void Arena & Dungeon)"),
                PackActivationType.ALWAYS_ENABLED
        )) {
            throw new IllegalStateException("Failed to register the required ArcaneVault dimensions data pack.");
        }

        TalentProgressSyncService.register();
        WellspringVesselItem.register();
        DamagedHeirloomItem.register();
        OathkeepersHeirloomItem.register();
        OathkeepersSigilItem.register();
        KarshaItem.register();
        FireballItem.register();
        MagnetismItems.register();
        WellspringVesselService.register();
        GroundItemClumpService.register();
        RiftvaultMenu.register();
        RiftvaultService.register();
        PhotosynthesisService.register();
        

        ElytraEnchantments.register();
        TailwindTraderTrades.register();
        QuarryEnchantment.register();
        PreservationEnchantment.register();
        GlowcapService.register();
        EcholocatorService.register();
        MagnetismService.register();
        MagnetismLoot.register();
        UtilityTalentProgressionService.register();
        ToolTalentsService.register();
        SmartMineSelectorService.register();
        BroadworkService.register();
        LeylineItemFlexData.register();
        LeylineItemFlexCommands.register();
        LeylineNetworking.register();
        LeylineLoot.register();
        AlveusRepairService.register();
        OathstrikeSounds.register();
        OathstrikeService.register();
        OathstrikeProgressionService.register();
        OathstrikeNetworking.register();
        OathvolleyService.register();
        OathboundQuestNetworking.register();
        OathboundQuestService.register();
        OathboundRemnantService.register();
        VoidArenaService.register();
        DungeonEffects.register();
        DungeonAtmosphereService.register();
        DungeonService.register();
        DungeonRecoveryService.register();
        DungeonResetService.register();
        DungeonBlockProtectionService.register();
        DungeonSafeAreaService.register();
        DungeonMobService.register();
        DungeonSessionService.register();
        SanctuaryService.register();
        OathkeeperFinalForgingService.register();
        OathkeeperStage3Service.register();

        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            OathboundService.restoreSoulbound(player);
            KarshaService.onPlayerJoin(player);
            OathkeeperStage3Service.onJoin(player);

            OathboundQuestService.syncPlayer(player);
            OathstrikeProgressionService.syncPlayer(player);
            PenchantProgressIntegration.onPlayerJoin(player);
            ToolTalentsService.onJoin(player);
            SmartMineSelectorService.onJoin(player);
            BroadworkService.onJoin(player);
            RiftvaultService.onJoin(player);
            PhotosynthesisService.onJoin(player);
            TalentProgressSyncService.syncPlayer(player);
            Identifier rootId = Identifier.fromNamespaceAndPath(MOD_ID, "talent_tree/root");
            AdvancementHolder root = server.getAdvancements().get(rootId);
            if (root != null) {
                player.getAdvancements().award(root, "unimplemented");
            }
        });

        ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            OathboundService.restoreSoulbound(newPlayer);
            OathkeeperStage3Service.onJoin(newPlayer);
            OathboundQuestService.syncPlayer(newPlayer);
            OathstrikeProgressionService.syncPlayer(newPlayer);
            SmartMineSelectorService.onRespawn(newPlayer);
            BroadworkService.onRespawn(newPlayer);
            RiftvaultService.onJoin(newPlayer);
            DungeonService.onRespawn(oldPlayer, newPlayer);
            TalentProgressSyncService.syncPlayer(newPlayer);
        });

        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            AlveusRepairService.release(handler.getPlayer());
            OathstrikeService.onDisconnect(handler.getPlayer());
            DungeonResetService.onDisconnect(handler.getPlayer());
            DungeonService.onDisconnect(handler.getPlayer());
            DungeonAtmosphereService.onDisconnect(handler.getPlayer());
            DungeonSafeAreaService.onDisconnect(handler.getPlayer());
            DungeonProgressionService.onDisconnect(handler.getPlayer());
            OathstrikeProgressionService.onDisconnect(handler.getPlayer());
            OathkeeperStage3Service.onDisconnect(handler.getPlayer());
            OathvolleyService.onDisconnect(handler.getPlayer());
            OathboundQuestService.onDisconnect(handler.getPlayer());
            PenchantProgressIntegration.onPlayerDisconnect(handler.getPlayer());
            ToolTalentsService.onDisconnect(handler.getPlayer());
            SmartMineSelectorService.onDisconnect(handler.getPlayer());
            BroadworkService.onDisconnect(handler.getPlayer());
            PhotosynthesisService.onDisconnect(handler.getPlayer());
        });

        PlayerBlockBreakEvents.AFTER.register((level, player, pos, state, blockEntity) -> {
            if (player instanceof ServerPlayer serverPlayer
                    && level instanceof ServerLevel serverLevel) {
                QuarryEnchantment.onBlockBroken(serverPlayer, serverLevel, pos, state);
            }
        });

        ServerLivingEntityEvents.AFTER_DAMAGE.register(
                (entity, source, baseDamageTaken, damageTaken, blocked) -> {
                    if (blocked) {
                        PreservationEnchantment.onSuccessfulBlock(entity, source);
                        if (entity instanceof ServerPlayer player) OathboundQuestService.onSuccessfulShieldBlock(player);
                    }
                });


        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            GlowcapService.onJoin(handler.getPlayer());
            EcholocatorService.onJoin(handler.getPlayer());
        });
        net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            GlowcapService.onDisconnect(handler.getPlayer());
            EcholocatorService.onDisconnect(handler.getPlayer());
        });
        net.fabricmc.fabric.api.entity.event.v1.ServerPlayerEvents.AFTER_RESPAWN.register((oldPlayer, newPlayer, alive) -> {
            GlowcapService.onJoin(newPlayer);
            EcholocatorService.onJoin(newPlayer);
        });
        LOGGER.info("ArcaneVault initialized (ground item clumps, Riftvault, Wellspring, Photosynthesis, Leyline, Alveus, Glowcap, Echolocator, Bastion, Magnetism, Timber, Harvester, Veinminer, Smart Mine Selector, Broadwork, Oathstrike, Oathbound Stages 1-4, Void Arena, Dungeon).");
    }
}
