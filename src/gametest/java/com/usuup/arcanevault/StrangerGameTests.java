package com.usuup.arcanevault;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class StrangerGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void strangerEntityCanSpawnOnlyAsExplicitEncounter(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger entity type must be registered.");
        if (stranger == null) { helper.fail("The Stranger entity could not be created."); return; }
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        stranger.setPos(pos.getX()+0.5D, pos.getY(), pos.getZ()+0.5D);
        stranger.setYRot(0.0F);
        stranger.setXRot(0.0F);
        helper.assertTrue(stranger.getMaxHealth() >= 200.0F, "The Stranger must use boss-scale health.");
        helper.assertTrue(stranger.getClass().getSuperclass() == Monster.class,
                "The Stranger must use its dedicated Monster base, not inherit from Zombie.");
        helper.assertTrue(level.addFreshEntity(stranger), "The Stranger must be insertable into a server level.");
        helper.assertTrue(stranger.isPersistenceRequired(), "The Stranger must persist during its encounter.");
        helper.succeed();
    }

    @GameTest
    public void strangerLearningIsStoredPerPlayer(GameTestHelper helper) {
        StrangerLearningSavedData data = StrangerLearningSavedData.get(helper.getLevel().getServer());
        java.util.UUID first = java.util.UUID.randomUUID(), second = java.util.UUID.randomUUID();
        StrangerLearningSavedData.Profile firstProfile = data.profile(first).observe(4, 2, 3, 1, 2, 1, 2, 3, 17.0F);
        data.saveProfile(first, firstProfile);
        StrangerLearningSavedData.Profile secondProfile = data.profile(second);
        helper.assertTrue(firstProfile.meleeObservations() == 4, "First player's melee observations must be stored.");
        helper.assertTrue(firstProfile.parryObservations() == 2, "First player's Parry observations must be stored.");
        helper.assertTrue(firstProfile.spacingObservations() == 2, "Retreat/spacing behavior must be stored.");
        helper.assertTrue(firstProfile.dodgeObservations() == 3, "Lateral dodge behavior must be stored.");
        helper.assertTrue(secondProfile.meleeObservations() == 0, "A second player's profile must remain independent.");
        helper.succeed();
    }

    @GameTest
    public void strangerCapturesIndependentEquipmentSnapshot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(stranger != null, "The Stranger must be constructible.");
        if (stranger == null) { helper.fail("The Stranger could not be created."); return; }
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.setDamageValue(5);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        stranger.captureCombatSnapshot(player);
        player.getMainHandItem().setDamageValue(17);
        helper.assertTrue(stranger.getMainHandItem().is(Items.DIAMOND_SWORD),
                "The Stranger must retain the weapon present at summon time.");
        helper.assertTrue(stranger.getMainHandItem().getDamageValue() == 5,
                "The copied equipment must not mutate when the player's item changes.");
        helper.assertTrue(player.getMainHandItem().getDamageValue() == 17,
                "Capturing the snapshot must not mutate the player's item.");

        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
        stranger.captureCombatSnapshot(player);
        helper.assertTrue(stranger.getMainHandItem().is(Items.BOW)
                        && stranger.canUseNonMeleeWeapon(new ItemStack(Items.BOW)),
                "The Stranger must select ranged bow combat when the snapshot contains a bow.");

        player.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW));
        stranger.captureCombatSnapshot(player);
        helper.assertTrue(stranger.getMainHandItem().is(Items.CROSSBOW)
                        && stranger.canUseNonMeleeWeapon(new ItemStack(Items.CROSSBOW)),
                "The Stranger must select crossbow combat when the snapshot contains a crossbow.");
        helper.succeed();
    }

    @GameTest
    public void strangerTransitionsThroughAllEncounterPhases(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger must be constructible.");
        if (stranger == null) { helper.fail("The Stranger could not be created."); return; }
        stranger.setHealth(120.0F);
        stranger.updatePhase(level);
        helper.assertTrue(stranger.getPhase() == StrangerEntity.Phase.ADAPTATION,
                "The middle health band must enter the Adaptation phase.");
        stranger.setHealth(60.0F);
        stranger.updatePhase(level);
        helper.assertTrue(stranger.getPhase() == StrangerEntity.Phase.TRUE_STRANGER,
                "The final health band must enter the True Stranger phase.");
        helper.succeed();
    }

    @GameTest
    public void strangerEncounterRegistryPersistsAndClearsOnDespawn(GameTestHelper helper) {
        java.util.UUID summoner = java.util.UUID.randomUUID();
        java.util.UUID boss = java.util.UUID.randomUUID();
        StrangerEncounterSavedData original = new StrangerEncounterSavedData();
        original.register(summoner, boss);
        StrangerEncounterSavedData restored = StrangerEncounterSavedData.fromEncoded(original.encode());
        helper.assertTrue(restored.activeBoss(summoner).equals(boss),
                "An active encounter must survive SavedData serialization.");
        restored.clear(summoner, java.util.UUID.randomUUID());
        helper.assertTrue(restored.hasActive(summoner),
                "A different boss must not clear the summoner's active encounter.");
        restored.clear(summoner, boss);
        helper.assertTrue(!restored.hasActive(summoner),
                "The matching boss must clear its active encounter record.");

        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger must be constructible for lifecycle validation.");
        if (stranger == null) {
            helper.fail("The Stranger could not be created.");
            return;
        }
        java.util.UUID activeSummoner = java.util.UUID.randomUUID();
        stranger.setSummonerId(activeSummoner);
        helper.assertTrue(level.addFreshEntity(stranger), "The Stranger must enter the level.");
        StrangerEncounterSavedData live = StrangerEncounterSavedData.get(level.getServer());
        live.register(activeSummoner, stranger.getUUID());
        stranger.discard();
        helper.assertTrue(!live.hasActive(activeSummoner),
                "Discarding an encounter entity must release the summoner's active slot.");
        helper.succeed();
    }

    @Override public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
