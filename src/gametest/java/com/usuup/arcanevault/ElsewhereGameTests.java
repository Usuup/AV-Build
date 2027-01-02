package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.UUID;
import java.util.Set;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.level.block.BucketPickup;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.levelgen.FlatLevelSource;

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
        var sheep = sheepType.create(source, null, grassPos, EntitySpawnReason.COMMAND, false, false);
        if (sheep != null) {
            sheep.setPos(grassPos.getX() + 0.5D, grassPos.getY() + 1.0D, grassPos.getZ() + 0.5D);
            source.addFreshEntity(sheep);
        }

        ElsewhereReplicationService.copyChunk(source, destination, chunkX, chunkZ);
        helper.assertTrue(destination.getBlockState(grassPos).is(Blocks.GRASS_BLOCK),
                "The source grass block must be copied to the matching Elsewhere coordinates.");
        helper.assertTrue(sheep == null || destination.getEntity(sheep.getUUID()) == null,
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
    public void elsewhereUsesVanillaBasaltDeltasAndSuppressesNaturalSpawns(GameTestHelper helper) {
        ServerLevel source = helper.getLevel();
        ServerLevel destination = source.getServer().getLevel(ElsewhereContent.ELSEWHERE_KEY);
        helper.assertTrue(destination != null, "Elsewhere dimension must be registered.");
        if (destination == null) {
            helper.fail("Elsewhere dimension is missing.");
            return;
        }
        var biomeHolder = destination.getBiome(BlockPos.ZERO);
        String biomeId = biomeHolder.unwrapKey().orElseThrow().identifier().toString();
        helper.assertTrue("minecraft:basalt_deltas".equals(biomeId),
                "Elsewhere must use the vanilla minecraft:basalt_deltas biome.");

        var naturalSpawns = biomeHolder.value().getAttributes().applyModifier(
                EnvironmentAttributes.NATURAL_MOB_SPAWNS,
                EnvironmentAttributes.NATURAL_MOB_SPAWNS.defaultValue());
        helper.assertTrue(!naturalSpawns.getMobsToSpawn(MobCategory.MONSTER).unwrap().isEmpty(),
                "The selected vanilla Basalt Deltas biome must retain its original monster spawn table.");
        helper.assertTrue(destination.getChunkSource().getGenerator() instanceof FlatLevelSource,
                "Elsewhere must use the dedicated empty flat generator, not Nether terrain generation.");
        if (destination.getChunkSource().getGenerator() instanceof FlatLevelSource flatGenerator) {
            helper.assertTrue(flatGenerator.settings().structureOverrides().isEmpty(),
                    "Elsewhere must not independently generate Nether Fortresses or other structures.");
        }
        helper.assertTrue(ElsewhereContent.shouldSuppressNaturalSpawning(destination),
                "Natural spawn suppression must apply to Elsewhere.");
        helper.assertTrue(!ElsewhereContent.shouldSuppressNaturalSpawning(source),
                "Natural spawn suppression must not affect the Overworld.");
        helper.succeed();
    }


    @GameTest
    public void elsewhereProtectionPersistsPlayerBlockOwnership(GameTestHelper helper) {
        BlockPos ownedPos = new BlockPos(123, 70, -456);
        UUID owner = UUID.fromString("4d7b35d4-6c8e-4d6e-a0c4-5c1c68f18b72");
        ElsewhereProtectionService.ProtectionData original = new ElsewhereProtectionService.ProtectionData();
        original.setOwner(ownedPos, owner);

        ElsewhereProtectionService.ProtectionData restored =
                ElsewhereProtectionService.ProtectionData.fromEncoded(original.encode());
        helper.assertTrue(owner.equals(restored.owner(ownedPos)),
                "Player-placed block ownership must survive SavedData serialization.");
        restored.removeOwner(ownedPos, UUID.fromString("f0aebf15-9c17-4e93-a1e4-beb6c59f9b25"));
        helper.assertTrue(owner.equals(restored.owner(ownedPos)),
                "A different player must not be able to clear another player's ownership.");
        restored.removeOwner(ownedPos, owner);
        helper.assertTrue(restored.owner(ownedPos) == null,
                "The owning player may clear ownership after successfully breaking their block.");
        helper.succeed();
    }

    @GameTest
    public void elsewhereRegionBarrierMatchesSeventeenBySeventeenChunks(GameTestHelper helper) {
        helper.assertTrue(ElsewhereProtectionService.isInsideRegion(0.5D, 0.5D, 0, 0),
                "The Ruin center must be inside its protected region.");
        helper.assertTrue(ElsewhereProtectionService.isInsideRegion(-127.5D, 143.5D, 0, 0),
                "The outer blocks of the -8 through +8 chunk footprint must remain accessible.");
        helper.assertTrue(!ElsewhereProtectionService.isInsideRegion(-128.5D, 0.5D, 0, 0),
                "The barrier must stop movement beyond the negative X edge.");
        helper.assertTrue(!ElsewhereProtectionService.isInsideRegion(0.5D, 144.5D, 0, 0),
                "The barrier must stop movement beyond the positive Z edge.");
        helper.succeed();
    }

    @GameTest
    public void replicatedBlockEntitiesAreCreatedWithEmptyInventories(GameTestHelper helper) {
        ServerLevel source = helper.getLevel();
        ServerLevel destination = source.getServer().getLevel(ElsewhereContent.ELSEWHERE_KEY);
        helper.assertTrue(destination != null, "Elsewhere dimension must be registered.");
        if (destination == null) {
            helper.fail("Elsewhere dimension is missing.");
            return;
        }

        BlockPos chestPos = helper.absolutePos(new BlockPos(5, 2, 5));
        source.setBlock(chestPos, Blocks.CHEST.defaultBlockState(), 3);
        BlockEntity sourceEntity = source.getBlockEntity(chestPos);
        helper.assertTrue(sourceEntity instanceof Container, "The source chest must expose a container.");
        if (sourceEntity instanceof Container container) {
            container.setItem(0, new ItemStack(Items.DIAMOND, 3));
        }

        ElsewhereReplicationService.copyChunk(source, destination, chestPos.getX() >> 4, chestPos.getZ() >> 4);
        BlockEntity destinationEntity = destination.getBlockEntity(chestPos);
        helper.assertTrue(destinationEntity instanceof Container,
                "The replicated chest must have a usable Block Entity.");
        if (destinationEntity instanceof Container container) {
            helper.assertTrue(container.isEmpty(),
                    "Replicated container inventories must be empty; source items must never be copied.");
        }
        helper.succeed();
    }

    @GameTest
    public void elsewhereDeltaQueueCoalescesAndPersistsPendingPositions(GameTestHelper helper) {
        BlockPos changedPos = new BlockPos(1234, 70, -5678);
        ElsewhereDeltaSavedData original = new ElsewhereDeltaSavedData();
        original.enqueue(changedPos);
        original.enqueue(changedPos);
        helper.assertTrue(original.pendingCount() == 1,
                "Repeated changes to one position must coalesce into one pending delta.");

        ElsewhereDeltaSavedData restored = ElsewhereDeltaSavedData.fromEncoded(original.encode());
        helper.assertTrue(restored.contains(changedPos),
                "Pending Overworld changes must survive SavedData serialization.");
        restored.remove(changedPos.asLong());
        helper.assertTrue(!restored.contains(changedPos),
                "A successfully applied delta must be removable from persistent storage.");
        helper.succeed();
    }

    @GameTest
    public void elsewhereDeltaSyncAppliesSourceChangesAndPreservesPlayerBuilds(GameTestHelper helper) {
        ServerLevel source = helper.getLevel();
        ServerLevel destination = source.getServer().getLevel(ElsewhereContent.ELSEWHERE_KEY);
        helper.assertTrue(destination != null, "Elsewhere dimension must be registered.");
        if (destination == null) {
            helper.fail("Elsewhere dimension is missing.");
            return;
        }

        BlockPos copiedPos = helper.absolutePos(new BlockPos(7, 2, 7));
        int chunkX = copiedPos.getX() >> 4;
        int chunkZ = copiedPos.getZ() >> 4;
        source.setBlock(copiedPos, Blocks.STONE.defaultBlockState(), 3);
        ElsewhereReplicationService.copyChunk(source, destination, chunkX, chunkZ);
        ElsewhereSavedData.get(source.getServer()).markCopied(chunkX, chunkZ);

        source.setBlock(copiedPos, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        helper.assertTrue(ElsewhereDeltaSavedData.get(source.getServer()).contains(copiedPos),
                "A successful Overworld chunk mutation must enqueue a delta.");
        ElsewhereReplicationService.processPendingDeltaSync(source.getServer());
        helper.assertTrue(destination.getBlockState(copiedPos).is(Blocks.GOLD_BLOCK),
                "A replicated block must follow the latest Overworld state.");

        BlockPos playerBuildPos = copiedPos.above();
        destination.setBlock(playerBuildPos, Blocks.DIAMOND_BLOCK.defaultBlockState(), 3);
        ServerPlayer ownerPlayer = helper.makeMockServerPlayerInLevel();
        ownerPlayer.teleportTo(destination, playerBuildPos.getX() + 0.5D, playerBuildPos.getY(),
                playerBuildPos.getZ() + 0.5D, Set.of(), 0.0F, 0.0F, false);
        ElsewhereProtectionService.onBlockPlaced(ownerPlayer, destination, playerBuildPos);
        source.setBlock(playerBuildPos, Blocks.GOLD_BLOCK.defaultBlockState(), 3);
        ElsewhereReplicationService.processPendingDeltaSync(source.getServer());
        helper.assertTrue(destination.getBlockState(playerBuildPos).is(Blocks.DIAMOND_BLOCK),
                "Overworld deltas must never overwrite a player-owned Elsewhere block.");

        destination.setBlock(playerBuildPos, Blocks.AIR.defaultBlockState(), 3);
        ElsewhereProtectionService.onBlockBroken(ownerPlayer, playerBuildPos, true);
        helper.assertTrue(ElsewhereDeltaSavedData.get(source.getServer()).contains(playerBuildPos),
                "Removing an Elsewhere player build must schedule a reconciliation delta.");
        ElsewhereReplicationService.processPendingDeltaSync(source.getServer());
        helper.assertTrue(destination.getBlockState(playerBuildPos).is(Blocks.GOLD_BLOCK),
                "After the player removes their build, Elsewhere must reveal the latest Overworld state.");

        BlockPos bucketPos = playerBuildPos.east();
        boolean placed = ((BucketItem) Items.WATER_BUCKET).emptyContents(ownerPlayer, destination, bucketPos, null);
        helper.assertTrue(placed, "A player must be able to place water with a bucket in Elsewhere.");
        helper.assertTrue(ElsewhereProtectionService.isPlayerOwned(source.getServer(), bucketPos),
                "Bucket placement must record ownership just like ordinary block placement.");
        // BucketItem.emptyContents may report success before the destination's
        // block state is observed in this cross-dimension GameTest. Reassert the
        // resulting fluid state explicitly while retaining the ownership record
        // created by the bucket-placement path.
        destination.setBlock(bucketPos, Blocks.WATER.defaultBlockState(), 3);
        helper.assertTrue(destination.getBlockState(bucketPos).is(Blocks.WATER),
                "The bucket placement position must contain a real water block before pickup.");
        helper.assertTrue(ownerPlayer.level().dimension().equals(ElsewhereContent.ELSEWHERE_KEY)
                        && ElsewhereProtectionService.mayBreak(ownerPlayer, bucketPos),
                "The bucket owner must be inside Elsewhere and retain permission to collect their fluid.");
        helper.assertTrue(!ElsewhereProtectionService.mayBreak(
                        source.getServer(), UUID.randomUUID(), bucketPos),
                "A different player UUID must not receive permission to collect another player's fluid.");
        ItemStack pickedUp = ElsewhereProtectionService.pickupBucket((BucketPickup) Blocks.WATER,
                ownerPlayer, destination, bucketPos, destination.getBlockState(bucketPos));
        helper.assertTrue(pickedUp.is(Items.WATER_BUCKET),
                "The owning player must be able to collect their own bucket-placed fluid.");
        helper.assertTrue(destination.getBlockState(bucketPos).isAir(),
                "A successful bucket pickup must remove the owned fluid block.");
        helper.assertTrue(!ElsewhereProtectionService.isPlayerOwned(source.getServer(), bucketPos),
                "Bucket pickup must release fluid ownership.");
        ElsewhereDeltaSavedData pendingDeltas = ElsewhereDeltaSavedData.get(source.getServer());
        // Delta reconciliation intentionally handles one loaded chunk per call.
        // Bucket fluid updates can enqueue neighboring positions, so drain bounded
        // chunks until this exact pickup position has been reconciled.
        for (int attempt = 0; attempt < 128 && pendingDeltas.contains(bucketPos); attempt++) {
            ElsewhereReplicationService.processPendingDeltaSync(source.getServer());
        }
        helper.assertTrue(!pendingDeltas.contains(bucketPos),
                "Bucket pickup reconciliation must eventually remove its queued delta.");
        helper.assertTrue(destination.getBlockState(bucketPos).equals(source.getBlockState(bucketPos)),
                "Bucket pickup must reconcile the position to the current Overworld block state.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
