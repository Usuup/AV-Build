package com.usuup.arcanevault;

import net.fabricmc.fabric.api.resource.v1.ResourceLoader;
import net.fabricmc.fabric.api.resource.v1.pack.PackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.core.Registry;

/** Registries and built-in datapack for the shared Elsewhere dimension. */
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
        var modContainer = FabricLoader.getInstance().getModContainer(ArcaneVault.MOD_ID)
                .orElseThrow(() -> new IllegalStateException("ArcaneVault mod container is unavailable."));
        boolean packRegistered = ResourceLoader.registerBuiltinPack(
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "elsewhere"),
                modContainer,
                PackActivationType.ALWAYS_ENABLED
        );
        if (!packRegistered) {
            throw new IllegalStateException("Failed to register the always-enabled ArcaneVault Elsewhere datapack.");
        }
        ArcaneVault.LOGGER.info("[ArcaneVault/Elsewhere] dimension_datapack_registered id=arcanevault:elsewhere activation=ALWAYS_ENABLED");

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
