package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Client heartbeat for a held Broadwork mining click; held=false releases the session. */
public record BroadworkMiningHoldPayload(boolean held, BlockPos pos) implements CustomPacketPayload {
    public static final Type<BroadworkMiningHoldPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "broadwork_mining_hold"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BroadworkMiningHoldPayload> CODEC =
            StreamCodec.of((buffer, payload) -> {
                        buffer.writeBoolean(payload.held());
                        buffer.writeLong(payload.pos().asLong());
                    },
                    buffer -> new BroadworkMiningHoldPayload(buffer.readBoolean(), BlockPos.of(buffer.readLong())));
    @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
