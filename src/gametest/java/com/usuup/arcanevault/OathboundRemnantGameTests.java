package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.UUID;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.gametest.framework.GameTestHelper;

public final class OathboundRemnantGameTests implements CustomTestMethodInvoker {
    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static int level(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        Holder<Enchantment> holder = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(holder);
    }

    private static Husk createRemnant(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for Remnant test");
        husk.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        OathboundRemnantService.prepareRemnant(husk, level);
        if (!level.addFreshEntity(husk)) throw new AssertionError("Could not add Remnant test entity");
        OathboundRemnantSavedData.get(level.getServer()).setActiveBoss(husk.getUUID());
        return husk;
    }

    @GameTest
    public void remnantWeakPointOpensForSeventyTicksAndStaggersForForty(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for Weak Point test");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        OathboundRemnantService.openWeakPoint(husk, 100L);
        h.assertTrue(OathboundRemnantService.isWeakPointActive(husk, 169L), "Weak Point remains open through tick 69");
        h.assertTrue(!OathboundRemnantService.isWeakPointActive(husk, 170L), "Weak Point closes at 3.5 seconds");
        h.assertTrue(OathboundRemnantService.isBossStaggered(husk, 139L), "Boss remains staggered through tick 39");
        h.assertTrue(!OathboundRemnantService.isBossStaggered(husk, 140L), "Boss stagger ends after two seconds");
        h.assertTrue(OathboundRemnantService.applyWeakPointDamageMultiplier(true, true, 10.0F) == 15.0F, "Exposed boss takes 1.5x player damage");
        h.assertTrue(OathboundRemnantService.applyWeakPointDamageMultiplier(true, false, 10.0F) == 10.0F, "Non-player damage is not amplified");
        h.succeed();
    }

    @GameTest
    public void remnantRejectsItselfAsAnAggroTarget(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for self-target test");
        h.assertTrue(!OathboundRemnantService.isValidRemnantTarget(husk, husk), "Remnant cannot validate itself as a target");
        OathboundRemnantService.rememberHurtByTarget(husk, husk);
        h.assertTrue(husk.getTarget() == null, "Self retaliation does not set the Remnant target");
        h.assertTrue(!OathboundRemnantService.isHurtByTarget(husk, husk), "Self UUID is never a HurtBy target");
        h.succeed();
    }

