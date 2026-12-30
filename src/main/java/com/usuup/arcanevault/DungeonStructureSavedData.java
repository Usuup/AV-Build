package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.HashMap;
import java.util.Map;

/** Persistent category/template metadata used by adjacency rules and land transitions. */
public final class DungeonStructureSavedData extends SavedData {
    public record CellTemplate(String category, String templateId) {
        private static final Codec<CellTemplate> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("category").forGetter(CellTemplate::category),
                Codec.STRING.fieldOf("template_id").forGetter(CellTemplate::templateId)
        ).apply(instance, CellTemplate::new));
    }

    private static final Codec<DungeonStructureSavedData> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.LONG.optionalFieldOf("session_id", -1L).forGetter(data -> data.sessionId),
            Codec.unboundedMap(Codec.STRING, CellTemplate.CODEC).optionalFieldOf("cells", Map.of())
                    .forGetter(data -> Map.copyOf(data.cells)),
            Codec.unboundedMap(Codec.STRING, Codec.LONG).optionalFieldOf("template_last_use", Map.of())
                    .forGetter(data -> Map.copyOf(data.templateLastUse))
    ).apply(instance, DungeonStructureSavedData::new));

    public static final SavedDataType<DungeonStructureSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_structure_metadata"),
            DungeonStructureSavedData::new, CODEC, null);

    private long sessionId = -1L;
    private final Map<String, CellTemplate> cells = new HashMap<>();
    private final Map<String, Long> templateLastUse = new HashMap<>();

    public DungeonStructureSavedData() { }

    private DungeonStructureSavedData(long sessionId, Map<String, CellTemplate> cells, Map<String, Long> templateLastUse) {
        this.sessionId = sessionId;
        if (cells != null) this.cells.putAll(cells);
        if (templateLastUse != null) this.templateLastUse.putAll(templateLastUse);
    }

    public static DungeonStructureSavedData get(ServerLevel level) {
        DungeonStructureSavedData data = level.getDataStorage().computeIfAbsent(TYPE);
        data.reconcileSession(DungeonSavedData.get(level).sessionId());
        return data;
    }

    private void reconcileSession(long currentSession) {
        if (sessionId == currentSession) return;
        sessionId = currentSession;
        cells.clear();
        templateLastUse.clear();
        setDirty();
    }

    private static String key(int cellX, int cellZ) {
        return Long.toString(DungeonSavedData.packCell(cellX, cellZ));
    }

    public CellTemplate getCellTemplate(ServerLevel level, int cellX, int cellZ) {
        reconcileSession(DungeonSavedData.get(level).sessionId());
        return cells.get(key(cellX, cellZ));
    }

    public void setCellTemplate(ServerLevel level, int cellX, int cellZ, String category, String templateId) {
        reconcileSession(DungeonSavedData.get(level).sessionId());
        CellTemplate value = new CellTemplate(category, templateId);
        if (!value.equals(cells.put(key(cellX, cellZ), value))) setDirty();
    }

    public boolean canUseTemplate(ServerLevel level, String templateId, int cooldownTicks) {
        reconcileSession(DungeonSavedData.get(level).sessionId());
        if (cooldownTicks <= 0) return true;
        Long lastUse = templateLastUse.get(templateId);
        return lastUse == null || level.getGameTime() - lastUse >= cooldownTicks;
    }

    public void markTemplateUsed(ServerLevel level, String templateId) {
        reconcileSession(DungeonSavedData.get(level).sessionId());
        long now = level.getGameTime();
        if (!Long.valueOf(now).equals(templateLastUse.put(templateId, now))) setDirty();
    }

    static void setCellTemplateForGameTest(ServerLevel level, int cellX, int cellZ, String category, String templateId) {
        get(level).setCellTemplate(level, cellX, cellZ, category, templateId);
    }
}
