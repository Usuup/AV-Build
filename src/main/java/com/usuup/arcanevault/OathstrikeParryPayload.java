package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record OathstrikeParryPayload(boolean pressed) implements CustomPacketPayload {
 public static final Type<OathstrikeParryPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathstrike_parry"));
 public static final StreamCodec<RegistryFriendlyByteBuf,OathstrikeParryPayload> CODEC=StreamCodec.of((buf,p)->buf.writeBoolean(p.pressed()),buf->new OathstrikeParryPayload(buf.readBoolean()));
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