    @GameTest
    public void remnantPityAddsTenPercentAndResetsOnSpawn(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(10, false) == 20, "Failure adds ten percentage points");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(90, false) == 100, "Pity caps at 100 percent");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(100, false) == 100, "Pity stays capped");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(70, true) == 10, "Success resets chance to ten percent");
        h.succeed();
    }

    @GameTest
    public void remnantOnlyAttemptsOnFullMoonDays(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.isFullMoonDay(0), "Day zero is Full Moon");
        h.assertTrue(OathboundRemnantService.isFullMoonDay(8), "Full Moon repeats every eight days");
        h.assertTrue(!OathboundRemnantService.isFullMoonDay(1), "Non-Full-Moon day is excluded");
        h.assertTrue(!OathboundRemnantService.isFullMoonDay(7), "New Moon is excluded");
        h.succeed();
    }

    @GameTest
    public void damagedHeirloomCooldownUsesSevenRealLifeDays(GameTestHelper h) {
        long next = OathboundRemnantService.getNextDropAvailableMillis(1_000L);
        h.assertTrue(next == 604_801_000L, "Drop cooldown is exactly 604,800,000 milliseconds");
        h.assertTrue(!OathboundRemnantSavedData.isDropReady(next - 1L, next), "Drop is unavailable one millisecond early");
        h.assertTrue(OathboundRemnantSavedData.isDropReady(next, next), "Drop is ready at the seven-day expiry");
        h.succeed();
    }

    @GameTest
    public void damagedHeirloomHasDistinctRegistryIdentity(GameTestHelper h) {
        ItemStack damaged = DamagedHeirloomItem.createStack();
        h.assertTrue(damaged.is(DamagedHeirloomItem.INSTANCE), "Uses custom registered item identity");
        h.assertTrue(!damaged.is(Items.ECHO_SHARD), "Is not a vanilla Echo Shard");
        h.assertTrue(DamagedHeirloomItem.isDamagedHeirloom(damaged), "Custom item predicate accepts it");
        var name = damaged.get(DataComponents.CUSTOM_NAME);
        h.assertTrue(name != null && name.getString().equals("Damaged Heirloom"), "Custom display name is present");
        var lore = damaged.get(DataComponents.LORE);
        h.assertTrue(lore != null && lore.lines().size() == 3, "Damaged Heirloom has exactly three lore lines");
        h.succeed();
    }

    @GameTest
    public void remnantHasApprovedHealthEquipmentAndOathstrikeV(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for Remnant test");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        h.assertTrue(Math.abs(husk.getAttributeValue(Attributes.MAX_HEALTH) - 150.0D) < 0.001D, "Remnant has 150 max health");
        h.assertTrue(OathstrikeEnchantment.getLevel(husk.getMainHandItem()) == 5, "Iron Sword has Oathstrike V");
        h.assertTrue(level(h, husk.getMainHandItem(), key("sharpness")) == 5, "Iron Sword also has Sharpness V");
        h.assertTrue(OathvolleyService.getMaxCharges() == 500, "Oathvolley capacity is 500");
        h.assertTrue(OathvolleyService.getRapidFireDurationTicks() == 100, "Rapid Fire lasts 100 ticks");
        h.assertTrue(OathvolleyService.getSkyfallCooldownTicks() == 400, "Skyfall cooldown is 400 ticks");
        h.assertTrue(OathvolleyService.getPinningCooldownTicks() == 240, "Pinning cooldown is 240 ticks");
        h.assertTrue(husk.getOffhandItem().isEmpty(), "Boss keeps its backup crossbow internal and leaves offhand empty");
        ItemStack backupCrossbow = OathboundRemnantService.getInternalBackupWeapon(husk);
        h.assertTrue(backupCrossbow.is(Items.CROSSBOW), "Crossbow is stored in the internal boss loadout");
        h.assertTrue(level(h, backupCrossbow, key("piercing")) == 2, "Internal backup has Piercing II");
        h.assertTrue(level(h, backupCrossbow, ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("arcanevault", "oathvolley"))) == 3, "Internal backup has Oathvolley III");
        h.assertTrue(level(h, backupCrossbow, key("flame")) == 1, "Internal backup has Flame I");
        h.assertTrue(level(h, backupCrossbow, key("quick_charge")) == 5, "Internal backup has Quick Charge V");
        h.assertTrue(level(h, backupCrossbow, key("multishot")) == 0, "Internal backup does not have Multishot");
        h.assertTrue(husk.hasEffect(MobEffects.FIRE_RESISTANCE), "Fire Resistance protects the boss while Liquid Walker updates");
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack armor = husk.getItemBySlot(slot);
            h.assertTrue(level(h, armor, key("protection")) == 5, slot + " has Protection V");
            h.assertTrue(level(h, armor, key("unbreaking")) == 5, slot + " has Unbreaking V");
        }
        h.succeed();
    }

    @GameTest
    public void remnantSituationalLungeRangesAreBounded(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.isBossGapCloseRange(4.5D), "Gap-close Lunge starts at 4.5 blocks");
        h.assertTrue(OathboundRemnantService.isBossGapCloseRange(14.0D), "Gap-close Lunge reaches 14 blocks");
        h.assertTrue(!OathboundRemnantService.isBossGapCloseRange(4.49D)
                && !OathboundRemnantService.isBossGapCloseRange(14.01D), "Gap-close Lunge rejects distances outside its range");
        h.assertTrue(OathboundRemnantService.shouldBossEvade(true, false, 4.0D), "Low-health boss may evade at close range");
        h.assertTrue(OathboundRemnantService.shouldBossEvade(false, true, 4.0D), "Boss may evade after consecutive close hits");
        h.assertTrue(!OathboundRemnantService.shouldBossEvade(false, false, 4.0D), "Boss does not evade without a tactical trigger");
        h.succeed();
    }

    @GameTest
    public void remnantMovementSpeedIsFixedAtPointZeroEight(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for speed test");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        h.assertTrue(Math.abs(husk.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue() - 0.065D) < 0.000001D,
                "Remnant base movement speed is exactly 0.065");
        h.assertTrue(Math.abs(OathboundRemnantService.getBossChaseSpeedModifier() - 1.20D) < 0.000001D,
                "Aggressive chase speed modifier is 1.20");
        h.assertTrue(OathboundRemnantService.isBossChaseLungeRange(8.0D)
                && OathboundRemnantService.isBossChaseLungeRange(22.0D)
                && !OathboundRemnantService.isBossChaseLungeRange(7.99D)
                && !OathboundRemnantService.isBossChaseLungeRange(22.01D),
                "Distance Lunge is available from 8 through 22 blocks");
        h.succeed();
    }

    @GameTest
    public void bossStrikeCriticalUsesSixtyFivePercentChanceAndOnePointFiveBonus(GameTestHelper h) {
        h.assertTrue(OathstrikeService.rollBossStrikeCritical(0.0F), "Zero roll triggers boss Strike Critical");
        h.assertTrue(OathstrikeService.rollBossStrikeCritical(0.6499F), "Roll below 65 percent triggers boss Strike Critical");
        h.assertTrue(!OathstrikeService.rollBossStrikeCritical(0.65F), "Roll at 65 percent does not trigger");
        h.assertTrue(Math.abs(OathstrikeService.getBossStrikeCriticalBonus(6.0F) - 18.0F) < 0.001F,
                "Boss critical bonus is 1.5x the player's 200-percent bonus");
        h.assertTrue(Math.abs(OathstrikeService.getBossLungeDamage(10.0F) - 15.0F) < 0.001F, "Boss Lunge damage is 1.5x player Lunge damage");
        h.assertTrue(Math.abs(OathstrikeService.getStrikeCriticalBonus(6.0F) - 12.0F) < 0.001F,
                "Player Strike Critical remains unchanged");
        h.succeed();
    }

    @GameTest
    public void bossLungeHasThreeChargesTwentyTickUseDelayAndSixtyTickRecharge(GameTestHelper h) {
        OathstrikeService.LungeChargeState state = OathstrikeService.createBossLungeChargeState();
        h.assertTrue(state.charges() == 3, "Boss begins with three Lunge charges");
        h.assertTrue(state.useDelayTicks() == 20, "Boss Lunge use delay is one second");
        h.assertTrue(state.rechargeTicks() == 60, "Boss recharge is twice the 30-tick player recharge");
        state.consume(100L);
        h.assertTrue(!state.canUse(119L) && state.canUse(120L), "Boss cannot Lunge again before 20 ticks");
        state.consume(120L);
        state.consume(140L);
        h.assertTrue(state.charges() == 0, "Three uses consume all charges");
        state.update(159L);
        h.assertTrue(state.charges() == 0, "No charge returns before 60 ticks");
        state.update(160L);
        h.assertTrue(state.charges() == 1, "First charge returns after 60 ticks");
        state.update(220L);
        h.assertTrue(state.charges() == 2, "Second charge returns after another 60 ticks");
        state.update(280L);
        h.assertTrue(state.charges() == 3, "Third charge returns after another 60 ticks");
        h.succeed();
    }

    @GameTest
    public void unloadedBossKeepsTheGlobalActiveLock(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.shouldKeepActiveBossLock(false, false),
                "An unloaded active boss must keep its global UUID lock");
        h.assertTrue(OathboundRemnantService.shouldKeepActiveBossLock(true, true),
                "A loaded living boss keeps its global UUID lock");
        h.assertTrue(!OathboundRemnantService.shouldKeepActiveBossLock(true, false),
                "A loaded dead entity may release the active lock");
        h.succeed();
    }

    @GameTest
    public void territorialRadiusIsTwentyBlocks(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.isWithinTerritoryRadius(20.0D), "Exactly 20 blocks is within territory");
        h.assertTrue(OathboundRemnantService.isWithinTerritoryRadius(19.99D), "Inside 20 blocks is within territory");
        h.assertTrue(!OathboundRemnantService.isWithinTerritoryRadius(20.01D), "Beyond 20 blocks is outside territory");
        h.succeed();
    }

    @GameTest
    public void liquidWalkerConvertsFiveByFiveAndRestoresOriginalFluids(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(3, 2, 3));
        Husk husk = createRemnant(h, origin);
        BlockPos waterEdge = origin.offset(2, -1, 2);
        BlockPos lavaNearFeet = origin.offset(-2, 0, -2);
        BlockPos outside = origin.offset(3, -1, 0);
        level.setBlock(waterEdge, Blocks.WATER.defaultBlockState(), 3);
        level.setBlock(lavaNearFeet, Blocks.LAVA.defaultBlockState(), 3);
        level.setBlock(outside, Blocks.WATER.defaultBlockState(), 3);

        OathboundRemnantService.tickLiquidWalker(level);
        h.assertTrue(level.getBlockState(waterEdge).is(Blocks.BASALT), "Water inside the 5x5 footprint becomes temporary Basalt");
        h.assertTrue(level.getBlockState(lavaNearFeet).is(Blocks.BASALT), "Lava inside the 5x5 footprint becomes temporary Basalt");
        h.assertTrue(level.getBlockState(outside).is(Blocks.WATER), "Blocks outside the 5x5 footprint are untouched");

        husk.setPos(origin.getX() + 10.5D, origin.getY(), origin.getZ() + 0.5D);
        OathboundRemnantService.tickLiquidWalker(level);
        h.assertTrue(level.getBlockState(waterEdge).is(Blocks.WATER), "Water is restored after the boss leaves its footprint");
        h.assertTrue(level.getBlockState(lavaNearFeet).is(Blocks.LAVA), "Lava is restored after the boss leaves its footprint");
        h.succeed();
    }

    @GameTest
    public void remnantSwitchesWeaponByTargetDistance(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for weapon-switch test");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        OathboundRemnantService.selectWeaponForDistance(husk, 12.0D);
        h.assertTrue(husk.getMainHandItem().is(Items.CROSSBOW), "Crossbow selected beyond 7.5 blocks");
        h.assertTrue(husk.getOffhandItem().isEmpty(), "Ranged swap keeps offhand empty");
        OathboundRemnantService.selectWeaponForDistance(husk, 6.0D);
        h.assertTrue(husk.getMainHandItem().is(Items.IRON_SWORD), "Sword selected at melee range");
        h.assertTrue(husk.getOffhandItem().isEmpty(), "Melee swap keeps offhand empty");
        h.succeed();
    }

    @GameTest
    public void remnantReturnTimerWaitsExactlyOneThousandTicks(GameTestHelper h) {
        h.assertTrue(!OathboundRemnantService.hasReturnTimerElapsed(1099L, 100L), "Return timer is not ready at 999 elapsed ticks");
        h.assertTrue(OathboundRemnantService.hasReturnTimerElapsed(1100L, 100L), "Return timer is ready at exactly 1,000 elapsed ticks");
        h.assertTrue(OathboundRemnantService.RETURN_HOME_DELAY_TICKS == 1000L, "Persisted return timer duration remains 1,000 ticks");
        h.succeed();
    }

    @GameTest
    public void remnantAiStateSurvivesSavedDataRoundTrip(GameTestHelper h) {
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(h.getLevel().getServer());
        UUID bossId = UUID.randomUUID();
        String snapshot = "12,64,-8,100,150,175,90,99,220,80,300,2,true,450,7,11111111-1111-1111-1111-111111111111,22222222-2222-2222-2222-222222222222,true,500,2,100,160";
        OathboundRemnantSavedData.BossAiState before = new OathboundRemnantSavedData.BossAiState(bossId.toString(), snapshot);
        data.putBossAiState(before);
        OathboundRemnantSavedData.BossAiState after = data.getBossAiState(bossId);
        h.assertTrue(after != null && after.equals(before), "SavedData retains home position, return timer, phase, skill cooldowns, HurtBy and aggro state");
        h.succeed();
    }

    @GameTest
    public void remnantLowHealthTargetLungeUsesEightyFivePercentWindow(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.shouldBossAggressiveLunge(4.0F, 10.0F, 7.0D, 0.8499F), "A target at 40 percent health and seven blocks qualifies below 85 percent roll");
        h.assertTrue(OathboundRemnantService.shouldBossAggressiveLunge(4.0F, 10.0F, 20.0D, 0.0F), "Twenty-block upper bound qualifies");
        h.assertTrue(!OathboundRemnantService.shouldBossAggressiveLunge(4.0F, 10.0F, 20.0D, 0.85F), "Roll at 85 percent fails");
        h.assertTrue(!OathboundRemnantService.shouldBossAggressiveLunge(4.01F, 10.0F, 10.0D, 0.0F), "Target above 40 percent health does not trigger aggressive Lunge");
        h.assertTrue(!OathboundRemnantService.shouldBossAggressiveLunge(4.0F, 10.0F, 6.99D, 0.0F), "Distance below seven blocks does not qualify");
        h.succeed();
    }

    @GameTest
    public void phaseTwoDeathRewardGrantsTwentyLevelsOnlyAfterFinalDeath(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        int before = player.experienceLevel;
        OathboundRemnantService.awardPhaseTwoDeathReward(player, h.getLevel(), Vec3.ZERO, false);
        h.assertTrue(player.experienceLevel == before, "Phase-one transition or non-phase-two death grants no level bonus");
        OathboundRemnantService.awardPhaseTwoDeathReward(player, h.getLevel(), Vec3.ZERO, true);
        h.assertTrue(player.experienceLevel == before + 20, "Final phase-two death grants exactly twenty XP levels");
        h.succeed();
    }

    @GameTest
    public void remnantLungeChargeCooldownSurvivesAiStateRestore(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Husk for Lunge persistence test");
        OathstrikeService.restoreBossLungeCharges(husk, new OathstrikeService.BossLungeChargeSnapshot(1, 100L, 160L));
        h.assertTrue(OathstrikeService.getBossLungeChargeCount(husk, 150L) == 1, "Restored Lunge charge count is preserved");
        h.assertTrue(OathstrikeService.getBossLungeRefillTicks(husk, 150L) == 10, "Restored internal recharge cooldown has ten ticks remaining");
        h.assertTrue(OathstrikeService.getBossLungeChargeCount(husk, 160L) == 2, "Saved recharge deadline restores the next charge at its exact tick");
        h.succeed();
    }

    @GameTest
    public void remnantRetaliatesAgainstHurtByMobAtDoubleDamage(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        var attacker = EntityTypes.ZOMBIE.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null || attacker == null) throw new AssertionError("Could not create HurtBy test entities");
        OathboundRemnantService.rememberHurtByTarget(husk, attacker);
        h.assertTrue(husk.getTarget() == attacker, "The attacking mob becomes the temporary retaliation target");
        h.assertTrue(OathboundRemnantService.getHurtByDamageMultiplier(husk, attacker) == 2.0F, "Retaliation damage is doubled while the attacker is alive");
        attacker.discard();
        h.assertTrue(OathboundRemnantService.getHurtByDamageMultiplier(husk, attacker) == 1.0F, "Retaliation multiplier ends after the attacker dies");
        h.succeed();
    }

    @GameTest
    public void remnantSkyfallAndRapidFireTuningIsApplied(GameTestHelper h) {
        h.assertTrue(OathvolleyService.getBossSkyfallArrowCount() == 24, "Boss Skyfall launches twenty-four arrows");
        h.assertTrue(OathvolleyService.getSkyfallScatterRadius() == 10.0D, "Skyfall scatter radius is ten blocks");
        h.assertTrue(OathvolleyService.getSkyfallMinimumArrowSpacing() == 0.5D, "Skyfall arrows keep at least half a block of horizontal spacing");
        h.assertTrue(OathvolleyService.getBossSkyfallDamageMultiplier() == 1.25F, "Boss Skyfall damage multiplier is 1.25");
        h.assertTrue(OathvolleyService.getBossRapidFireShotCount() == 5, "Boss Rapid Fire launches five successive arrows");
        h.assertTrue(OathvolleyService.getBossRapidFireIntervalTicks() == 4, "Boss Rapid Fire fires one arrow every four ticks");
        h.assertTrue(OathboundRemnantService.getRemnantMovementSpeed(0.23D) == 0.065D, "Remnant movement speed is reduced but remains nonzero");
        h.assertTrue(OathboundRemnantService.getBossChaseSpeedModifier() == 1.20D, "Chase modifier is 1.20");
        h.assertTrue(OathboundRemnantService.isBossChaseLungeRange(8.0D) && OathboundRemnantService.isBossChaseLungeRange(22.0D), "Lunge range includes eight to twenty-two blocks");
        h.assertTrue(!OathboundRemnantService.isBossChaseLungeRange(7.99D) && !OathboundRemnantService.isBossChaseLungeRange(22.01D), "Lunge range excludes distances outside the new bounds");
        h.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
