package com.usuup.arcanevault;

import net.fabricmc.fabric.api.itemgroup.v1.ItemGroupEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.core.Registry;

/** Registries for the first Elsewhere foundation. */
public final class ElsewhereContent {
    public static final ResourceKey<Level> ELSEWHERE_KEY = ResourceKey.create(
            Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere")
    );

    public static final Block RUIN = Registry.register(
            BuiltInRegistries.BLOCK,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ruin"),
            new RuinBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(
                            Registries.BLOCK,
                            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ruin")
                    ))
                    .strength(-1.0F)
                    .noLootTable()
                    .randomTicks())
    );

    private ElsewhereContent() {}

    public static void register() {
        ItemGroupEvents.modifyEntriesEvent(CreativeModeTabs.FUNCTIONAL_BLOCKS).register(entries -> entries.accept(RUIN));
        Registry.register(
                BuiltInRegistries.ITEM,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ruin"),
                new BlockItem(RUIN, new Item.Properties()
                        .setId(ResourceKey.create(
                                Registries.ITEM,
                                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "ruin")
                        ))
                        .useBlockDescriptionPrefix())
        );
    }
}
