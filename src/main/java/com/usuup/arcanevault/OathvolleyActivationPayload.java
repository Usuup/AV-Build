package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record OathvolleyActivationPayload(int ability) implements CustomPacketPayload {
 public static final Type<OathvolleyActivationPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathvolley_activate"));
 public static final StreamCodec<RegistryFriendlyByteBuf,OathvolleyActivationPayload> CODEC=StreamCodec.of((b,p)->b.writeVarInt(p.ability()),b->new OathvolleyActivationPayload(b.readVarInt()));
 public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
