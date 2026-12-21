package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Persistent player mastery counters for the Sword Oathstrike questline. */
public final class OathstrikeQuestSavedData extends SavedData {
    private static final Codec<PlayerProgress> PROGRESS_CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("parries", 0).forGetter(p -> p.parries),
            Codec.INT.optionalFieldOf("counter_kills", 0).forGetter(p -> p.counterKills),
            Codec.INT.optionalFieldOf("strike_kills", 0).forGetter(p -> p.strikeKills),
            Codec.DOUBLE.optionalFieldOf("lunge_distance", 0.0D).forGetter(p -> p.lungeDistance),
            Codec.INT.optionalFieldOf("whirlwind_kills", 0).forGetter(p -> p.whirlwindKills)
    ).apply(i, PlayerProgress::new));
    private static final Codec<Map<String, PlayerProgress>> PLAYERS_CODEC =
            Codec.unboundedMap(Codec.STRING, PROGRESS_CODEC);
    private static final Codec<OathstrikeQuestSavedData> CODEC =
            PLAYERS_CODEC.xmap(OathstrikeQuestSavedData::new, data -> data.players);
    public static final SavedDataType<OathstrikeQuestSavedData> TYPE = new SavedDataType<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "oathstrike_quest_progress"),
            OathstrikeQuestSavedData::new, CODEC, null);

    private final Map<String, PlayerProgress> players;
    public OathstrikeQuestSavedData() { this(new HashMap<>()); }
    private OathstrikeQuestSavedData(Map<String, PlayerProgress> players) {
        this.players = new HashMap<>(players);
    }
    public static OathstrikeQuestSavedData get(MinecraftServer server) {
        return server == null ? null : server.overworld().getDataStorage().computeIfAbsent(TYPE);
    }
    public PlayerProgress get(UUID player) {
        String key = player.toString();
        PlayerProgress progress = players.get(key);
        if (progress == null) {
            progress = new PlayerProgress();
            players.put(key, progress);
            setDirty();
        }
        return progress;
    }
    public void reset(UUID player) {
        if (player == null) return;
        players.put(player.toString(), new PlayerProgress());
        setDirty();
    }
    public void markDirty() { setDirty(); }

    public static final class PlayerProgress {
        public int parries, counterKills, strikeKills, whirlwindKills;
        public double lungeDistance;
        public PlayerProgress() {}
        public PlayerProgress(int parries, int counterKills, int strikeKills,
                              double lungeDistance, int whirlwindKills) {
            this.parries = Math.max(0, Math.min(50, parries));
            this.counterKills = Math.max(0, Math.min(20, counterKills));
            this.strikeKills = Math.max(0, Math.min(250, strikeKills));
            this.lungeDistance = Math.max(0.0D, Math.min(1000.0D, lungeDistance));
            this.whirlwindKills = Math.max(0, Math.min(200, whirlwindKills));
        }
    }
}