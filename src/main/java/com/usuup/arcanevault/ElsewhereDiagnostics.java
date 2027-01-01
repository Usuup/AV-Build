package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;

/** Structured diagnostics for Elsewhere dimension and player lifecycle. */
public final class ElsewhereDiagnostics {
    private static final String LOG = "[ArcaneVault/Elsewhere]";
    private static final ResourceKey<Biome> EXPECTED_BIOME = ResourceKey.create(
            Registries.BIOME,
            net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "basalt_deltas")
    );

    private ElsewhereDiagnostics() {}

    public static void onDimensionLoaded(MinecraftServer server) {
        var packRepository = server.getPackRepository();
        var availablePacks = packRepository.getAvailableIds();
        var selectedPacks = packRepository.getSelectedIds();
        boolean elsewherePackAvailable = availablePacks.stream().anyMatch(id -> id.contains("elsewhere"));
        boolean elsewherePackSelected = selectedPacks.stream().anyMatch(id -> id.contains("elsewhere"));
        ArcaneVault.LOGGER.info("{} datapack_state elsewhere_available={} elsewhere_selected={} available_ids={} selected_ids={}",
                LOG, elsewherePackAvailable, elsewherePackSelected, availablePacks, selectedPacks);
        var resourceManager = server.getServerResources().resourceManager();
        boolean dimensionResourcePresent = resourceManager.getResource(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dimension/elsewhere.json")
        ).isPresent();
        boolean normalPresetResourcePresent = resourceManager.getResource(
                net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft", "worldgen/world_preset/normal.json")
        ).isPresent();
        ArcaneVault.LOGGER.info("{} resource_state dimension_json_present={} normal_preset_json_present={} namespaces={}",
                LOG, dimensionResourcePresent, normalPresetResourcePresent, resourceManager.getNamespaces());

        var stemRegistry = server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM);
        var elsewhereStemKey = ResourceKey.create(
                Registries.LEVEL_STEM,
                net.minecraft.resources.Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere")
        );
        boolean elsewhereStemPresent = stemRegistry.getValue(elsewhereStemKey) != null;
        boolean elsewhereLevelPresent = server.levelKeys().contains(ElsewhereContent.ELSEWHERE_KEY);
        ArcaneVault.LOGGER.info("{} dimension_registry_state level_stem_present={} server_level_present={} stem_keys={} level_keys={}",
                LOG, elsewhereStemPresent, elsewhereLevelPresent, stemRegistry.keySet(), server.levelKeys());

        ServerLevel level = server.getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (level == null) {
            ArcaneVault.LOGGER.warn("{} dimension_loaded registry_key={} available=false",
                    LOG, ElsewhereContent.ELSEWHERE_KEY.toString());
            return;
        }
        logBiome("dimension_loaded", level, new BlockPos(0, 64, 0));
    }

    public static void onPlayerJoin(ServerPlayer player) {
        if (player.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            logBiome("player_joined", (ServerLevel) player.level(), player.blockPosition());
        }
    }

    public static void onPlayerDimensionChanged(ServerPlayer player, ServerLevel destination) {
        if (destination.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            logBiome("player_entered", destination, player.blockPosition());
        }
    }

    private static void logBiome(String event, ServerLevel level, BlockPos playerPos) {
        String playerBiome = biomeKey(level, playerPos);
        String originBiome = biomeKey(level, new BlockPos(0, 64, 0));
        boolean matches = EXPECTED_BIOME.toString().equals(playerBiome)
                && EXPECTED_BIOME.toString().equals(originBiome);
        ArcaneVault.LOGGER.info("{} {} dimension_key={} player_pos=({}, {}, {}) player_biome={} biome_at_0_64_0={} sesuai={}",
                LOG, event, level.dimension().toString(), playerPos.getX(), playerPos.getY(),
                playerPos.getZ(), playerBiome, originBiome, matches);
        if (!matches) {
            ArcaneVault.LOGGER.warn("{} biome_validation_failed dimension_key={} expected={} player_biome={} origin_biome={}",
                    LOG, level.dimension().toString(), EXPECTED_BIOME.toString(), playerBiome, originBiome);
        }
    }

    private static String biomeKey(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().map(key -> key.toString()).orElse("unregistered");
    }
}
