package com.usuup.arcanevault;

import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.dimension.LevelStem;

/** Registry keys and content for the shared Elsewhere dimension. */
public final class ElsewhereContent {
    public static final ResourceKey<Level> ELSEWHERE_KEY = ResourceKey.create(
            Registries.DIMENSION,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere")
    );

    public static final ResourceKey<LevelStem> ELSEWHERE_STEM_KEY = ResourceKey.create(
            Registries.LEVEL_STEM,
            Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere")
    );

    public static final ResourceKey<Biome> BASALT_DELTAS_BIOME_KEY = ResourceKey.create(
            Registries.BIOME,
            Identifier.fromNamespaceAndPath("minecraft", "basalt_deltas")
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

    public static boolean shouldSuppressNaturalSpawning(Level level) {
        return level.dimension().equals(ELSEWHERE_KEY);
    }
}
