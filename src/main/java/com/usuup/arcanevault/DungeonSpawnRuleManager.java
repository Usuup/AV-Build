package com.usuup.arcanevault;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.Reader;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/** Loads per-template UnboundDungeon spawn rules from data/arcanevault/dungeon_spawn_rules.json. */
public final class DungeonSpawnRuleManager {
    public record NearbyRestriction(String category, int distance) { }

    public record SpawnRule(String category, int weight, int minDepth, int maxDepth,
                            List<String> terrainRequirement, int spaceX, int spaceY, int spaceZ,
                            NearbyRestriction nearbyRestriction, boolean groupSpawn,
                            int cooldownTicks, List<String> specialConditions) {
        public SpawnRule {
            terrainRequirement = List.copyOf(terrainRequirement == null ? List.of() : terrainRequirement);
            specialConditions = List.copyOf(specialConditions == null ? List.of() : specialConditions);
        }

        public boolean allowsDepth(int depth) {
            return depth >= minDepth && (maxDepth <= 0 || depth <= maxDepth);
        }

        public boolean allowsSpace(Vec3i size) {
            return size != null && size.getX() == spaceX && size.getY() == spaceY && size.getZ() == spaceZ;
        }
    }

    private static final Identifier RULES_ID =
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "dungeon_spawn_rules.json");
    private record TemplateQuery(String category, int footprintX, int footprintZ) { }

    private static final Map<ResourceManager, Map<String, SpawnRule>> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<ResourceManager, Map<TemplateQuery, List<String>>> VARIANT_CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    private DungeonSpawnRuleManager() { }

    public static SpawnRule get(ServerLevel level, String templateId) {
        if (level == null || templateId == null || templateId.isBlank()) return null;
        ResourceManager manager = level.getServer().getResourceManager();
        return CACHE.computeIfAbsent(manager, DungeonSpawnRuleManager::load).get(templateId);
    }

    private static Map<String, SpawnRule> load(ResourceManager manager) {
        Resource resource = manager.getResource(RULES_ID).orElse(null);
        if (resource == null) {
            ArcaneVault.LOGGER.warn("Missing UnboundDungeon spawn rules resource {}.", RULES_ID);
            return Map.of();
        }
        Map<String, SpawnRule> result = new HashMap<>();
        try (Reader reader = resource.openAsReader()) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : root.entrySet()) {
                if (!entry.getValue().isJsonObject()) continue;
                SpawnRule rule = decode(entry.getValue().getAsJsonObject());
                if (rule != null) result.put(entry.getKey(), rule);
            }
        } catch (Exception exception) {
            ArcaneVault.LOGGER.warn("Unable to load UnboundDungeon spawn rules {}: {}", RULES_ID, exception.getMessage());
        }
        return Map.copyOf(result);
    }

    private static SpawnRule decode(JsonObject json) {
        String category = requiredString(json, "category");
        int weight = requiredInt(json, "weight");
        int minDepth = optionalInt(json, "min_depth", 1);
        int maxDepth = optionalInt(json, "max_depth", 0);
        int cooldown = optionalInt(json, "cooldown_ticks", 0);
        boolean groupSpawn = !json.has("group_spawn") || json.get("group_spawn").getAsBoolean();
        JsonArray space = json.getAsJsonArray("space_requirement");
        if (category.isBlank() || weight <= 0 || space == null || space.size() != 3) return null;
        int spaceX = space.get(0).getAsInt(), spaceY = space.get(1).getAsInt(), spaceZ = space.get(2).getAsInt();
        NearbyRestriction nearby = null;
        if (json.has("nearby_restriction") && json.get("nearby_restriction").isJsonObject()) {
            JsonObject value = json.getAsJsonObject("nearby_restriction");
            nearby = new NearbyRestriction(requiredString(value, "category"), optionalInt(value, "distance", 1));
        }
        return new SpawnRule(category, weight, Math.max(1, minDepth), Math.max(0, maxDepth),
                stringArray(json.getAsJsonArray("terrain_requirement")), spaceX, spaceY, spaceZ,
                nearby, groupSpawn, Math.max(0, cooldown), stringArray(json.getAsJsonArray("special_conditions")));
    }

    private static String requiredString(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsString() : "";
    }

    private static int requiredInt(JsonObject json, String key) {
        return json.has(key) ? json.get(key).getAsInt() : 0;
    }

    private static int optionalInt(JsonObject json, String key, int fallback) {
        return json.has(key) && !json.get(key).isJsonNull() ? json.get(key).getAsInt() : fallback;
    }

    private static List<String> stringArray(JsonArray array) {
        if (array == null) return List.of();
        List<String> values = new ArrayList<>();
        for (JsonElement element : array) if (element.isJsonPrimitive()) values.add(element.getAsString());
        return List.copyOf(values);
    }

    public static boolean terrainSatisfied(ServerLevel level, int cellX, int cellZ, List<String> requirements) {
        if (requirements == null || requirements.isEmpty() || requirements.contains("any")) return true;
        for (String requirement : requirements) {
            if (requirement.equals("open")) {
                if (level.getBlockState(DungeonGenerator.cellOrigin(DungeonGenerator.GRID_ORIGIN, cellX, cellZ)).isAir())
                    return true;
            } else if (requirement.equals("land_neighbor")) {
                for (int[] offset : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    DungeonStructureSavedData.CellTemplate neighbor = DungeonStructureSavedData.get(level)
                            .getCellTemplate(level, cellX + offset[0], cellZ + offset[1]);
                    if (neighbor != null && neighbor.category().equals("land")) return true;
                }
            } else if (requirement.startsWith("land:")) {
                String material = requirement.substring("land:".length());
                for (int[] offset : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    DungeonStructureSavedData.CellTemplate neighbor = DungeonStructureSavedData.get(level)
                            .getCellTemplate(level, cellX + offset[0], cellZ + offset[1]);
                    if (neighbor != null && neighbor.category().equals("land")
                            && neighbor.templateId().contains("_land_" + material)) return true;
                }
            }
        }
        return false;
    }

    public static boolean specialConditionsSatisfied(ServerLevel level, int cellX, int cellZ,
                                                     List<String> conditions) {
        if (conditions == null || conditions.isEmpty()) return true;
        for (String condition : conditions) {
            if (condition.equals("requires_land_neighbor")) {
                if (!terrainSatisfied(level, cellX, cellZ, List.of("land_neighbor"))) return false;
            } else if (condition.equals("requires_no_adjacent_building")) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dz == 0) continue;
                    DungeonStructureSavedData.CellTemplate neighbor = DungeonStructureSavedData.get(level)
                            .getCellTemplate(level, cellX + dx, cellZ + dz);
                    if (neighbor != null && neighbor.category().equals("building")) return false;
                }
            } else {
                return false;
            }
        }
        return true;
    }

    public static List<String> templatesForCategory(ServerLevel level, String category,
                                                     int footprintX, int footprintZ) {
        if (level == null || category == null) return List.of();
        ResourceManager manager = level.getServer().getResourceManager();
        TemplateQuery query = new TemplateQuery(category, footprintX, footprintZ);
        return VARIANT_CACHE.computeIfAbsent(manager, ignored -> new HashMap<>())
                .computeIfAbsent(query, key -> {
                    Map<String, SpawnRule> rules = CACHE.computeIfAbsent(manager, DungeonSpawnRuleManager::load);
                    return rules.entrySet().stream()
                            .filter(entry -> entry.getValue().category().equals(key.category())
                                    && entry.getValue().spaceX() == key.footprintX()
                                    && entry.getValue().spaceZ() == key.footprintZ())
                            .map(Map.Entry::getKey).sorted().toList();
                });
    }

    static List<String> templateNamesForGameTest(ServerLevel level) {
        if (level == null) return List.of();
        return CACHE.computeIfAbsent(level.getServer().getResourceManager(), DungeonSpawnRuleManager::load)
                .keySet().stream().sorted().toList();
    }

    static int ruleCountForGameTest(ServerLevel level) {
        return templateNamesForGameTest(level).size();
    }
}
