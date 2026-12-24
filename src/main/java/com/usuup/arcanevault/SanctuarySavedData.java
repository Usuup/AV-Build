package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.List;

public final class SanctuarySavedData extends SavedData {
    public record Site(int anchorX, int anchorY, int anchorZ,
                       int originX, int originY, int originZ,
                       int sizeX, int sizeY, int sizeZ,
                       long seed, List<Long> completedChunks,
                       boolean generationStarted, boolean preflightComplete, boolean complete) {
        private static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.INT.fieldOf("anchor_x").forGetter(Site::anchorX),
                Codec.INT.fieldOf("anchor_y").forGetter(Site::anchorY),
                Codec.INT.fieldOf("anchor_z").forGetter(Site::anchorZ),
                Codec.INT.fieldOf("origin_x").forGetter(Site::originX),
                Codec.INT.fieldOf("origin_y").forGetter(Site::originY),
                Codec.INT.fieldOf("origin_z").forGetter(Site::originZ),
                Codec.INT.fieldOf("size_x").forGetter(Site::sizeX),
                Codec.INT.fieldOf("size_y").forGetter(Site::sizeY),
                Codec.INT.fieldOf("size_z").forGetter(Site::sizeZ),
                Codec.LONG.fieldOf("seed").forGetter(Site::seed),
                Codec.list(Codec.LONG).optionalFieldOf("completed_chunks", List.of())
                        .forGetter(Site::completedChunks),
                Codec.BOOL.optionalFieldOf("generation_started", false).forGetter(Site::generationStarted),
                Codec.BOOL.optionalFieldOf("preflight_complete", false).forGetter(Site::preflightComplete),
                Codec.BOOL.optionalFieldOf("complete", false).forGetter(Site::complete)
        ).apply(i, Site::new));

        public Site {
            completedChunks = completedChunks == null ? List.of() : List.copyOf(completedChunks);
        }

        public BlockPos anchor() {
            return new BlockPos(anchorX, anchorY, anchorZ);
        }

        public BlockPos origin() {
            return new BlockPos(originX, originY, originZ);
        }

        public boolean hasCompletedChunk(long key) {
            return completedChunks.contains(key);
        }
    }

    private static final Codec<SanctuarySavedData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.list(Site.CODEC).optionalFieldOf("sites", List.of()).forGetter(data -> data.sites)
    ).apply(i, SanctuarySavedData::new));

    public static final SavedDataType<SanctuarySavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "sanctuary_sites"),
            SanctuarySavedData::new, CODEC, null);

    private final List<Site> sites = new ArrayList<>();

    public SanctuarySavedData() {
    }

    private SanctuarySavedData(List<Site> savedSites) {
        if (savedSites != null) sites.addAll(savedSites);
    }

    public static SanctuarySavedData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }

    public List<Site> getSites() {
        return List.copyOf(sites);
    }

    public Site getSite(BlockPos anchor) {
        if (anchor == null) return null;
        for (Site site : sites) {
            if (site.anchorX() == anchor.getX() && site.anchorY() == anchor.getY()
                    && site.anchorZ() == anchor.getZ()) return site;
        }
        return null;
    }

    public boolean hasAnchor(BlockPos anchor) {
        return getSite(anchor) != null;
    }

    public boolean addSite(Site site) {
        if (site == null || hasAnchor(site.anchor())) return false;
        sites.add(site);
        setDirty();
        return true;
    }

    public boolean markGenerationStarted(BlockPos anchor) {
        return update(anchor, site -> new Site(site.anchorX(), site.anchorY(), site.anchorZ(),
                site.originX(), site.originY(), site.originZ(), site.sizeX(), site.sizeY(), site.sizeZ(),
                site.seed(), site.completedChunks(), true, site.preflightComplete(), site.complete()), site -> !site.generationStarted());
    }

    public boolean markChunkGenerated(BlockPos anchor, long chunkKey) {
        return update(anchor, site -> {
            List<Long> completed = new ArrayList<>(site.completedChunks());
            completed.add(chunkKey);
            return new Site(site.anchorX(), site.anchorY(), site.anchorZ(),
                    site.originX(), site.originY(), site.originZ(), site.sizeX(), site.sizeY(), site.sizeZ(),
                    site.seed(), completed, site.generationStarted(), site.preflightComplete(), site.complete());
        }, site -> !site.hasCompletedChunk(chunkKey));
    }

    public boolean markPreflightComplete(BlockPos anchor) {
        return update(anchor, site -> new Site(site.anchorX(), site.anchorY(), site.anchorZ(),
                site.originX(), site.originY(), site.originZ(), site.sizeX(), site.sizeY(), site.sizeZ(),
                site.seed(), site.completedChunks(), site.generationStarted(), true, site.complete()),
                site -> !site.preflightComplete());
    }

    public boolean removeSite(BlockPos anchor) {
        if (anchor == null) return false;
        boolean removed = sites.removeIf(site -> site.anchorX() == anchor.getX()
                && site.anchorY() == anchor.getY() && site.anchorZ() == anchor.getZ());
        if (removed) setDirty();
        return removed;
    }

    public boolean markComplete(BlockPos anchor) {
        return update(anchor, site -> new Site(site.anchorX(), site.anchorY(), site.anchorZ(),
                site.originX(), site.originY(), site.originZ(), site.sizeX(), site.sizeY(), site.sizeZ(),
                site.seed(), site.completedChunks(), site.generationStarted(), site.preflightComplete(), true), site -> !site.complete());
    }

    private boolean update(BlockPos anchor, java.util.function.Function<Site, Site> transform,
                           java.util.function.Predicate<Site> condition) {
        if (anchor == null) return false;
        for (int index = 0; index < sites.size(); index++) {
            Site site = sites.get(index);
            if (site.anchorX() != anchor.getX() || site.anchorY() != anchor.getY()
                    || site.anchorZ() != anchor.getZ() || !condition.test(site)) continue;
            sites.set(index, transform.apply(site));
            setDirty();
            return true;
        }
        return false;
    }
}
