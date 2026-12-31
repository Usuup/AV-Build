package com.usuup.arcanevault;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import java.util.*;

public final class OathboundSavedData extends SavedData {
 private static final Codec<WeaponRecord> WEAPON_RECORD_CODEC=RecordCodecBuilder.create(i->i.group(
  Codec.STRING.fieldOf("weapon_type").forGetter(WeaponRecord::weaponType),
  Codec.STRING.fieldOf("state").forGetter(WeaponRecord::state),
  Codec.LONG.optionalFieldOf("created_at",0L).forGetter(WeaponRecord::createdAt)
 ).apply(i,WeaponRecord::new));
 private static final Codec<Map<String,WeaponRecord>> WEAPONS_CODEC=Codec.unboundedMap(Codec.STRING,WEAPON_RECORD_CODEC);
 private static final Codec<Map<String,List<ItemStack>>> PENDING_CODEC=Codec.unboundedMap(Codec.STRING,ItemStack.CODEC.listOf());
 private static final Codec<InventorySlot> DEATH_SLOT_CODEC=RecordCodecBuilder.create(i->i.group(
  Codec.INT.fieldOf("slot").forGetter(InventorySlot::slot),
  ItemStack.CODEC.fieldOf("stack").forGetter(InventorySlot::stack)
 ).apply(i,InventorySlot::new));
 private static final Codec<Map<String,List<InventorySlot>>> VOID_DEATH_INVENTORY_CODEC=Codec.unboundedMap(Codec.STRING,DEATH_SLOT_CODEC.listOf());
 private static final Codec<QuestProgress> QUEST_RECORD_CODEC=RecordCodecBuilder.create(i->i.group(
  Codec.INT.optionalFieldOf("defender_of_the_realm",0).forGetter(QuestProgress::defenderOfTheRealm),
  Codec.INT.optionalFieldOf("slayers_duty",0).forGetter(QuestProgress::slayersDuty),
  Codec.INT.optionalFieldOf("shield_of_the_realm",0).forGetter(QuestProgress::shieldOfTheRealm),
  Codec.INT.optionalFieldOf("guardian_of_the_village",0).forGetter(QuestProgress::guardianOfTheVillage),
  Codec.INT.optionalFieldOf("a_cure_for_the_plague",0).forGetter(QuestProgress::aCureForThePlague)
 ).apply(i,QuestProgress::new));
 private static final Codec<Map<String,QuestProgress>> QUEST_CODEC=Codec.unboundedMap(Codec.STRING,QUEST_RECORD_CODEC);
 private static final Codec<CureContext> CURE_RECORD_CODEC=RecordCodecBuilder.create(i->i.group(
  Codec.STRING.fieldOf("player_uuid").forGetter(CureContext::playerUuid),
  Codec.STRING.fieldOf("weapon_uuid").forGetter(CureContext::weaponUuid),
  Codec.STRING.fieldOf("dimension").forGetter(CureContext::dimension),
  Codec.LONG.optionalFieldOf("started_at",0L).forGetter(CureContext::startedAt)
 ).apply(i,CureContext::new));
 private static final Codec<Map<String,CureContext>> CURE_CODEC=Codec.unboundedMap(Codec.STRING,CURE_RECORD_CODEC);
 static final Codec<OathboundSavedData> CODEC=RecordCodecBuilder.create(i->i.group(
  WEAPONS_CODEC.optionalFieldOf("weapons",Map.of()).forGetter(d->d.weapons),
  PENDING_CODEC.optionalFieldOf("pending_soulbound",Map.of()).forGetter(d->d.pendingSoulbound),
  QUEST_CODEC.optionalFieldOf("quest_progress",Map.of()).forGetter(d->d.questProgress),
  CURE_CODEC.optionalFieldOf("cure_contexts",Map.of()).forGetter(d->d.cureContexts),
  Codec.STRING.listOf().optionalFieldOf("processed_raid_keys",List.of()).forGetter(d->new ArrayList<>(d.processedRaidKeys)),
  Codec.unboundedMap(Codec.STRING,Codec.STRING).optionalFieldOf("forge_ownership",Map.of()).forGetter(d->d.forgeOwnership),
  VOID_DEATH_INVENTORY_CODEC.optionalFieldOf("void_arena_death_inventory",Map.of()).forGetter(d->d.voidArenaDeathInventory)
 ).apply(i,OathboundSavedData::new));
 public static final SavedDataType<OathboundSavedData> TYPE=new SavedDataType<>(
  Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathbound_registry"),OathboundSavedData::new,CODEC,null);
 private final Map<String,WeaponRecord> weapons;
 private final Map<String,List<ItemStack>> pendingSoulbound;
 private final Map<String,QuestProgress> questProgress;
 private final Map<String,CureContext> cureContexts;
 private final Set<String> processedRaidKeys;
 private final Map<String,String> forgeOwnership;
 private final Map<String,List<InventorySlot>> voidArenaDeathInventory;
 public OathboundSavedData(){this(new HashMap<>(),new HashMap<>(),new HashMap<>(),new HashMap<>(),List.of(),new HashMap<>(),new HashMap<>());}
 private OathboundSavedData(Map<String,WeaponRecord>w,Map<String,List<ItemStack>>p,Map<String,QuestProgress>q,Map<String,CureContext>c,List<String>r,Map<String,String>ownership,Map<String,List<InventorySlot>> deathInventory){
  weapons=new HashMap<>(w);pendingSoulbound=new HashMap<>();
  p.forEach((k,v)->pendingSoulbound.put(k,new ArrayList<>(v.stream().filter(x->x!=null&&!x.isEmpty()).map(ItemStack::copy).toList())));
  questProgress=new HashMap<>(q);cureContexts=new HashMap<>(c);processedRaidKeys=new HashSet<>(r);forgeOwnership=new HashMap<>(ownership);
  voidArenaDeathInventory=new HashMap<>();
  if(deathInventory!=null)deathInventory.forEach((k,v)->voidArenaDeathInventory.put(k,v.stream()
   .filter(slot->slot!=null&&slot.stack()!=null&&!slot.stack().isEmpty())
   .map(slot->new InventorySlot(slot.slot(),slot.stack())).toList()));
 }
 public static OathboundSavedData get(MinecraftServer server){return server.overworld().getDataStorage().computeIfAbsent(TYPE);}

 public boolean stashVoidArenaDeathInventory(UUID playerId,List<InventorySlot> slots){
  if(playerId==null||slots==null||voidArenaDeathInventory.containsKey(playerId.toString()))return false;
  List<InventorySlot> safe=slots.stream().filter(slot->slot!=null&&slot.stack()!=null&&!slot.stack().isEmpty())
   .map(slot->new InventorySlot(slot.slot(),slot.stack())).toList();
  voidArenaDeathInventory.put(playerId.toString(),safe);setDirty();return true;
 }
 public List<InventorySlot> takeVoidArenaDeathInventory(UUID playerId){
  if(playerId==null)return List.of();
  List<InventorySlot> slots=voidArenaDeathInventory.remove(playerId.toString());
  if(slots==null)return List.of();
  setDirty();return slots.stream().map(slot->new InventorySlot(slot.slot(),slot.stack())).toList();
 }
 public boolean hasVoidArenaDeathInventory(UUID playerId){return playerId!=null&&voidArenaDeathInventory.containsKey(playerId.toString());}
 public record InventorySlot(int slot,ItemStack stack){
  public InventorySlot{stack=stack==null?ItemStack.EMPTY:stack.copy();}
  @Override public ItemStack stack(){return stack.copy();}
 }

 public enum WeaponCategory { SWORD, AXE, SHIELD, HOE, CROSSBOW; }

 public boolean registerWeapon(UUID id,String type,long createdAt){
  String key=id.toString();if(weapons.containsKey(key))return false;
  weapons.put(key,new WeaponRecord(type,"oathbound_unawakened",createdAt));setDirty();return true;
 }
 public boolean registerWeapon(UUID id,String type,UUID owner,long createdAt){
  if(id==null||owner==null||type==null||type.isBlank())return false;
  if(!registerWeapon(id,type,createdAt))return false;
  forgeOwnership.put(forgeWeaponKey(owner,type,id),id.toString());setDirty();return true;
 }
 public boolean registerWeapon(UUID id,WeaponCategory category,UUID owner,long createdAt){
  return category!=null&&registerWeapon(id,category.name().toLowerCase(Locale.ROOT),owner,createdAt);
 }
 public boolean hasForgedWeapon(UUID player,WeaponCategory category){
  return category!=null&&hasForgedWeapon(player,category.name());
 }
 public UUID getForgedWeapon(UUID player,WeaponCategory category){
  return category==null?null:getForgedWeapon(player,category.name());
 }
 public boolean isWeaponOwnedBy(UUID player,WeaponCategory category,UUID weapon){
  return category!=null&&isWeaponOwnedBy(player,category.name(),weapon);
 }
 public boolean claimLegacyWeapon(UUID player,WeaponCategory category,UUID weapon){
  return category!=null&&claimLegacyWeapon(player,category.name(),weapon);
 }
 public boolean containsWeapon(UUID id){return id!=null&&weapons.containsKey(id.toString());}
 public WeaponRecord getWeapon(UUID id){return id==null?null:weapons.get(id.toString());}
 public boolean isStage4Forged(UUID weapon){WeaponRecord record=getWeapon(weapon);return record!=null&&"stage4_ascended".equals(record.state());}
 public boolean markStage4Forged(UUID owner,UUID weapon){
  if(owner==null||weapon==null||!isWeaponOwnedBy(owner,WeaponCategory.SWORD,weapon))return false;
  WeaponRecord record=getWeapon(weapon);if(record==null||isStage4Forged(weapon))return false;
  weapons.put(weapon.toString(),new WeaponRecord(record.weaponType(),"stage4_ascended",record.createdAt()));setDirty();return true;
 }
 public int getWeaponCount(){return weapons.size();}
 private static String forgeKey(UUID player,String category){return player+"|"+category.toUpperCase(Locale.ROOT);}
 private static String forgeWeaponKey(UUID player,String category,UUID weapon){return forgeKey(player,category)+"|"+weapon;}
 public boolean hasForgedWeapon(UUID player,String category){
  if(player==null||category==null)return false;
  String prefix=forgeKey(player,category);
  return forgeOwnership.containsKey(prefix)||forgeOwnership.keySet().stream().anyMatch(key->key.startsWith(prefix+"|"));
 }
 public UUID getForgedWeapon(UUID player,String category){
  if(player==null||category==null)return null;
  String legacy=forgeOwnership.get(forgeKey(player,category));
  if(legacy!=null)try{return UUID.fromString(legacy);}catch(IllegalArgumentException ignored){}
  String prefix=forgeKey(player,category)+"|";
  for(Map.Entry<String,String> entry:forgeOwnership.entrySet())if(entry.getKey().startsWith(prefix))try{return UUID.fromString(entry.getValue());}catch(IllegalArgumentException ignored){}
  return null;
 }
 public boolean isWeaponOwnedBy(UUID player,String category,UUID weapon){
  if(player==null||category==null||weapon==null)return false;
  String value=weapon.toString();
  return value.equals(forgeOwnership.get(forgeKey(player,category)))
   ||value.equals(forgeOwnership.get(forgeWeaponKey(player,category,weapon)));
 }
 public UUID getWeaponOwner(UUID weapon){
  if(weapon==null)return null;
  String value=weapon.toString();
  for(Map.Entry<String,String> entry:forgeOwnership.entrySet()){
   if(!value.equals(entry.getValue())&&!entry.getKey().endsWith("|"+value))continue;
   int separator=entry.getKey().indexOf('|');
   if(separator<=0)continue;
   try{return UUID.fromString(entry.getKey().substring(0,separator));}catch(IllegalArgumentException ignored){}
  }
  return null;
 }
 public boolean claimLegacyWeapon(UUID player,String category,UUID weapon){
  if(player==null||category==null||weapon==null)return false;
  WeaponRecord record=getWeapon(weapon);
  if(record==null||!category.equalsIgnoreCase(record.weaponType()))return false;
  String value=weapon.toString(),key=forgeWeaponKey(player,category,weapon);
  if(value.equals(forgeOwnership.get(forgeKey(player,category)))||value.equals(forgeOwnership.get(key)))return true;
  for(Map.Entry<String,String> entry:forgeOwnership.entrySet())if(value.equals(entry.getValue()))return false;
  forgeOwnership.put(key,value);setDirty();return true;
 }
 public int resetForgeHistory(UUID player){
  if(player==null)return 0;
  String prefix=player+"|";
  Set<String> weaponIds=new HashSet<>();
  forgeOwnership.entrySet().removeIf(entry->{if(entry.getKey().startsWith(prefix)){weaponIds.add(entry.getValue());return true;}return false;});
  for(String id:weaponIds){weapons.remove(id);questProgress.remove(id);}
  cureContexts.entrySet().removeIf(entry->weaponIds.contains(entry.getValue().weaponUuid()));
  if(!weaponIds.isEmpty()){setDirty();return weaponIds.size();}
  return 0;
 }
 public void queueSoulbound(UUID playerId,ItemStack stack){
  if(stack==null||stack.isEmpty())return;
  pendingSoulbound.computeIfAbsent(playerId.toString(),k->new ArrayList<>()).add(stack.copy());setDirty();
 }
 public List<ItemStack> takePendingSoulbound(UUID playerId){
  List<ItemStack> pending=pendingSoulbound.remove(playerId.toString());if(pending==null||pending.isEmpty())return List.of();
  setDirty();return pending.stream().map(ItemStack::copy).toList();
 }
 public QuestProgress getQuestProgress(UUID id){return id==null?QuestProgress.EMPTY:questProgress.getOrDefault(id.toString(),QuestProgress.EMPTY);}
 boolean incrementQuest(UUID id,Quest quest){return addQuestProgress(id,quest,1);}
 boolean addQuestProgress(UUID id,Quest quest,int amount){
  if(id==null||quest==null||amount<=0)return false;
  String key=id.toString();QuestProgress current=questProgress.getOrDefault(key,QuestProgress.EMPTY);
  int next=Math.min(quest.maximum(),current.value(quest)+amount);if(next==current.value(quest))return false;
  questProgress.put(key,current.withValue(quest,next));setDirty();return true;
 }
 boolean setQuestProgress(UUID id,Quest quest,int value){
  if(id==null||quest==null)return false;
  WeaponRecord record=getWeapon(id);
  if(record==null||!"sword".equals(record.weaponType()))return false;
  String key=id.toString();QuestProgress current=questProgress.getOrDefault(key,QuestProgress.EMPTY);
  int next=Math.max(0,Math.min(quest.maximum(),value));
  if(next==current.value(quest))return false;
  questProgress.put(key,current.withValue(quest,next));setDirty();return true;
 }
 boolean completeAllQuestProgress(UUID id){
  if(id==null)return false;
  WeaponRecord record=getWeapon(id);
  if(record==null||!"sword".equals(record.weaponType()))return false;
  QuestProgress completed=new QuestProgress(5,500,100,100,50);
  if(completed.equals(getQuestProgress(id)))return true;
  questProgress.put(id.toString(),completed);setDirty();return true;
 }
 boolean resetQuestProgress(UUID id){
  if(id==null)return false;
  WeaponRecord record=getWeapon(id);
  if(record==null||!"sword".equals(record.weaponType()))return false;
  if(QuestProgress.EMPTY.equals(getQuestProgress(id)))return true;
  questProgress.put(id.toString(),QuestProgress.EMPTY);setDirty();return true;
 }
 boolean claimRaidVictory(String dimension,int raidId){
  if(dimension==null||dimension.isBlank())return false;
  if(!processedRaidKeys.add(dimension+"#"+raidId))return false;setDirty();return true;
 }
 boolean wasRaidVictoryClaimed(String dimension,int raidId){return processedRaidKeys.contains(dimension+"#"+raidId);}
 boolean recordCureStart(UUID zombie,UUID player,UUID weapon,String dimension,long startedAt){
  if(zombie==null||player==null||weapon==null||dimension==null)return false;
  if(cureContexts.putIfAbsent(zombie.toString(),new CureContext(player.toString(),weapon.toString(),dimension,startedAt))!=null)return false;
  setDirty();return true;
 }
 CureContext getCureContext(UUID zombie){return zombie==null?null:cureContexts.get(zombie.toString());}
 CureContext takeCureContext(UUID zombie){
  if(zombie==null)return null;CureContext c=cureContexts.remove(zombie.toString());if(c!=null)setDirty();return c;
 }
 boolean removeCureContext(UUID zombie){
  if(zombie==null)return false;boolean r=cureContexts.remove(zombie.toString())!=null;if(r)setDirty();return r;
 }
 boolean isStage3Ready(UUID id){WeaponRecord r=getWeapon(id);return r!=null&&"sword".equals(r.weaponType())&&getQuestProgress(id).isComplete();}
 public void markDirty(){setDirty();}
 public record WeaponRecord(String weaponType,String state,long createdAt){}
 public record CureContext(String playerUuid,String weaponUuid,String dimension,long startedAt){}
 enum Quest{
  DEFENDER(5),SLAYER(500),SHIELD(100),GUARDIAN(100),CURE(50);
  private final int max;Quest(int max){this.max=max;}int maximum(){return max;}
 }
 public record QuestProgress(int defenderOfTheRealm,int slayersDuty,int shieldOfTheRealm,int guardianOfTheVillage,int aCureForThePlague){
  public static final QuestProgress EMPTY=new QuestProgress(0,0,0,0,0);
  public QuestProgress{
   defenderOfTheRealm=clamp(defenderOfTheRealm,5);slayersDuty=clamp(slayersDuty,500);shieldOfTheRealm=clamp(shieldOfTheRealm,100);
   guardianOfTheVillage=clamp(guardianOfTheVillage,100);aCureForThePlague=clamp(aCureForThePlague,50);
  }
  private static int clamp(int v,int max){return Math.max(0,Math.min(max,v));}
  int value(Quest q){return switch(q){case DEFENDER->defenderOfTheRealm;case SLAYER->slayersDuty;case SHIELD->shieldOfTheRealm;case GUARDIAN->guardianOfTheVillage;case CURE->aCureForThePlague;};}
  QuestProgress withValue(Quest q,int v){return switch(q){
   case DEFENDER->new QuestProgress(v,slayersDuty,shieldOfTheRealm,guardianOfTheVillage,aCureForThePlague);
   case SLAYER->new QuestProgress(defenderOfTheRealm,v,shieldOfTheRealm,guardianOfTheVillage,aCureForThePlague);
   case SHIELD->new QuestProgress(defenderOfTheRealm,slayersDuty,v,guardianOfTheVillage,aCureForThePlague);
   case GUARDIAN->new QuestProgress(defenderOfTheRealm,slayersDuty,shieldOfTheRealm,v,aCureForThePlague);
   case CURE->new QuestProgress(defenderOfTheRealm,slayersDuty,shieldOfTheRealm,guardianOfTheVillage,v);
  };}
  public boolean isComplete(){return defenderOfTheRealm>=5&&slayersDuty>=500&&shieldOfTheRealm>=100&&guardianOfTheVillage>=100&&aCureForThePlague>=50;}
 }
}
