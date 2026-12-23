package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SmartMineSelectorTogglePayload() implements CustomPacketPayload {
    public static final Type<SmartMineSelectorTogglePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "smart_mine_selector_toggle"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SmartMineSelectorTogglePayload> CODEC =
            StreamCodec.of((buffer, payload) -> {}, buffer -> new SmartMineSelectorTogglePayload());

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
