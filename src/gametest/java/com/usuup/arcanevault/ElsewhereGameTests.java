package com.usuup.arcanevault;

import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;

public final class ElsewhereGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void copiedSectionsRemainMutableAndDoNotCopyLiveEntities(GameTestHelper helper) {
        ServerLevel source = helper.getLevel();
        ServerLevel destination = source.getServer().getLevel(ElsewhereContent.ELSEWHERE_KEY);
        helper.assertTrue(destination != null, "Elsewhere dimension must be registered.");
        if (destination == null) {
            helper.fail("Elsewhere dimension is missing.");
            return;
        }

        BlockPos grassPos = helper.absolutePos(new BlockPos(2, 2, 2));
        BlockPos fluidPos = grassPos.east();
        int chunkX = grassPos.getX() >> 4;
        int chunkZ = grassPos.getZ() >> 4;

        source.setBlock(grassPos, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        var sheepType = BuiltInRegistries.ENTITY_TYPE.getValue(Identifier.fromNamespaceAndPath("minecraft", "sheep"));
        var sheep = sheepType.create(source);
        if (sheep != null) {
            sheep.moveTo(grassPos.getX() + 0.5D, grassPos.getY() + 1.0D, grassPos.getZ() + 0.5D,
                    0.0F, 0.0F);
            source.addFreshEntity(sheep);
        }

        ElsewhereReplicationService.copyChunk(source, destination, chunkX, chunkZ);
        helper.assertTrue(destination.getBlockState(grassPos).is(Blocks.GRASS_BLOCK),
                "The source grass block must be copied to the matching Elsewhere coordinates.");
        helper.assertTrue(destination.getEntitiesOfClass(Sheep.class,
                        new AABB(grassPos).inflate(16.0D)).isEmpty(),
                "Live entities such as sheep must never be copied into Elsewhere.");

        // Exercise post-copy section mutations and a scheduled fluid tick. These are
        // the same LevelChunkSection mutation paths used by grass decay and fluids.
        source.setBlock(grassPos, Blocks.DIRT.defaultBlockState(), 3);
        source.setBlock(fluidPos, Blocks.WATER.defaultBlockState(), 3);
        ElsewhereReplicationService.copyChunk(source, destination, chunkX, chunkZ);
        destination.setBlock(grassPos, Blocks.DIRT.defaultBlockState(), 3);
        destination.setBlock(fluidPos, Blocks.WATER.defaultBlockState(), 3);
        destination.scheduleTick(fluidPos, Fluids.WATER, 1);

        helper.runAtTickTime(2, () -> {
            helper.assertTrue(destination.getBlockState(grassPos).is(Blocks.DIRT),
                    "Copied sections must remain mutable after replication.");
            helper.assertTrue(destination.getFluidState(fluidPos).is(Fluids.WATER),
                    "Fluid blocks must remain valid after section replication.");
            helper.succeed();
        });
    }

    @GameTest
    public void elsewhereUsesBasaltBiomeWithoutAnyNaturalSpawners(GameTestHelper helper) {
        ServerLevel destination = helper.getLevel().getServer().getLevel(ElsewhereContent.ELSEWHERE_KEY);
        helper.assertTrue(destination != null, "Elsewhere dimension must be registered.");
        if (destination == null) {
            helper.fail("Elsewhere dimension is missing.");
            return;
        }
        var biomeHolder = destination.getBiome(BlockPos.ZERO);
        String biomeId = biomeHolder.unwrapKey().orElseThrow().toString();
        helper.assertTrue("arcanevault:elsewhere_basalt".equals(biomeId),
                "Elsewhere must use arcanevault:elsewhere_basalt.");
        var naturalSpawns = biomeHolder.value().getAttributes().applyModifier(
                EnvironmentAttributes.NATURAL_MOB_SPAWNS,
                EnvironmentAttributes.NATURAL_MOB_SPAWNS.defaultValue());
        for (MobCategory category : MobCategory.values()) {
            helper.assertTrue(naturalSpawns.getMobsToSpawn(category).unwrap().isEmpty(),
                    "Elsewhere biome must have no natural spawners in category " + category);
        }
        helper.assertTrue(destination.environmentAttributes().getValue(
                        EnvironmentAttributes.CREATURE_WORLD_GEN_SPAWN_PROBABILITY, BlockPos.ZERO) == 0.0F,
                "Elsewhere biome creature spawn probability must be zero.");
        helper.assertTrue(biomeHolder.value().getGenerationSettings().features().isEmpty()
                        && !biomeHolder.value().getGenerationSettings().getCarvers().iterator().hasNext(),
                "Elsewhere biome must have no configured features or carvers.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
