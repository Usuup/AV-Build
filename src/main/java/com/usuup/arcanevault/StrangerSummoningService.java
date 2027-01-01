package com.usuup.arcanevault;

import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;

public final class StrangerSummoningService {
    private StrangerSummoningService() {}

    public static void register() {
        UseBlockCallback.EVENT.register(StrangerSummoningService::onUseBlock);
    }

    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || !(player instanceof ServerPlayer serverPlayer)
                || !(level instanceof ServerLevel serverLevel)
                || !serverLevel.dimension().equals(ElsewhereContent.ELSEWHERE_KEY)) {
            return InteractionResult.PASS;
        }

        BlockPos clicked = hit.getBlockPos();
        BlockPos base = isGlassColumn(level, clicked) ? clicked
                : isGlassColumn(level, clicked.below()) ? clicked.below() : null;
        if (base == null) return InteractionResult.PASS;

        // Keep one active encounter in the immediate area; a second summon cannot stack bosses.
        if (!serverLevel.getEntitiesOfClass(StrangerEntity.class,
                serverPlayer.getBoundingBox().inflate(256.0D), StrangerEntity::isAlive).isEmpty()) {
            serverPlayer.sendSystemMessage(Component.literal("The reflection is already occupied."), true);
            return InteractionResult.FAIL;
        }

        Direction outward = serverPlayer.getDirection();
        BlockPos spawnBlock = base.relative(outward, 1);
        double spawnX = spawnBlock.getX() + 0.5D;
        double spawnY = spawnBlock.getY();
        double spawnZ = spawnBlock.getZ() + 0.5D;

        if (!serverLevel.getBlockState(spawnBlock).isAir()
                || !serverLevel.getBlockState(spawnBlock.above()).isAir()
                || !serverLevel.getBlockState(spawnBlock.below()).isSolid()) {
            serverPlayer.sendSystemMessage(Component.literal("The reflection has no room to emerge."), true);
            return InteractionResult.FAIL;
        }

        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(
                serverLevel, EntitySpawnReason.TRIGGERED);
        if (stranger == null) return InteractionResult.FAIL;

        stranger.setPos(spawnX, spawnY, spawnZ);
        stranger.setYRot(serverPlayer.getYRot() + 180.0F);
        stranger.setXRot(0.0F);
        stranger.captureEquipment(serverPlayer);
        stranger.setTarget(serverPlayer);
        stranger.setCustomName(Component.literal("The Stranger"));
        stranger.setCustomNameVisible(true);

        if (!serverLevel.addFreshEntity(stranger)) {
            return InteractionResult.FAIL;
        }

        // Consume both ordinary-glass blocks only after the boss successfully spawns.
        ElsewhereProtectionService.onSystemBlockRemoved(serverLevel, base);
        ElsewhereProtectionService.onSystemBlockRemoved(serverLevel, base.above());
        level.setBlock(base, Blocks.AIR.defaultBlockState(), 3);
        level.setBlock(base.above(), Blocks.AIR.defaultBlockState(), 3);
        return InteractionResult.SUCCESS;
    }

    private static boolean isGlassColumn(Level level, BlockPos base) {
        return level.getBlockState(base).is(Blocks.GLASS)
                && level.getBlockState(base.above()).is(Blocks.GLASS);
    }
}
