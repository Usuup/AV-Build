package com.usuup.arcanevault;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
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
 private static final Map<UUID,Map<UUID,QuestSyncSnapshot>> LAST_SENT=new HashMap<>();
 private record QuestSyncSnapshot(OathboundSavedData.QuestProgress progress,boolean questListHidden) {}
 private static int syncTicker;
 private OathboundQuestService(){}
 public static void register(){
  CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> registerCommands(dispatcher));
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
  UUID weaponId=OathboundService.isOwnedSword(player,player.getMainHandItem())
   ? OathboundService.getWeaponUuid(player.getMainHandItem()):null;if(weaponId==null)return;
  OathboundSavedData data=OathboundSavedData.get(server);boolean changed=false;
  if(hostile)changed|=data.incrementQuest(weaponId,OathboundSavedData.Quest.SLAYER);
  if(illager)changed|=data.incrementQuest(weaponId,OathboundSavedData.Quest.GUARDIAN);
  if(changed)syncPlayer(player);
 }
 public static void onSuccessfulShieldBlock(ServerPlayer player){
  if(player==null||player.isRemoved())return;
  if(!player.getOffhandItem().is(Items.SHIELD)||PreservationEnchantment.getPreservationLevel(player.getOffhandItem())<3)return;
  MinecraftServer server=player.level().getServer();UUID id=getHeldRegisteredSwordUuid(player);if(id==null)return;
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
   UUID id=getHeldRegisteredSwordUuid(player);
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
  UUID owner;
  try{owner=UUID.fromString(context.playerUuid());}catch(IllegalArgumentException e){return;}
  if(getRegisteredSwordUuid(id,data)==null||!data.isWeaponOwnedBy(owner,OathboundSavedData.WeaponCategory.SWORD,id))return;
  if(data.incrementQuest(id,OathboundSavedData.Quest.CURE)){
   try{ServerPlayer initiator=server.getPlayerList().getPlayer(UUID.fromString(context.playerUuid()));if(initiator!=null)syncPlayer(initiator);}
   catch(IllegalArgumentException ignored){ }
  }
 }
 private static void registerCommands(CommandDispatcher<CommandSourceStack> dispatcher){
  dispatcher.register(Commands.literal("arcanevault")
   .then(Commands.literal("quest").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
    .then(Commands.literal("complete").executes(c->completeHeldSword(c.getSource())))
    .then(Commands.literal("status").executes(c->showHeldSwordStatus(c.getSource())))
    .then(Commands.literal("reset").executes(c->resetHeldSwordProgress(c.getSource())))
    .then(Commands.literal("ready").executes(c->checkHeldSwordReady(c.getSource())))
    .then(Commands.literal("set")
     .then(setQuestCommand("defender",OathboundSavedData.Quest.DEFENDER,5))
     .then(setQuestCommand("slayer",OathboundSavedData.Quest.SLAYER,500))
     .then(setQuestCommand("shield",OathboundSavedData.Quest.SHIELD,100))
     .then(setQuestCommand("guardian",OathboundSavedData.Quest.GUARDIAN,100))
     .then(setQuestCommand("cure",OathboundSavedData.Quest.CURE,50)))
    .then(Commands.literal("add")
     .then(addQuestCommand("defender",OathboundSavedData.Quest.DEFENDER,5))
     .then(addQuestCommand("slayer",OathboundSavedData.Quest.SLAYER,500))
     .then(addQuestCommand("shield",OathboundSavedData.Quest.SHIELD,100))
     .then(addQuestCommand("guardian",OathboundSavedData.Quest.GUARDIAN,100))
     .then(addQuestCommand("cure",OathboundSavedData.Quest.CURE,50)))));
  dispatcher.register(Commands.literal("arcanevault")
   .then(Commands.literal("oathbound").requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
    .then(Commands.literal("reset")
     .executes(c->resetForgeHistory(c.getSource()))
     .then(Commands.argument("player",EntityArgument.player())
      .executes(c->resetForgeHistory(c.getSource(),EntityArgument.getPlayer(c,"player")))))));
 }
 private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> setQuestCommand(
   String name,OathboundSavedData.Quest quest,int maximum){
  return Commands.literal(name).then(Commands.argument("value",IntegerArgumentType.integer(0,maximum))
   .executes(c->setHeldQuestProgress(c.getSource(),quest,IntegerArgumentType.getInteger(c,"value"))));
 }
 private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> addQuestCommand(
   String name,OathboundSavedData.Quest quest,int maximum){
  return Commands.literal(name).then(Commands.argument("amount",IntegerArgumentType.integer(1,maximum))
   .executes(c->addHeldQuestProgress(c.getSource(),quest,IntegerArgumentType.getInteger(c,"amount")))
   .then(Commands.argument("player",EntityArgument.player())
    .executes(c->addPlayerQuestProgress(c.getSource(),quest,IntegerArgumentType.getInteger(c,"amount"),
     EntityArgument.getPlayer(c,"player")))));
 }
 private static int resetForgeHistory(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  return resetForgeHistory(source,source.getPlayerOrException());
 }
 private static int resetForgeHistory(CommandSourceStack source,ServerPlayer target){
  if(OathkeeperStage3SavedData.get(source.getServer()).get(target.getUUID())!=null){
   source.sendFailure(Component.literal("Cannot reset forge history while this player has an active Stage 3 Trial."));
   return 0;
  }
  int removed=OathboundService.resetForgeHistory(target);
  source.sendSuccess(()->Component.literal("Reset Oathbound forge history for "+target.getName().getString()
   +". Removed "+removed+" registered weapon record(s); held legacy swords were unmarked for testing."),true);
  return 1;
 }
 private static int completeHeldSword(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  ServerPlayer player=source.getPlayerOrException();
  UUID id=OathboundService.initializeOathboundForAdmin(player);
  if(id==null){source.sendFailure(Component.literal("Hold an unmarked Diamond/Netherite Sword or a registered Oathbound Sword."));return 0;}
  OathboundSavedData data=OathboundSavedData.get(source.getServer());
  if(!data.completeAllQuestProgress(id)){source.sendFailure(Component.literal("Could not complete quests for this registered Oathbound Sword."));return 0;}
  syncPlayer(player);
  source.sendSuccess(()->Component.literal("Oathbound quests completed: 5/5 Raids, 500/500 hostile kills, 100/100 Shield blocks, 100/100 Illager kills, 50/50 cures. Stage 3 ready."),false);
  return 1;
 }
 private static int showHeldSwordStatus(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  ServerPlayer player=source.getPlayerOrException();UUID id=getHeldRegisteredSwordUuid(player);
  if(id==null){source.sendFailure(Component.literal("Hold a registered Oathbound Sword."));return 0;}
  OathboundSavedData.QuestProgress p=OathboundSavedData.get(source.getServer()).getQuestProgress(id);
  source.sendSuccess(()->Component.literal("Oathbound quests — Raid "+p.defenderOfTheRealm()+"/5, hostile "+p.slayersDuty()+"/500, Shield "+p.shieldOfTheRealm()+"/100, Illager "+p.guardianOfTheVillage()+"/100, cures "+p.aCureForThePlague()+"/50."),false);
  return 1;
 }
 private static int resetHeldSwordProgress(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  ServerPlayer player=source.getPlayerOrException();UUID id=getHeldRegisteredSwordUuid(player);
  if(id==null){source.sendFailure(Component.literal("Hold a registered Oathbound Sword."));return 0;}
  OathboundSavedData.get(source.getServer()).resetQuestProgress(id);syncPlayer(player);
  source.sendSuccess(()->Component.literal("All five Oathbound quest counters were reset for this sword UUID."),false);return 1;
 }
 private static int checkHeldSwordReady(CommandSourceStack source) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  ServerPlayer player=source.getPlayerOrException();
  if(!canUnlockStage3(player,player.getMainHandItem())){source.sendFailure(Component.literal("This held Oathbound Sword is not Stage 3-ready."));return 0;}
  source.sendSuccess(()->Component.literal("This Oathbound Sword is Stage 3-ready."),false);return 1;
 }
 private static int setHeldQuestProgress(CommandSourceStack source,OathboundSavedData.Quest quest,int value) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  ServerPlayer player=source.getPlayerOrException();UUID id=getHeldRegisteredSwordUuid(player);
  if(id==null){source.sendFailure(Component.literal("Hold a registered Oathbound Sword."));return 0;}
  OathboundSavedData.get(source.getServer()).setQuestProgress(id,quest,value);syncPlayer(player);
  source.sendSuccess(()->Component.literal("Updated "+quest.name()+" progress to "+value+"/"+quest.maximum()+"."),false);return 1;
 }
 private static int addHeldQuestProgress(CommandSourceStack source,OathboundSavedData.Quest quest,int amount) throws com.mojang.brigadier.exceptions.CommandSyntaxException{
  return addPlayerQuestProgress(source,quest,amount,source.getPlayerOrException(),true);
 }
 private static int addPlayerQuestProgress(CommandSourceStack source,OathboundSavedData.Quest quest,int amount,ServerPlayer target){
  return addPlayerQuestProgress(source,quest,amount,target,false);
 }
 private static int addPlayerQuestProgress(CommandSourceStack source,OathboundSavedData.Quest quest,int amount,ServerPlayer target,boolean self) {
  UUID id=getRegisteredSwordUuidInInventory(target);
  if(id==null){source.sendFailure(Component.literal("No registered Oathbound Sword found in "+target.getName().getString()+"'s inventory."));return 0;}
  OathboundSavedData data=OathboundSavedData.get(source.getServer());
  data.addQuestProgress(id,quest,amount);syncPlayer(target);
  int value=data.getQuestProgress(id).value(quest);
  String targetName=target.getName().getString();
  source.sendSuccess(()->Component.literal("Added "+amount+" to "+quest.name()+" progress for "+targetName+": "+value+"/"+quest.maximum()+"."),false);
  return 1;
 }
 private static UUID getHeldRegisteredSwordUuid(ServerPlayer player){
  if(player==null||player.isRemoved()||!OathboundService.isOwnedSword(player,player.getMainHandItem()))return null;
  return OathboundService.getWeaponUuid(player.getMainHandItem());
 }
 public static void syncPlayer(ServerPlayer player){
  if(player==null||player.isRemoved())return;MinecraftServer server=player.level().getServer();if(server==null)return;
  OathboundSavedData data=OathboundSavedData.get(server);
  Map<UUID,QuestSyncSnapshot> sent=LAST_SENT.computeIfAbsent(player.getUUID(),k->new HashMap<>());
  for(int slot=0;slot<player.getInventory().getContainerSize();slot++){
   ItemStack ownedStack=player.getInventory().getItem(slot);
   UUID id=OathboundService.isOwnedSword(player,ownedStack)?OathboundService.getWeaponUuid(ownedStack):null;
   if(id==null)continue;
   OathboundSavedData.QuestProgress p=data.getQuestProgress(id);
   boolean questListHidden=OathkeeperStage3SavedData.get(server).hasClaimedSigil(id);
   QuestSyncSnapshot snapshot=new QuestSyncSnapshot(p,questListHidden);
   if(player.connection!=null&&!snapshot.equals(sent.get(id))){
    ServerPlayNetworking.send(player,new OathboundQuestSyncPayload(id,p.defenderOfTheRealm(),p.slayersDuty(),
     p.shieldOfTheRealm(),p.guardianOfTheVillage(),p.aCureForThePlague(),questListHidden));sent.put(id,snapshot);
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
  if(!OathboundService.isOwnedSword(player,stack))return false;
  UUID id=OathboundService.getWeaponUuid(stack);if(id==null)return false;
  MinecraftServer server=player.level().getServer();if(server==null||!OathboundSavedData.get(server).isStage3Ready(id))return false;
  for(int i=0;i<player.getInventory().getContainerSize();i++)
   if(id.equals(OathboundService.getWeaponUuid(player.getInventory().getItem(i))))return true;
  return false;
 }
 static UUID getRegisteredSwordUuidInInventory(ServerPlayer player){
  if(player==null||player.isRemoved())return null;
  for(int slot=0;slot<player.getInventory().getContainerSize();slot++){
   ItemStack stack=player.getInventory().getItem(slot);
   if(OathboundService.isOwnedSword(player,stack))return OathboundService.getWeaponUuid(stack);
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
