package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

public final class OverworldSanctuarySavedData extends SavedData {
    public record Location(int x, int y, int z) {
        private static final Codec<Location> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Location::x),
                Codec.INT.fieldOf("y").forGetter(Location::y),
                Codec.INT.fieldOf("z").forGetter(Location::z)
        ).apply(i, Location::new));
    }

    public record Plan(int x, int y, int z, long seed, List<Integer> completedFragments,
                       boolean generationStarted) {
        private static final Codec<Plan> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("x").forGetter(Plan::x),
                Codec.INT.fieldOf("y").forGetter(Plan::y),
                Codec.INT.fieldOf("z").forGetter(Plan::z),
                Codec.LONG.fieldOf("seed").forGetter(Plan::seed),
                Codec.list(Codec.INT).optionalFieldOf("completed_fragments", List.of())
                        .forGetter(Plan::completedFragments),
                Codec.BOOL.optionalFieldOf("generation_started", false).forGetter(Plan::generationStarted)
        ).apply(i, Plan::new));

        public Plan(int x, int y, int z, long seed, List<Integer> completedFragments) {
            this(x, y, z, seed, completedFragments, false);
        }

        public Plan {
            completedFragments = completedFragments == null ? List.of() : List.copyOf(completedFragments);
        }

        public boolean hasCompletedFragment(int fragmentId) {
            return completedFragments.contains(fragmentId);
        }
    }

    private static final Codec<OverworldSanctuarySavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.list(Location.CODEC).optionalFieldOf("locations", List.of()).forGetter(d -> d.locations),
            Codec.list(Plan.CODEC).optionalFieldOf("plans", List.of()).forGetter(d -> d.plans)
    ).apply(i, OverworldSanctuarySavedData::new));

    public static final SavedDataType<OverworldSanctuarySavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "overworld_sanctuaries"),
            OverworldSanctuarySavedData::new, CODEC, null);

    private final List<Location> locations = new ArrayList<>();
    private final List<Plan> plans = new ArrayList<>();

    public OverworldSanctuarySavedData() {
    }

    private OverworldSanctuarySavedData(List<Location> savedLocations, List<Plan> savedPlans) {
        if (savedLocations != null) locations.addAll(savedLocations);
        if (savedPlans != null) plans.addAll(savedPlans);
    }

    public static OverworldSanctuarySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Location> getLocations() {
        List<Location> all = new ArrayList<>(locations);
        for (Plan plan : plans) all.add(new Location(plan.x(), plan.y(), plan.z()));
        return List.copyOf(all);
    }

    public List<Plan> getPlans() {
        return List.copyOf(plans);
    }

    public Plan getPlan(int x, int y, int z) {
        for (Plan plan : plans) {
            if (plan.x() == x && plan.y() == y && plan.z() == z) return plan;
        }
        return null;
    }

    public boolean addLocation(int x, int y, int z) {
        Location location = new Location(x, y, z);
        if (locations.contains(location) || containsPlan(x, y, z)) return false;
        locations.add(location);
        setDirty();
        return true;
    }

    public boolean addPlan(int x, int y, int z, long seed) {
        if (locations.contains(new Location(x, y, z)) || containsPlan(x, y, z)) return false;
        plans.add(new Plan(x, y, z, seed, List.of(), false));
        setDirty();
        return true;
    }

    public boolean isFragmentGenerated(int x, int y, int z, int fragmentId) {
        for (Plan plan : plans) {
            if (plan.x() == x && plan.y() == y && plan.z() == z) {
                return plan.hasCompletedFragment(fragmentId);
            }
        }
        return false;
    }

    public boolean isGenerationStarted(int x, int y, int z) {
        Plan plan = getPlan(x, y, z);
        return plan != null && plan.generationStarted();
    }

    public boolean markGenerationStarted(int x, int y, int z) {
        for (int i = 0; i < plans.size(); i++) {
            Plan plan = plans.get(i);
            if (plan.x() != x || plan.y() != y || plan.z() != z || plan.generationStarted()) continue;
            plans.set(i, new Plan(plan.x(), plan.y(), plan.z(), plan.seed(),
                    plan.completedFragments(), true));
            setDirty();
            return true;
        }
        return false;
    }

    public boolean markFragmentGenerated(int x, int y, int z, int fragmentId) {
        for (int i = 0; i < plans.size(); i++) {
            Plan plan = plans.get(i);
            if (plan.x() != x || plan.y() != y || plan.z() != z || plan.hasCompletedFragment(fragmentId)) continue;
            List<Integer> completed = new ArrayList<>(plan.completedFragments());
            completed.add(fragmentId);
            plans.set(i, new Plan(plan.x(), plan.y(), plan.z(), plan.seed(), completed,
                    plan.generationStarted()));
            setDirty();
            return true;
        }
        return false;
    }

    private boolean containsPlan(int x, int y, int z) {
        return plans.stream().anyMatch(plan -> plan.x() == x && plan.y() == y && plan.z() == z);
    }
}
