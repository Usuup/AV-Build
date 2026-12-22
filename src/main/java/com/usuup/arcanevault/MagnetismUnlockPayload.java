package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record MagnetismUnlockPayload() implements CustomPacketPayload {
    public static final Type<MagnetismUnlockPayload> TYPE=new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"magnetism_unlock"));
    public static final StreamCodec<RegistryFriendlyByteBuf,MagnetismUnlockPayload> CODEC=StreamCodec.of((b,p)->{},b->new MagnetismUnlockPayload());
    @Override public Type<? extends CustomPacketPayload> type(){return TYPE;}
}
