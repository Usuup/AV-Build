package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record OathvolleyHudSyncPayload(boolean visible,int level,int charges,int skyfallCooldownTicks,int pinningCooldownTicks) implements CustomPacketPayload {
 public static final Type<OathvolleyHudSyncPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathvolley_hud_sync"));
 public static final StreamCodec<RegistryFriendlyByteBuf,OathvolleyHudSyncPayload> CODEC=StreamCodec.of((b,p)->{b.writeBoolean(p.visible());b.writeVarInt(p.level());b.writeVarInt(p.charges());b.writeVarInt(p.skyfallCooldownTicks());b.writeVarInt(p.pinningCooldownTicks());},b->new OathvolleyHudSyncPayload(b.readBoolean(),b.readVarInt(),b.readVarInt(),b.readVarInt(),b.readVarInt()));
 public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
