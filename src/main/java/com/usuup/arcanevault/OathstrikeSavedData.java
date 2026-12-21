package com.usuup.arcanevault;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.server.MinecraftServer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
public final class OathstrikeSavedData extends SavedData {
 private static final Codec<PlayerProgress> PROGRESS_CODEC=RecordCodecBuilder.create(i->{
  var core=i.group(
   Codec.INT.optionalFieldOf("karma",0).forGetter(p->p.karma),
   Codec.INT.optionalFieldOf("samsaraOrbXpRemainder",0).forGetter(p->p.samsaraOrbXpRemainder),
   Codec.INT.optionalFieldOf("parryCount",0).forGetter(p->p.parryCount),
   Codec.INT.optionalFieldOf("parryStunKills",0).forGetter(p->p.parryStunKills),
   Codec.INT.optionalFieldOf("strikeCritKills",0).forGetter(p->p.strikeCritKills),
   Codec.INT.optionalFieldOf("lungeStreak",0).forGetter(p->p.lungeStreak),
   Codec.INT.optionalFieldOf("bestLungeStreak",0).forGetter(p->p.bestLungeStreak),
   Codec.INT.optionalFieldOf("sweepAttackCount",0).forGetter(p->p.sweepAttackCount),
   Codec.LONG.optionalFieldOf("whirlwindCooldownUntil",0L).forGetter(p->p.whirlwindCooldownUntil),
   Codec.INT.optionalFieldOf("whirlwindMastery",0).forGetter(p->p.whirlwindMastery),
   Codec.LONG.optionalFieldOf("samsaraCooldownUntil",0L).forGetter(p->p.samsaraCooldownUntil),
   Codec.INT.optionalFieldOf("samsaraQuestCycles",0).forGetter(p->p.samsaraQuestCycles),
   Codec.INT.optionalFieldOf("activeCycleKills",0).forGetter(p->p.activeCycleKills),
   Codec.LONG.optionalFieldOf("activeCycleDeadline",0L).forGetter(p->p.activeCycleDeadline),
   Codec.LONG.optionalFieldOf("parryCooldownUntil",0L).forGetter(p->p.parryCooldownUntil),
   Codec.INT.optionalFieldOf("lungeCharges",3).forGetter(p->p.lungeCharges)
  ).apply(i,ProgressCore::new);
  var lunge=i.group(
   Codec.LONG.optionalFieldOf("lungeLastUseTick",Long.MIN_VALUE).forGetter(p->p.lungeLastUseTick),
   Codec.LONG.optionalFieldOf("lungeNextRechargeTick",0L).forGetter(p->p.lungeNextRechargeTick),
   Codec.INT.optionalFieldOf("lungeCurrentRechargeTicks",30).forGetter(p->p.lungeCurrentRechargeTicks)
  ).apply(i,LungeProgress::new);
  return i.ap2(i.point(PlayerProgress::new),core,lunge);
 });
 private static final Codec<Map<String,PlayerProgress>> PLAYER_MAP_CODEC=Codec.unboundedMap(Codec.STRING,PROGRESS_CODEC);
 private static final Codec<OathstrikeSavedData> CODEC=PLAYER_MAP_CODEC.xmap(OathstrikeSavedData::new,data->data.players);
 public static final SavedDataType<OathstrikeSavedData> TYPE=new SavedDataType<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathstrike_progress"),OathstrikeSavedData::new,CODEC,null);
 private final Map<String,PlayerProgress> players;
 public OathstrikeSavedData(){this(new HashMap<>());}
 private OathstrikeSavedData(Map<String,PlayerProgress> players){this.players=new HashMap<>(players);}
 public static OathstrikeSavedData get(MinecraftServer server){if(server==null)return null;return server.overworld().getDataStorage().computeIfAbsent(TYPE);}
 public PlayerProgress get(UUID id){String key=id.toString();PlayerProgress p=players.get(key);if(p==null){p=new PlayerProgress();players.put(key,p);setDirty();}return p;}
 public void markDirty(){setDirty();}
 private record ProgressCore(int karma,int samsaraOrbXpRemainder,int parryCount,int parryStunKills,
  int strikeCritKills,int lungeStreak,int bestLungeStreak,int sweepAttackCount,long whirlwindCooldownUntil,
  int whirlwindMastery,long samsaraCooldownUntil,int samsaraQuestCycles,int activeCycleKills,
  long activeCycleDeadline,long parryCooldownUntil,int lungeCharges){}
 private record LungeProgress(long lungeLastUseTick,long lungeNextRechargeTick,int lungeCurrentRechargeTicks){}
 public static final class PlayerProgress {
  public int karma,samsaraOrbXpRemainder,parryCount,parryStunKills,strikeCritKills,lungeStreak,bestLungeStreak,sweepAttackCount,whirlwindMastery,samsaraQuestCycles,activeCycleKills;
  public long whirlwindCooldownUntil,samsaraCooldownUntil,activeCycleDeadline,parryCooldownUntil,lungeLastUseTick=Long.MIN_VALUE,lungeNextRechargeTick;
  public int lungeCharges=3,lungeCurrentRechargeTicks=30;
  private PlayerProgress(ProgressCore c,LungeProgress l){
   this(c.karma(),c.samsaraOrbXpRemainder(),c.parryCount(),c.parryStunKills(),c.strikeCritKills(),
    c.lungeStreak(),c.bestLungeStreak(),c.sweepAttackCount(),c.whirlwindCooldownUntil(),c.whirlwindMastery(),
    c.samsaraCooldownUntil(),c.samsaraQuestCycles(),c.activeCycleKills(),c.activeCycleDeadline(),
    c.parryCooldownUntil(),c.lungeCharges(),l.lungeLastUseTick(),l.lungeNextRechargeTick(),l.lungeCurrentRechargeTicks());
  }
  public PlayerProgress(){}
  public PlayerProgress(int karma,int samsaraOrbXpRemainder,int parryCount,int parryStunKills,int strikeCritKills,int lungeStreak,int bestLungeStreak,int sweepAttackCount,long whirlwindCooldownUntil,int whirlwindMastery,long samsaraCooldownUntil,int samsaraQuestCycles,int activeCycleKills,long activeCycleDeadline,long parryCooldownUntil,int lungeCharges,long lungeLastUseTick,long lungeNextRechargeTick,int lungeCurrentRechargeTicks){
   this.karma=Math.max(0,Math.min(100,karma));this.samsaraOrbXpRemainder=Math.max(0,Math.min(4,samsaraOrbXpRemainder));this.parryCount=Math.max(0,parryCount);this.parryStunKills=Math.max(0,parryStunKills);this.strikeCritKills=Math.max(0,strikeCritKills);this.lungeStreak=Math.max(0,lungeStreak);this.bestLungeStreak=Math.max(0,bestLungeStreak);this.sweepAttackCount=Math.max(0,sweepAttackCount);this.whirlwindCooldownUntil=whirlwindCooldownUntil;this.whirlwindMastery=Math.max(0,whirlwindMastery);this.samsaraCooldownUntil=samsaraCooldownUntil;this.samsaraQuestCycles=Math.max(0,samsaraQuestCycles);this.activeCycleKills=Math.max(0,activeCycleKills);this.activeCycleDeadline=activeCycleDeadline;this.parryCooldownUntil=Math.max(0L,parryCooldownUntil);this.lungeCharges=Math.max(0,Math.min(3,lungeCharges));this.lungeLastUseTick=lungeLastUseTick;this.lungeNextRechargeTick=Math.max(0L,lungeNextRechargeTick);this.lungeCurrentRechargeTicks=Math.max(1,Math.min(12000,lungeCurrentRechargeTicks));
  }
 }
}
