package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/** Persistent UUID-owned Hoardhold data. Each reserve drawer keeps its own identity. */
public record HoardholdPlayerData(int level, int processedBlocks, List<Drawer> drawers) {
    private static final Codec<UUID> UUID_CODEC = Codec.STRING.xmap(UUID::fromString, UUID::toString);

    public static final Codec<Drawer> DRAWER_CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Drawer::item),
            Codec.INT.optionalFieldOf("count", 0).forGetter(Drawer::count),
            UUID_CODEC.optionalFieldOf("id").forGetter(drawer -> Optional.of(drawer.id()))
    ).apply(i, (item, count, id) -> new Drawer(item, count, id.orElseGet(UUID::randomUUID))));

    public static final Codec<HoardholdPlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("level", 0).forGetter(HoardholdPlayerData::level),
            Codec.INT.optionalFieldOf("processed_blocks", 0).forGetter(HoardholdPlayerData::processedBlocks),
            DRAWER_CODEC.listOf().optionalFieldOf("drawers", List.of()).forGetter(HoardholdPlayerData::drawers)
    ).apply(i, HoardholdPlayerData::new));

    public HoardholdPlayerData {
        level = Math.max(0, Math.min(7, level));
        processedBlocks = Math.max(0, Math.min(6144, processedBlocks));
        ArrayList<Drawer> valid = new ArrayList<>();
        if (drawers != null) {
            for (Drawer drawer : drawers) {
                if (drawer == null || drawer.item().isEmpty() || drawer.item().getMaxStackSize() <= 1
                        || drawer.count() <= 0) continue;
                // Never coalesce equal item/component templates: each entry is an independent reserve.
                valid.add(drawer);
            }
        }
        drawers = List.copyOf(valid);
    }

    public static HoardholdPlayerData empty() {
        return new HoardholdPlayerData(0, 0, List.of());
    }

    public record Drawer(ItemStack item, int count, UUID id) {
        public Drawer(ItemStack item, int count) {
            this(item, count, UUID.randomUUID());
        }

        public Drawer {
            item = item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
            id = id == null ? UUID.randomUUID() : id;
            // Preserve legacy counts verbatim. Capacity changes must never delete saved items.
            count = item.isEmpty() ? 0 : Math.max(0, count);
        }
    }
}
