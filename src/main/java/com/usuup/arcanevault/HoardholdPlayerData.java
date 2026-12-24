package com.usuup.arcanevault;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Persistent player-owned Hoardhold state. Drawer templates always use a vanilla-valid count of one. */
public record HoardholdPlayerData(int level, int processedBlocks, List<Drawer> drawers) {
    public static final Codec<Drawer> DRAWER_CODEC = RecordCodecBuilder.create(i -> i.group(
            ItemStack.CODEC.fieldOf("item").forGetter(Drawer::item),
            Codec.INT.optionalFieldOf("count", 0).forGetter(Drawer::count)
    ).apply(i, Drawer::new));

    public static final Codec<HoardholdPlayerData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.optionalFieldOf("level", 0).forGetter(HoardholdPlayerData::level),
            Codec.INT.optionalFieldOf("processed_blocks", 0).forGetter(HoardholdPlayerData::processedBlocks),
            DRAWER_CODEC.listOf().optionalFieldOf("drawers", List.of()).forGetter(HoardholdPlayerData::drawers)
    ).apply(i, HoardholdPlayerData::new));

    public HoardholdPlayerData {
        level = Math.max(0, Math.min(7, level));
        processedBlocks = Math.max(0, Math.min(6144, processedBlocks));
        ArrayList<Drawer> valid = new ArrayList<>(2);
        if (drawers != null) {
            for (Drawer drawer : drawers) {
                if (drawer != null && !drawer.item().isEmpty() && drawer.count() > 0 && valid.size() < 2) {
                    valid.add(drawer);
                }
            }
        }
        drawers = List.copyOf(valid);
    }

    public static HoardholdPlayerData empty() {
        return new HoardholdPlayerData(0, 0, List.of());
    }

    public record Drawer(ItemStack item, int count) {
        public Drawer {
            item = item == null || item.isEmpty() ? ItemStack.EMPTY : item.copyWithCount(1);
            count = item.isEmpty() ? 0 : Math.max(0, Math.min(512, count));
        }
    }
}
