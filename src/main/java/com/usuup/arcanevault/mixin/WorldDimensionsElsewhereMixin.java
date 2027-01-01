package com.usuup.arcanevault.mixin;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.dimension.LevelStem;
import net.minecraft.world.level.levelgen.FlatLevelSource;
import net.minecraft.world.level.levelgen.WorldDimensions;
import net.minecraft.world.level.levelgen.flat.FlatLevelGeneratorSettings;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.usuup.arcanevault.ArcaneVault;
import com.usuup.arcanevault.ElsewhereContent;

/**
 * Adds Elsewhere to the saved WorldDimensions map while a world is being loaded.
 * This is required for existing saves: a datapack dimension JSON alone does not
 * append a new LevelStem to the dimensions already persisted in level.dat.
 */
@Mixin(WorldDimensions.class)
public abstract class WorldDimensionsElsewhereMixin {
    @Shadow @Final @Mutable
    private Map<ResourceKey<LevelStem>, LevelStem> dimensions;

    @Inject(method = "<init>(Ljava/util/Map;)V", at = @At("RETURN"))
    private void arcanevault$addElsewhereFromMap(
            Map<ResourceKey<LevelStem>, LevelStem> dimensions,
            CallbackInfo ci
    ) {
        arcanevault$ensureElsewhereStem();
    }

    @Inject(method = "<init>(Lnet/minecraft/core/Registry;)V", at = @At("RETURN"))
    private void arcanevault$addElsewhereFromRegistry(
            Registry<LevelStem> registry,
            CallbackInfo ci
    ) {
        arcanevault$ensureElsewhereStem();
    }

    @Unique
    private void arcanevault$ensureElsewhereStem() {
        if (this.dimensions.containsKey(ElsewhereContent.ELSEWHERE_STEM_KEY)) {
            return;
        }

        LevelStem overworld = this.dimensions.get(LevelStem.OVERWORLD);
        if (overworld == null) {
            ArcaneVault.LOGGER.warn("[ArcaneVault/Elsewhere] dimension_stem_injection_skipped reason=overworld_stem_missing");
            return;
        }

        Identifier basaltDeltasId = ElsewhereContent.BASALT_DELTAS_BIOME_KEY.identifier();
        Holder<Biome> basaltDeltas = this.dimensions.values().stream()
                .flatMap(stem -> stem.generator().getBiomeSource().possibleBiomes().stream())
                .filter(holder -> holder.unwrapKey()
                        .map(key -> key.identifier().equals(basaltDeltasId))
                        .orElse(false))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(
                        "Vanilla minecraft:basalt_deltas biome holder was not found in the loaded dimension registries."
                ));

        FlatLevelGeneratorSettings settings = new FlatLevelGeneratorSettings(
                Optional.empty(),
                basaltDeltas,
                List.of()
        );
        LevelStem elsewhere = new LevelStem(overworld.type(), new FlatLevelSource(settings));

        Map<ResourceKey<LevelStem>, LevelStem> updatedDimensions = new LinkedHashMap<>(this.dimensions);
        updatedDimensions.put(ElsewhereContent.ELSEWHERE_STEM_KEY, elsewhere);
        this.dimensions = Collections.unmodifiableMap(updatedDimensions);

        ArcaneVault.LOGGER.info("[ArcaneVault/Elsewhere] dimension_stem_injected id=arcanevault:elsewhere biome=minecraft:basalt_deltas generator=empty_flat");
    }
}
