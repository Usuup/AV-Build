package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record SmartMineSelectorStatePayload(boolean enabled) implements CustomPacketPayload {
    public static final Type<SmartMineSelectorStatePayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "smart_mine_selector_state"));
    public static final StreamCodec<RegistryFriendlyByteBuf, SmartMineSelectorStatePayload> CODEC =
            StreamCodec.of((buffer, payload) -> buffer.writeBoolean(payload.enabled()),
                    buffer -> new SmartMineSelectorStatePayload(buffer.readBoolean()));

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
