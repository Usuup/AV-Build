package com.usuup.arcanevault;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.core.Registry;

/** Registries for the first Elsewhere foundation. */
public final class ElsewhereContent {
    public static final ResourceKey<Level> ELSEWHERE_KEY = ResourceKey.create(
            Registries.DIMENSION,
            ResourceLocation.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere")
    );

    public static final Block RUIN = Registry.register(
            BuiltInRegistries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ruin"),
            new RuinBlock(BlockBehaviour.Properties.of()
                    .strength(-1.0F)
                    .noLootTable()
                    .randomTicks())
    );

    private ElsewhereContent() {}

    public static void register() {
        Registry.register(
                BuiltInRegistries.ITEM,
                ResourceLocation.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ruin"),
                new BlockItem(RUIN, new Item.Properties())
        );
    }
}
