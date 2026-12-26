package com.usuup.arcanevault;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
/** Client request to unlock the Photosynthesis Passive Talent. */
public record PhotosynthesisUnlockPayload() implements CustomPacketPayload {
    public static final Type<PhotosynthesisUnlockPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "photosynthesis_unlock"));
    public static final StreamCodec<RegistryFriendlyByteBuf, PhotosynthesisUnlockPayload> CODEC =
            StreamCodec.of((buffer, payload) -> { }, buffer -> new PhotosynthesisUnlockPayload());
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
