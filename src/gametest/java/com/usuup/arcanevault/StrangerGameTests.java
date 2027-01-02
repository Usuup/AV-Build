package com.usuup.arcanevault;

import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

public final class StrangerGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void strangerUsesEnchantedIronSwordAndNoArmor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger entity type must be registered.");
        if (stranger == null) { helper.fail("The Stranger entity could not be created."); return; }
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        stranger.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        helper.assertTrue(stranger.getClass().getSuperclass() == Monster.class,
                "The Stranger must use its dedicated Monster base.");
        helper.assertTrue(stranger.getMaxHealth() >= 200.0F, "The Stranger must use boss-scale health.");
        helper.assertTrue(stranger.getMainHandItem().is(Items.IRON_SWORD), "The Stranger must wield an iron sword.");
        helper.assertTrue(CombatEnchantmentLevels.getLevel(stranger.getMainHandItem(), CombatEnchantmentKeys.IAIDO) == 1,
                "The boss sword must carry Iaido.");
        helper.assertTrue(CombatEnchantmentLevels.getLevel(stranger.getMainHandItem(), CombatEnchantmentKeys.SWIRL) == 1,
                "The boss sword must carry Swirl.");
        helper.assertTrue(CombatEnchantmentLevels.getLevel(stranger.getMainHandItem(), CombatEnchantmentKeys.AFTERIMAGE) == 1,
                "The boss sword must carry the Stranger afterimage enchantment.");
        helper.assertTrue(StrangerSigilItem.INSTANCE != null, "The Stranger Sigil reward must be registered.");
        helper.assertTrue(SoulSandTrailManager.damageForStandingTicks(4) == 0.5F,
                "Soul Sand starts at its base damage.");
        helper.assertTrue(SoulSandTrailManager.damageForStandingTicks(20) == 0.75F,
                "Soul Sand damage must ramp while the player remains standing on it.");
        helper.assertTrue(AfterimageService.getDamageMultiplier(1) > AfterimageService.getDamageMultiplier(2)
                        && AfterimageService.getDamageMultiplier(10) == 0.0F,
                "Successive afterimages must lose 0.1 damage multiplier until zero.");
        helper.assertTrue(stranger.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.ENCHANTMENTS,
                net.minecraft.world.item.enchantment.ItemEnchantments.EMPTY).getLevel(
                level.registryAccess().lookupOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                        .getOrThrow(Enchantments.SHARPNESS)) == 10, "The boss sword must carry Sharpness X.");
        helper.assertTrue(stranger.getItemBySlot(EquipmentSlot.HEAD).isEmpty()
                        && stranger.getItemBySlot(EquipmentSlot.CHEST).isEmpty()
                        && stranger.getItemBySlot(EquipmentSlot.LEGS).isEmpty()
                        && stranger.getItemBySlot(EquipmentSlot.FEET).isEmpty(),
                "The Stranger must not wear armor.");
        helper.succeed();
    }

    @GameTest
    public void strangerEncounterRegistryPersistsAndClearsOnDespawn(GameTestHelper helper) {
        java.util.UUID summoner = java.util.UUID.randomUUID();
        java.util.UUID boss = java.util.UUID.randomUUID();
        StrangerEncounterSavedData original = new StrangerEncounterSavedData();
        original.register(summoner, boss);
        StrangerEncounterSavedData restored = StrangerEncounterSavedData.fromEncoded(original.encode());
        helper.assertTrue(restored.activeBoss(summoner).equals(boss), "Encounter data must survive serialization.");
        restored.clear(summoner, java.util.UUID.randomUUID());
        helper.assertTrue(restored.hasActive(summoner), "A different boss must not clear the active encounter.");
        restored.clear(summoner, boss);
        helper.assertTrue(!restored.hasActive(summoner), "The matching boss must clear its encounter record.");

        ServerLevel level = helper.getLevel();
        StrangerEntity stranger = StrangerBossContent.THE_STRANGER.create(level, EntitySpawnReason.COMMAND);
        helper.assertTrue(stranger != null, "The Stranger must be constructible.");
        if (stranger == null) { helper.fail("The Stranger could not be created."); return; }
        java.util.UUID activeSummoner = java.util.UUID.randomUUID();
        stranger.setSummonerId(activeSummoner);
        helper.assertTrue(level.addFreshEntity(stranger), "The Stranger must enter the level.");
        StrangerEncounterSavedData live = StrangerEncounterSavedData.get(level.getServer());
        live.register(activeSummoner, stranger.getUUID());
        stranger.discard();
        helper.assertTrue(!live.hasActive(activeSummoner), "Discarding the boss must release its encounter slot.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
