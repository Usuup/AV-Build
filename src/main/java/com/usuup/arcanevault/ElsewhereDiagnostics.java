package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;

/** Structured diagnostics for Elsewhere dimension and player lifecycle. */
public final class ElsewhereDiagnostics {
    private static final String LOG = "[ArcaneVault/Elsewhere]";

    private ElsewhereDiagnostics() {}

    public static void onDimensionLoaded(MinecraftServer server) {
        var stemRegistry = server.registryAccess().lookupOrThrow(Registries.LEVEL_STEM);
        boolean elsewhereStemPresent = stemRegistry.getValue(ElsewhereContent.ELSEWHERE_STEM_KEY) != null;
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
        String expectedBiome = ElsewhereContent.BASALT_DELTAS_BIOME_KEY.identifier().toString();
        boolean matches = expectedBiome.equals(playerBiome) && expectedBiome.equals(originBiome);
        ArcaneVault.LOGGER.info("{} {} dimension_key={} player_pos=({}, {}, {}) player_biome={} biome_at_0_64_0={} sesuai={}",
                LOG, event, level.dimension().toString(), playerPos.getX(), playerPos.getY(),
                playerPos.getZ(), playerBiome, originBiome, matches);
        if (!matches) {
            ArcaneVault.LOGGER.warn("{} biome_validation_failed dimension_key={} expected={} player_biome={} origin_biome={}",
                    LOG, level.dimension().toString(), ElsewhereContent.BASALT_DELTAS_BIOME_KEY.identifier().toString(), playerBiome, originBiome);
        }
    }

    private static String biomeKey(ServerLevel level, BlockPos pos) {
        return level.getBiome(pos).unwrapKey().map(key -> key.identifier().toString()).orElse("unregistered");
    }
}
