package com.usuup.arcanevault;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.advancements.AdvancementNode;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import java.util.ArrayList;
import java.util.List;
public final class TalentProgressSyncService {
 private TalentProgressSyncService(){}
 public static void register(){PayloadTypeRegistry.clientboundPlay().register(TalentProgressSyncPayload.TYPE,TalentProgressSyncPayload.CODEC);}
 public static void syncPlayer(ServerPlayer player){
  if(player==null||player.isRemoved()||player.level().getServer()==null||!ServerPlayNetworking.canSend(player,TalentProgressSyncPayload.TYPE))return;
  List<String> unlocked=new ArrayList<>();
  for(AdvancementNode node:player.level().getServer().getAdvancements().tree().nodes()){
   Identifier id=node.holder().id();if(!ArcaneVault.MOD_ID.equals(id.getNamespace())||!id.getPath().startsWith("talent_tree/"))continue;
   if(player.getAdvancements().getOrStartProgress(node.holder()).isDone())unlocked.add(id.toString());
  }
  ServerPlayNetworking.send(player,new TalentProgressSyncPayload(List.copyOf(unlocked)));
 }
}