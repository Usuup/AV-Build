package com.usuup.arcanevault;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.illager.AbstractIllager;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import java.util.*;

public final class OathboundQuestService {
 private static final Map<UUID,Map<UUID,OathboundSavedData.QuestProgress>> LAST_SENT=new HashMap<>();
 private static int syncTicker;
 private OathboundQuestService(){}
 public static void register(){
  ServerLivingEntityEvents.AFTER_DEATH.register(OathboundQuestService::onAfterDeath);
  ServerLivingEntityEvents.MOB_CONVERSION.register((previous,converted,context)->{
   if(previous instanceof ZombieVillager zombie&&converted.getType() == EntityTypes.VILLAGER){
    MinecraftServer server=zombie.level().getServer();if(server!=null)completeCure(server,zombie.getUUID());
   }
  });
  ServerTickEvents.END_SERVER_TICK.register(server->{
   if(++syncTicker%20!=0)return;
   for(ServerPlayer player:server.getPlayerList().getPlayers())syncPlayer(player);
  });
 }
 private static void onAfterDeath(LivingEntity entity,DamageSource source){
  if(entity instanceof ZombieVillager zombie){
   MinecraftServer server=zombie.level().getServer();if(server!=null)OathboundSavedData.get(server).removeCureContext(zombie.getUUID());
  }
  if(source.getEntity() instanceof ServerPlayer player)recordHostileKill(player,entity,source.getDirectEntity()==player);
 }
 static void recordHostileKill(ServerPlayer player,LivingEntity victim,boolean directMelee){
  if(player==null||player.isRemoved()||victim==null||!directMelee)return;
  boolean hostile=victim instanceof Enemy,illager=victim instanceof AbstractIllager;
  if(!hostile&&!illager)return;
  MinecraftServer server=player.level().getServer();
  UUID weaponId=getRegisteredSwordUuid(player.getMainHandItem(),server);if(weaponId==null)return;
  OathboundSavedData data=OathboundSavedData.get(server);boolean changed=false;
  if(hostile)changed|=data.incrementQuest(weaponId,OathboundSavedData.Quest.SLAYER);
  if(illager)changed|=data.incrementQuest(weaponId,OathboundSavedData.Quest.GUARDIAN);
  if(changed)syncPlayer(player);
 }
 public static void onSuccessfulShieldBlock(ServerPlayer player){
  if(player==null||player.isRemoved())return;
  if(!player.getOffhandItem().is(Items.SHIELD)||PreservationEnchantment.getPreservationLevel(player.getOffhandItem())<3)return;
  MinecraftServer server=player.level().getServer();UUID id=getRegisteredSwordUuidInInventory(player);if(id==null)return;
  if(OathboundSavedData.get(server).incrementQuest(id,OathboundSavedData.Quest.SHIELD))syncPlayer(player);
 }
 public static void onRaidVictory(ServerLevel level,Raid raid,int raidId){
  String dimension=level.dimension().toString();
  List<ServerPlayer> eligible=level.getPlayers(p->p.isAlive()&&level.getRaidAt(p.blockPosition())==raid);
  creditRaidVictory(level.getServer(),dimension,raidId,eligible);
 }
 static void creditRaidVictory(MinecraftServer server,String dimension,int raidId,List<ServerPlayer> eligible){
  if(server==null)return;OathboundSavedData data=OathboundSavedData.get(server);
  if(!data.claimRaidVictory(dimension,raidId))return;
  Set<UUID> credited=new HashSet<>();
  for(ServerPlayer player:eligible){
   UUID id=getRegisteredSwordUuidInInventory(player);
   if(id==null||!credited.add(id))continue;
   if(data.incrementQuest(id,OathboundSavedData.Quest.DEFENDER))syncPlayer(player);
  }
 }
 public static void recordCureStart(ZombieVillager zombie,ServerPlayer player){
  if(zombie==null||player==null||player.isRemoved())return;
  MinecraftServer server=player.level().getServer();UUID id=getRegisteredSwordUuidInInventory(player);if(id==null)return;
  OathboundSavedData.get(server).recordCureStart(zombie.getUUID(),player.getUUID(),id,
   zombie.level().dimension().toString(),zombie.level().getGameTime());
 }
 public static void completeCure(MinecraftServer server,UUID zombieId){
  if(server==null||zombieId==null)return;
  OathboundSavedData data=OathboundSavedData.get(server);OathboundSavedData.CureContext context=data.takeCureContext(zombieId);
  if(context==null)return;UUID id;
  try{id=UUID.fromString(context.weaponUuid());}catch(IllegalArgumentException e){return;}
  if(getRegisteredSwordUuid(id,data)==null)return;
  if(data.incrementQuest(id,OathboundSavedData.Quest.CURE)){
   try{ServerPlayer initiator=server.getPlayerList().getPlayer(UUID.fromString(context.playerUuid()));if(initiator!=null)syncPlayer(initiator);}
   catch(IllegalArgumentException ignored){ }
  }
 }
 public static void syncPlayer(ServerPlayer player){
  if(player==null||player.isRemoved())return;MinecraftServer server=player.level().getServer();if(server==null)return;
  OathboundSavedData data=OathboundSavedData.get(server);
  Map<UUID,OathboundSavedData.QuestProgress> sent=LAST_SENT.computeIfAbsent(player.getUUID(),k->new HashMap<>());
  for(int slot=0;slot<player.getInventory().getContainerSize();slot++){
   UUID id=getRegisteredSwordUuid(player.getInventory().getItem(slot),server);if(id==null)continue;
   OathboundSavedData.QuestProgress p=data.getQuestProgress(id);
   if(player.connection!=null&&!p.equals(sent.get(id))){
    ServerPlayNetworking.send(player,new OathboundQuestSyncPayload(id,p.defenderOfTheRealm(),p.slayersDuty(),
     p.shieldOfTheRealm(),p.guardianOfTheVillage(),p.aCureForThePlague()));sent.put(id,p);
   }
   awardMilestones(player,p);
  }
 }
 private static void awardMilestones(ServerPlayer p,OathboundSavedData.QuestProgress q){
  award(p,"defender_of_the_realm",q.defenderOfTheRealm()>=5);
  award(p,"slayers_duty",q.slayersDuty()>=500);
  award(p,"shield_of_the_realm",q.shieldOfTheRealm()>=100);
  award(p,"guardian_of_the_village",q.guardianOfTheVillage()>=100);
  award(p,"a_cure_for_the_plague",q.aCureForThePlague()>=50);
 }
 private static void award(ServerPlayer p,String path,boolean complete){
  if(!complete)return;
  AdvancementHolder a=p.level().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,path));
  if(a!=null&&!p.getAdvancements().getOrStartProgress(a).isDone())p.getAdvancements().award(a,"complete");
 }
 public static boolean canUnlockStage3(ServerPlayer player,ItemStack stack){
  if(player==null||player.isRemoved())return false;
  UUID id=OathboundService.getWeaponUuid(stack);if(id==null)return false;
  MinecraftServer server=player.level().getServer();if(server==null||!OathboundSavedData.get(server).isStage3Ready(id))return false;
  for(int i=0;i<player.getInventory().getContainerSize();i++)
   if(id.equals(OathboundService.getWeaponUuid(player.getInventory().getItem(i))))return true;
  return false;
 }
 static UUID getRegisteredSwordUuidInInventory(ServerPlayer player){
  if(player==null||player.isRemoved())return null;
  MinecraftServer server=player.level().getServer();if(server==null)return null;
  for(int slot=0;slot<player.getInventory().getContainerSize();slot++){
   UUID id=getRegisteredSwordUuid(player.getInventory().getItem(slot),server);
   if(id!=null)return id;
  }
  return null;
 }
 static UUID getRegisteredSwordUuid(ItemStack stack,MinecraftServer server){
  if(server==null)return null;return getRegisteredSwordUuid(OathboundService.getWeaponUuid(stack),OathboundSavedData.get(server));
 }
 private static UUID getRegisteredSwordUuid(UUID id,OathboundSavedData data){
  if(id==null)return null;OathboundSavedData.WeaponRecord r=data.getWeapon(id);
  return r!=null&&"sword".equals(r.weaponType())?id:null;
 }
 public static void onDisconnect(ServerPlayer player){if(player!=null)LAST_SENT.remove(player.getUUID());}
}
