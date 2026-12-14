package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record OathstrikeLungePayload(boolean activate) implements CustomPacketPayload {
 public static final Type<OathstrikeLungePayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathstrike_lunge"));
 public static final StreamCodec<RegistryFriendlyByteBuf,OathstrikeLungePayload> CODEC=StreamCodec.of((b,p)->b.writeBoolean(p.activate()),b->new OathstrikeLungePayload(b.readBoolean()));
 @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
