package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.List;

public record LeylineFlexSyncPayload(List<String> itemIds) implements CustomPacketPayload {
    public static final Type<LeylineFlexSyncPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "leyline_flex_sync"));

    public static final StreamCodec<RegistryFriendlyByteBuf, LeylineFlexSyncPayload> CODEC =
            StreamCodec.of(
                    (buffer, payload) -> {
                        buffer.writeVarInt(payload.itemIds().size());
                        for (String itemId : payload.itemIds()) {
                            buffer.writeUtf(itemId);
                        }
                    },
                    buffer -> {
                        int size = buffer.readVarInt();
                        if (size < 0 || size > 4096) {
                            throw new IllegalArgumentException("Invalid Leyline item-list size: " + size);
                        }
                        List<String> itemIds = new ArrayList<>(size);
                        for (int i = 0; i < size; i++) {
                            itemIds.add(buffer.readUtf(256));
                        }
                        return new LeylineFlexSyncPayload(itemIds);
                    }
            );

    public LeylineFlexSyncPayload {
        itemIds = List.copyOf(itemIds);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
