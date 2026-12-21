package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import java.util.UUID;
public record OathboundQuestSyncPayload(UUID weaponId,int defenderOfTheRealm,int slayersDuty,int shieldOfTheRealm,int guardianOfTheVillage,int aCureForThePlague,boolean questListHidden) implements CustomPacketPayload {
 public static final Type<OathboundQuestSyncPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathbound_quest_sync"));
 public static final StreamCodec<RegistryFriendlyByteBuf,OathboundQuestSyncPayload> CODEC=StreamCodec.of(
  (b,p)->{b.writeUUID(p.weaponId());b.writeVarInt(p.defenderOfTheRealm());b.writeVarInt(p.slayersDuty());b.writeVarInt(p.shieldOfTheRealm());b.writeVarInt(p.guardianOfTheVillage());b.writeVarInt(p.aCureForThePlague());b.writeBoolean(p.questListHidden());},
  b->new OathboundQuestSyncPayload(b.readUUID(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readBoolean()));
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
