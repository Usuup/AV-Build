package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
public record GlowcapStatePayload(boolean active) implements CustomPacketPayload {
    public static final Type<GlowcapStatePayload> TYPE = new Type<>(Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "glowcap_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GlowcapStatePayload> CODEC = StreamCodec.of(
            (buffer,payload)->buffer.writeBoolean(payload.active()), buffer->new GlowcapStatePayload(buffer.readBoolean()));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
