package com.usuup.arcanevault;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.util.RandomSource;

import java.util.Set;

/** Two-way interaction point for Overworld <-> Elsewhere. */
public final class RuinBlock extends Block {
    public RuinBlock(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useWithoutItem(
            BlockState state,
            Level level,
            BlockPos pos,
            Player player,
            BlockHitResult hit
    ) {
        if (!(player instanceof ServerPlayer serverPlayer) || !(level instanceof ServerLevel source)) {
            return InteractionResult.SUCCESS;
        }

        ServerLevel overworld = source.getServer().overworld();
        ServerLevel elsewhere = source.getServer().getLevel(ElsewhereContent.ELSEWHERE_KEY);
        if (elsewhere == null) {
            ArcaneVault.LOGGER.error("Elsewhere dimension is not available; Ruin interaction was cancelled.");
            return InteractionResult.FAIL;
        }

        if (source.dimension().equals(Level.OVERWORLD)) {
            ElsewhereReplicationService.requestEntry(serverPlayer, pos);
            return InteractionResult.SUCCESS;
        }
        if (!source.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            return InteractionResult.PASS;
        }

        ElsewhereProtectionService.onPlayerReturned(serverPlayer);

        // The replica keeps the same coordinates, so the originating Ruin is at this exact position.
        serverPlayer.teleportTo(
                overworld,
                pos.getX() + 0.5D,
                pos.getY() + 1.0D,
                pos.getZ() + 0.5D,
                Set.of(),
                serverPlayer.getYRot(),
                serverPlayer.getXRot(),
                false
        );
        spawnRuinParticles(overworld, pos);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.sendParticles(
                ParticleTypes.PORTAL,
                pos.getX() + 0.5D,
                pos.getY() + 0.65D,
                pos.getZ() + 0.5D,
                3,
                0.28D,
                0.35D,
                0.28D,
                0.015D
        );
    }

    private static void spawnRuinParticles(ServerLevel level, BlockPos pos) {
        level.sendParticles(
                ParticleTypes.PORTAL,
                pos.getX() + 0.5D,
                pos.getY() + 0.7D,
                pos.getZ() + 0.5D,
                36,
                0.45D,
                0.55D,
                0.45D,
                0.12D
        );
    }
}
