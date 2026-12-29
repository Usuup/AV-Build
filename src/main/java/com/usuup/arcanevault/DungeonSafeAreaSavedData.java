package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.AABB;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Persistent records for owner-authored regular Safe Areas. Records survive Dungeon session resets. */
public final class DungeonSafeAreaSavedData extends SavedData {
    public record AreaRecord(int originX, int originY, int originZ, int sizeX, int sizeY, int sizeZ,
                             List<Long> trapdoors, List<Long> campfires, List<Long> exits,
                             List<Long> copperChests, List<Long> oxidizedCopperChests) {
        private static final Codec<AreaRecord> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.INT.fieldOf("origin_x").forGetter(AreaRecord::originX),
                Codec.INT.fieldOf("origin_y").forGetter(AreaRecord::originY),
                Codec.INT.fieldOf("origin_z").forGetter(AreaRecord::originZ),
                Codec.INT.fieldOf("size_x").forGetter(AreaRecord::sizeX),
                Codec.INT.fieldOf("size_y").forGetter(AreaRecord::sizeY),
                Codec.INT.fieldOf("size_z").forGetter(AreaRecord::sizeZ),
                Codec.list(Codec.LONG).optionalFieldOf("trapdoors", List.of()).forGetter(AreaRecord::trapdoors),
                Codec.list(Codec.LONG).optionalFieldOf("campfires", List.of()).forGetter(AreaRecord::campfires),
                Codec.list(Codec.LONG).optionalFieldOf("exits", List.of()).forGetter(AreaRecord::exits),
                Codec.list(Codec.LONG).optionalFieldOf("copper_chests", List.of()).forGetter(AreaRecord::copperChests),
                Codec.list(Codec.LONG).optionalFieldOf("oxidized_copper_chests", List.of()).forGetter(AreaRecord::oxidizedCopperChests)
        ).apply(instance, AreaRecord::new));

        public AreaRecord {
            sizeX = Math.max(1, sizeX);
            sizeY = Math.max(1, sizeY);
            sizeZ = Math.max(1, sizeZ);
            trapdoors = List.copyOf(trapdoors == null ? List.of() : trapdoors);
            campfires = List.copyOf(campfires == null ? List.of() : campfires);
            exits = List.copyOf(exits == null ? List.of() : exits);
            copperChests = List.copyOf(copperChests == null ? List.of() : copperChests);
            oxidizedCopperChests = List.copyOf(oxidizedCopperChests == null ? List.of() : oxidizedCopperChests);
        }

        public boolean contains(BlockPos pos) {
            return pos != null && pos.getX() >= originX && pos.getX() < originX + sizeX
                    && pos.getY() >= originY && pos.getY() < originY + sizeY
                    && pos.getZ() >= originZ && pos.getZ() < originZ + sizeZ;
        }

        public boolean intersectsXZ(int minX, int minZ, int maxXExclusive, int maxZExclusive) {
            return originX < maxXExclusive && originX + sizeX > minX
                    && originZ < maxZExclusive && originZ + sizeZ > minZ;
        }

        public AABB bounds() {
            return new AABB(originX, originY, originZ, originX + sizeX, originY + sizeY, originZ + sizeZ);
        }

        public boolean hasExit(BlockPos pos) { return pos != null && exits.contains(pos.asLong()); }

        private static List<Long> addUnique(List<Long> existing, long value) {
            if (existing.contains(value)) return existing;
            ArrayList<Long> updated = new ArrayList<>(existing);
            updated.add(value);
            return List.copyOf(updated);
        }

        public AreaRecord withTrapdoor(long pos) {
            return new AreaRecord(originX, originY, originZ, sizeX, sizeY, sizeZ,
                    addUnique(trapdoors, pos), campfires, exits, copperChests, oxidizedCopperChests);
        }

        public AreaRecord withCampfire(long pos) {
            return new AreaRecord(originX, originY, originZ, sizeX, sizeY, sizeZ,
                    trapdoors, addUnique(campfires, pos), exits, copperChests, oxidizedCopperChests);
        }

        public AreaRecord withCopperChest(long pos, boolean oxidized) {
            return new AreaRecord(originX, originY, originZ, sizeX, sizeY, sizeZ,
                    trapdoors, campfires, exits,
                    oxidized ? copperChests : addUnique(copperChests, pos),
                    oxidized ? addUnique(oxidizedCopperChests, pos) : oxidizedCopperChests);
        }
    }

    private static final Codec<Map<String, AreaRecord>> AREAS_CODEC = Codec.unboundedMap(Codec.STRING, AreaRecord.CODEC);
    private static final Codec<DungeonSafeAreaSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            AREAS_CODEC.optionalFieldOf("areas", Map.of()).forGetter(data -> Map.copyOf(data.areas))
    ).apply(instance, DungeonSafeAreaSavedData::new));

    public static final SavedDataType<DungeonSafeAreaSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_safe_areas"),
            DungeonSafeAreaSavedData::new, CODEC, null
    );

    private final Map<String, AreaRecord> areas = new HashMap<>();
    public DungeonSafeAreaSavedData() { }
    private DungeonSafeAreaSavedData(Map<String, AreaRecord> loaded) {
        if (loaded != null) areas.putAll(loaded);
    }

    public static DungeonSafeAreaSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(TYPE);
    }

    private static String key(int gridX, int gridZ) {
        return Long.toString(DungeonSavedData.packCell(gridX, gridZ));
    }

    public boolean hasArea(int gridX, int gridZ) { return areas.containsKey(key(gridX, gridZ)); }
    public AreaRecord getArea(int gridX, int gridZ) { return areas.get(key(gridX, gridZ)); }
    public List<AreaRecord> getAreas() { return List.copyOf(areas.values()); }

    void replaceAreaForGameTest(int gridX, int gridZ, AreaRecord record) {
        if (record == null) return;
        areas.put(key(gridX, gridZ), record);
        setDirty();
    }

    public boolean addArea(int gridX, int gridZ, AreaRecord record) {
        if (record == null || hasArea(gridX, gridZ)) return false;
        areas.put(key(gridX, gridZ), record);
        setDirty();
        return true;
    }

    private boolean updateSpecialBlock(BlockPos pos, int kind, boolean oxidized) {
        if (pos == null) return false;
        long packed = pos.asLong();
        for (Map.Entry<String, AreaRecord> entry : areas.entrySet()) {
            AreaRecord area = entry.getValue();
            if (!area.contains(pos)) continue;
            AreaRecord updated = switch (kind) {
                case 0 -> area.withTrapdoor(packed);
                case 1 -> area.withCampfire(packed);
                case 2 -> area.withCopperChest(packed, oxidized);
                default -> area;
            };
            if (updated.equals(area)) return false;
            entry.setValue(updated);
            setDirty();
            return true;
        }
        return false;
    }

    public boolean addTrapdoor(BlockPos pos) { return updateSpecialBlock(pos, 0, false); }
    public boolean addCampfire(BlockPos pos) { return updateSpecialBlock(pos, 1, false); }
    public boolean addCopperChest(BlockPos pos, boolean oxidized) { return updateSpecialBlock(pos, 2, oxidized); }
}