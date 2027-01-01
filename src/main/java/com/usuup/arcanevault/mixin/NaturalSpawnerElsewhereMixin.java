package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.ElsewhereContent;
import com.usuup.arcanevault.ArcaneVault;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.NaturalSpawner;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.chunk.LevelChunk;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** Prevents natural mob spawning in the shared Elsewhere dimension. */
@Mixin(NaturalSpawner.class)
public abstract class NaturalSpawnerElsewhereMixin {
    @Inject(method = "spawnForChunk", at = @At("HEAD"), cancellable = true)
    private static void arcanevault$cancelElsewhereNaturalSpawns(
            ServerLevel level,
            LevelChunk chunk,
            NaturalSpawner.SpawnState spawnState,
            List<MobCategory> categories,
            CallbackInfo ci
    ) {
        if (level.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            ArcaneVault.LOGGER.info("[ArcaneVault/Elsewhere] natural_spawn_attempt entity_type=category_batch categories={} spawn_x={} spawn_z={} spawn_reason=NATURAL dibatalkan=true", categories, chunk.getPos().getMinBlockX() + 8, chunk.getPos().getMinBlockZ() + 8);
            ci.cancel();
        }
    }

    @Inject(method = "spawnMobsForChunkGeneration", at = @At("HEAD"), cancellable = true)
    private static void arcanevault$cancelElsewhereGenerationSpawns(
            ServerLevelAccessor level,
            BlockPos origin,
            ChunkPos chunkPos,
            RandomSource random,
            CallbackInfo ci
    ) {
        if (level.getLevel().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            ArcaneVault.LOGGER.info("[ArcaneVault/Elsewhere] natural_spawn_attempt entity_type=category_batch spawn_x={} spawn_y={} spawn_z={} spawn_reason=CHUNK_GENERATION dibatalkan=true", origin.getX(), origin.getY(), origin.getZ());
            ci.cancel();
        }
    }
}
