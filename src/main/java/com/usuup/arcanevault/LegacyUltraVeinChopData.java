package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.fabricmc.loader.api.FabricLoader;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Read-only compatibility access to UltraVeinChop's existing per-dimension SavedData.
 *
 * These identifiers and codecs intentionally match UltraVeinChop 26.3 exactly.
 * ArcaneVault never marks either legacy data object dirty or rewrites its contents.
 */
final class LegacyUltraVeinChopData {
    private static final Codec<LegacyProtectedBlocks> PROTECTED_CODEC = Codec.LONG.listOf().xmap(
            LegacyProtectedBlocks::fromList,
            LegacyProtectedBlocks::toList
    );
    private static final SavedDataType<LegacyProtectedBlocks> PROTECTED_TYPE = new SavedDataType<>(
            Identifier.withDefaultNamespace("veinchop_player_blocks"),
            LegacyProtectedBlocks::new,
            PROTECTED_CODEC,
            null
    );

    private static final Codec<LegacyArea> AREA_CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.fieldOf("id").forGetter(LegacyArea::id),
            Codec.STRING.fieldOf("kind").forGetter(LegacyArea::kind),
            Codec.INT.fieldOf("x").forGetter(LegacyArea::x),
            Codec.INT.fieldOf("z").forGetter(LegacyArea::z),
            Codec.INT.optionalFieldOf("x2").forGetter(a -> a.x2() == a.x()
                    ? Optional.empty() : Optional.of(a.x2())),
            Codec.INT.optionalFieldOf("z2").forGetter(a -> a.z2() == a.z()
                    ? Optional.empty() : Optional.of(a.z2())),
            Codec.BOOL.optionalFieldOf("enabled", true).forGetter(LegacyArea::enabled)
    ).apply(instance, (id, kind, x, z, x2, z2, enabled) ->
            new LegacyArea(id, kind, x, z, x2.orElse(x), z2.orElse(z), enabled)));

    private static final Codec<LegacySafeAreas> SAFE_AREAS_CODEC = AREA_CODEC.listOf().xmap(
            LegacySafeAreas::new,
            LegacySafeAreas::areas
    );
    private static final SavedDataType<LegacySafeAreas> SAFE_AREAS_TYPE = new SavedDataType<>(
            Identifier.withDefaultNamespace("veinchop_safe_areas"),
            LegacySafeAreas::new,
            SAFE_AREAS_CODEC,
            null
    );

    private LegacyUltraVeinChopData() {}

    static boolean isProtectedTreeBlock(ServerLevel level, BlockPos pos) {
        if (FabricLoader.getInstance().isModLoaded("veinchop")) {
            return readFromInstalledLegacyMod("com.usuup.veinchop.ProtectedBlocksData", level, pos);
        }
        return level.getDataStorage().computeIfAbsent(PROTECTED_TYPE).contains(pos);
    }

    static boolean isInsideSafeArea(ServerLevel level, BlockPos pos) {
        if (FabricLoader.getInstance().isModLoaded("veinchop")) {
            return readFromInstalledLegacyMod("com.usuup.veinchop.SafeAreaData", level, pos);
        }
        return level.getDataStorage().computeIfAbsent(SAFE_AREAS_TYPE).contains(pos);
    }

    private static boolean readFromInstalledLegacyMod(String className, ServerLevel level, BlockPos pos) {
        try {
            Class<?> dataClass = Class.forName(className);
            Object data = dataClass.getMethod("get", ServerLevel.class).invoke(null, level);
            return (boolean) dataClass.getMethod("contains", BlockPos.class).invoke(data, pos);
        } catch (ReflectiveOperationException exception) {
            ArcaneVault.LOGGER.warn("Could not read existing UltraVeinChop protection data from {}", className,
                    exception);
            return false;
        }
    }

    private static final class LegacyProtectedBlocks extends SavedData {
        private final Set<Long> positions = new HashSet<>();

        private LegacyProtectedBlocks() {}

        private static LegacyProtectedBlocks fromList(List<Long> values) {
            LegacyProtectedBlocks data = new LegacyProtectedBlocks();
            data.positions.addAll(values);
            return data;
        }

        private List<Long> toList() {
            return new ArrayList<>(positions);
        }

        private boolean contains(BlockPos pos) {
            return positions.contains(pos.asLong());
        }

        private void addForGameTest(BlockPos pos) {
            if (positions.add(pos.asLong())) setDirty();
        }
    }

    private record LegacyArea(int id, String kind, int x, int z, int x2, int z2, boolean enabled) {
        private boolean contains(BlockPos pos) {
            if (!enabled) return false;
            if (kind.equals("CHUNK")) {
                return (pos.getX() >> 4) == x && (pos.getZ() >> 4) == z;
            }
            return pos.getX() >= Math.min(x, x2) && pos.getX() <= Math.max(x, x2)
                    && pos.getZ() >= Math.min(z, z2) && pos.getZ() <= Math.max(z, z2);
        }
    }

    private static final class LegacySafeAreas extends SavedData {
        private final List<LegacyArea> zones = new ArrayList<>();

        private LegacySafeAreas() {}

        private LegacySafeAreas(List<LegacyArea> values) {
            zones.addAll(values);
        }

        private List<LegacyArea> areas() {
            return List.copyOf(zones);
        }

        private boolean contains(BlockPos pos) {
            for (LegacyArea area : zones) if (area.contains(pos)) return true;
            return false;
        }

        private void addChunkForGameTest(int chunkX, int chunkZ) {
            zones.add(new LegacyArea(1, "CHUNK", chunkX, chunkZ, chunkX, chunkZ, true));
            setDirty();
        }
    }

    static void addProtectedBlockForGameTest(ServerLevel level, BlockPos pos) {
        level.getDataStorage().computeIfAbsent(PROTECTED_TYPE).addForGameTest(pos);
    }

    static void addSafeChunkForGameTest(ServerLevel level, int chunkX, int chunkZ) {
        level.getDataStorage().computeIfAbsent(SAFE_AREAS_TYPE).addChunkForGameTest(chunkX, chunkZ);
    }
}
