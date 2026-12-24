package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.SanctuaryService;
import net.minecraft.core.Holder;
import net.minecraft.world.level.chunk.ChunkGeneratorStructureState;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.placement.AbstractSpreadingStructurePlacement;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractSpreadingStructurePlacement.ExclusionZone.class)
public abstract class SanctuarySpawnExclusionZoneMixin {
    @Shadow @Final private Holder<StructureSet> otherSet;

    @Inject(method = "isPlacementForbidden", at = @At("HEAD"), cancellable = true)
    private void arcanevault$enforceWorldSpawnClearance(ChunkGeneratorStructureState state,
                                                        int sourceX, int sourceZ,
                                                        CallbackInfoReturnable<Boolean> cir) {
        boolean sanctuaryExclusion = otherSet.unwrapKey()
                .map(key -> key.identifier().equals(SanctuaryService.SPAWN_EXCLUSION_SET_ID))
                .orElse(false);
        if (!sanctuaryExclusion) return;

        // Preserve vanilla's exclusion-zone hook while extending its radius to cover the
        // complete Sanctuary footprint and guarantee at least 1,000 blocks from world spawn.
        cir.setReturnValue(!SanctuaryService.isSanctuaryPlacementAllowed(sourceX, sourceZ));
    }
}
