package com.usuup.arcanevault;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
/** Persistent world-wide switch for the Photosynthesis crop-growth bonus. */
public final class PhotosynthesisWorldData extends SavedData {
    private static final Codec<PhotosynthesisWorldData> CODEC = RecordCodecBuilder.create(instance ->
            instance.group(Codec.BOOL.optionalFieldOf("enabled", false).forGetter(data -> data.enabled))
                    .apply(instance, PhotosynthesisWorldData::new));
    public static final SavedDataType<PhotosynthesisWorldData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "photosynthesis_world"),
            PhotosynthesisWorldData::new, CODEC, null);
    private boolean enabled;
    public PhotosynthesisWorldData() { this(false); }
    private PhotosynthesisWorldData(boolean enabled) { this.enabled = enabled; }
    public static PhotosynthesisWorldData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }
    public static boolean isEnabled(MinecraftServer server) {
        return server != null && get(server).enabled;
    }
    public void enable() {
        if (!enabled) { enabled = true; setDirty(); }
    }
    public boolean isEnabled() { return enabled; }

    static void resetForGameTest(MinecraftServer server) {
        PhotosynthesisWorldData data = get(server);
        data.enabled = false;
        data.setDirty();
    }
}
