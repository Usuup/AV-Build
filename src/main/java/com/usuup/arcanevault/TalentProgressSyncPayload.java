package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import java.util.ArrayList;
import java.util.List;
public record TalentProgressSyncPayload(List<String> unlockedAdvancements) implements CustomPacketPayload {
 public static final Type<TalentProgressSyncPayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"talent_progress_sync"));
 public static final StreamCodec<RegistryFriendlyByteBuf,TalentProgressSyncPayload> CODEC = StreamCodec.of((buffer,payload)->{
  buffer.writeVarInt(payload.unlockedAdvancements().size()); for(String id:payload.unlockedAdvancements()) buffer.writeUtf(id);
 },buffer->{int size=Math.max(0,Math.min(4096,buffer.readVarInt()));List<String> ids=new ArrayList<>(size);for(int i=0;i<size;i++)ids.add(buffer.readUtf(256));return new TalentProgressSyncPayload(List.copyOf(ids));});
 public TalentProgressSyncPayload { unlockedAdvancements=List.copyOf(unlockedAdvancements); }
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}