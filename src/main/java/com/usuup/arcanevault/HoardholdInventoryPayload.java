package com.usuup.arcanevault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Changed-only server snapshot for item identities with an active Hoardhold reserve. */
public record HoardholdInventoryPayload(List<Entry> entries) implements CustomPacketPayload {
    public static final Type<HoardholdInventoryPayload> TYPE = new Type<>(
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "hoardhold_inventory"));

    private static final StreamCodec<RegistryFriendlyByteBuf, Entry> ENTRY_CODEC = StreamCodec.of(
            (buffer, entry) -> {
                ItemStack.STREAM_CODEC.encode(buffer, entry.item());
                buffer.writeVarInt(entry.inventoryCount());
                buffer.writeVarInt(entry.storedCount());
                buffer.writeVarInt(entry.maximum());
            },
            buffer -> new Entry(ItemStack.STREAM_CODEC.decode(buffer),
                    buffer.readVarInt(), buffer.readVarInt(), buffer.readVarInt()));

    public static final StreamCodec<RegistryFriendlyByteBuf, HoardholdInventoryPayload> CODEC = StreamCodec.of(
            (buffer, payload) -> {
                buffer.writeVarInt(payload.entries().size());
                for (Entry entry : payload.entries()) ENTRY_CODEC.encode(buffer, entry);
            },
            buffer -> {
                int size = Math.max(0, Math.min(4096, buffer.readVarInt()));
                ArrayList<Entry> entries = new ArrayList<>(size);
                for (int i = 0; i < size; i++) entries.add(ENTRY_CODEC.decode(buffer));
                return new HoardholdInventoryPayload(entries);
            });

    public HoardholdInventoryPayload {
        entries = entries == null ? List.of() : List.copyOf(entries);
    }

    public boolean sameValues(HoardholdInventoryPayload other) {
        if (other == null || entries.size() != other.entries.size()) return false;
        for (Entry entry : entries) {
            Entry match = other.find(entry.item());
            if (match == null || match.inventoryCount() != entry.inventoryCount()
                    || match.storedCount() != entry.storedCount() || match.maximum() != entry.maximum()) return false;
        }
        return true;
    }

    public Entry find(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        for (Entry entry : entries) {
            if (ItemStack.isSameItemSameComponents(entry.item(), stack)) return entry;
        }
        return null;
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public record Entry(ItemStack item, int inventoryCount, int storedCount, int maximum) {
        public Entry {
            item = item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
            inventoryCount = Math.max(0, inventoryCount);
            storedCount = Math.max(0, storedCount);
            maximum = Math.max(0, maximum);
        }

        public int totalCount() {
            return inventoryCount + storedCount;
        }
    }
}
