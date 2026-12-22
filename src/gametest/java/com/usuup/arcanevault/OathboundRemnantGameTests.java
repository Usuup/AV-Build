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
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.item.component.ChargedProjectiles;
import net.minecraft.gametest.framework.GameTestHelper;

public final class OathboundRemnantGameTests implements CustomTestMethodInvoker {
    private static ResourceKey<Enchantment> key(String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", path));
    }

    private static int level(GameTestHelper helper, ItemStack stack, ResourceKey<Enchantment> key) {
        Holder<Enchantment> holder = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        return stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(holder);
    }

    private static Husk createRemnant(GameTestHelper helper, BlockPos pos) {
        ServerLevel level = helper.getLevel();
        Husk husk = EntityTypes.HUSK.create(level, EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Remnant");
        husk.setPos(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D);
        OathboundRemnantService.prepareRemnant(husk, level);
        if (!level.addFreshEntity(husk)) throw new AssertionError("Could not add Remnant");
        OathboundRemnantSavedData.get(level.getServer()).setActiveBoss(husk.getUUID());
        return husk;
    }

    @GameTest public void remnantHasNinetyHealthAndPraeoathstrikeLoadout(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Remnant");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        h.assertTrue(Math.abs(husk.getAttributeValue(Attributes.MAX_HEALTH) - 90.0D) < 0.001D, "Remnant has exactly 90 HP");
        h.assertTrue(Math.abs(husk.getHealth() - 90.0F) < 0.001F, "Remnant spawns at full health");
        h.assertTrue(OathstrikeEnchantment.getLevel(husk.getMainHandItem()) == 2, "Iron Sword has Oathstrike II");
        h.assertTrue(level(h, husk.getMainHandItem(), key("sharpness")) == 2, "Iron Sword has Sharpness II");
        ItemStack crossbow = OathboundRemnantService.getInternalBackupWeapon(husk);
        h.assertTrue(crossbow.is(Items.CROSSBOW), "Crossbow is stored as the ranged loadout");
        h.assertTrue(OathvolleyEnchantment.getLevel(crossbow) == 1, "Crossbow has Oathvolley I");
        h.assertTrue(level(h, crossbow, key("flame")) == 1, "Crossbow has Flame I");
        h.assertTrue(level(h, crossbow, key("quick_charge")) == 2, "Crossbow has Quick Charge II");
        h.assertTrue(level(h, crossbow, key("piercing")) == 0, "Crossbow has no Piercing");
        h.assertTrue(husk.getOffhandItem().isEmpty(), "Offhand remains empty");
        h.succeed();
    }

    @GameTest public void remnantKeepsVanillaHuskMovementSpeed(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Remnant");
        double vanillaSpeed = husk.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        double preparedSpeed = husk.getAttribute(Attributes.MOVEMENT_SPEED).getBaseValue();
        h.assertTrue(Math.abs(preparedSpeed - vanillaSpeed) < 0.000001D,
                "Remnant preparation must preserve the vanilla Husk movement-speed attribute.");
        h.assertTrue(Math.abs(OathboundRemnantService.getRemnantMovementSpeed(vanillaSpeed) - vanillaSpeed) < 0.000001D,
                "Remnant speed helper must not apply an artificial speed multiplier.");
        h.succeed();
    }

    @GameTest public void remnantGlowIsMaintainedAndHasNoPhaseState(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Remnant");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        h.assertTrue(husk.hasEffect(MobEffects.GLOWING), "Remnant receives the permanent Glowing effect at spawn");
        husk.removeEffect(MobEffects.GLOWING);
        OathboundRemnantService.maintainRemnantGlow(husk);
        h.assertTrue(husk.hasEffect(MobEffects.GLOWING), "Glowing is reapplied after milk or dispel on the next server tick");
        h.assertTrue(husk.getAttributeValue(Attributes.MAX_HEALTH) == 90.0D, "One-phase boss health is fixed");
        h.succeed();
    }

    @GameTest public void remnantRejectsItselfAsTarget(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Remnant");
        h.assertTrue(!OathboundRemnantService.isValidRemnantTarget(husk, husk), "Remnant cannot target itself");
        h.succeed();
    }

    @GameTest public void remnantCooldownIsTwentyFourHours(GameTestHelper h) {
        long next = OathboundRemnantService.getNextDropAvailableMillis(1_000L);
        h.assertTrue(next == 86_401_000L, "Damaged Heirloom cooldown is 86,400,000 milliseconds");
        h.assertTrue(!OathboundRemnantSavedData.isDropReady(next - 1L, next), "Drop is unavailable one millisecond early");
        h.assertTrue(OathboundRemnantSavedData.isDropReady(next, next), "Drop is ready at exactly 24 hours");
        h.succeed();
    }

    @GameTest public void remnantRoamingAndPillarGeometryStayWithinSpecification(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.getRoamRadius(0.0D) == 8.0D, "Roaming radius starts at eight blocks");
        h.assertTrue(OathboundRemnantService.getRoamRadius(1.0D) == 12.0D, "Roaming radius ends at twelve blocks");
        h.assertTrue(OathboundRemnantService.chooseBossMeleeTalent(true, 6.5D) == OathboundRemnantService.BossMeleeTalent.WHIRLWIND, "Random melee choice can select Whirlwind");
        h.assertTrue(OathboundRemnantService.chooseBossMeleeTalent(false, 6.5D) == OathboundRemnantService.BossMeleeTalent.LUNGE, "Random melee choice can select one Lunge in its range");
        h.assertTrue(OathboundRemnantService.chooseBossMeleeTalent(false, 5.9D) == OathboundRemnantService.BossMeleeTalent.NONE, "Lunge is excluded below six blocks");
        h.assertTrue(OathboundRemnantService.getSpawnPillarPointCount() == 120, "Pillar ring uses 120 points per layer");
        h.assertTrue(OathboundRemnantService.getSpawnPillarLayerCount() == 9, "Pillar ring uses nine vertical layers");
        h.assertTrue(OathboundRemnantService.getSpawnPillarTopY() == 12.3D, "Pillar rises to home Y plus 12.3 blocks");
        h.succeed();
    }

    @GameTest public void remnantCrossbowDisplaysLoadedArrowAndUsesLightRapidFire(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Remnant");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        OathboundRemnantService.selectWeaponForDistance(husk, 8.0D);
        h.assertTrue(husk.getMainHandItem().is(Items.CROSSBOW), "Crossbow is equipped beyond seven blocks");
        ChargedProjectiles charged = husk.getMainHandItem().get(DataComponents.CHARGED_PROJECTILES);
        h.assertTrue(charged != null && !charged.isEmpty(), "Client-visible crossbow carries a charged arrow component");
        h.assertTrue(OathvolleyService.getBossRapidFireShotCount() == 3, "Rapid Fire uses three arrows");
        h.assertTrue(OathvolleyService.getBossRapidFireIntervalTicks() == 5, "Rapid Fire interval is five ticks");
        h.succeed();
    }

    @GameTest public void remnantWeaponSwitchUsesSevenPointFiveBlockThreshold(GameTestHelper h) {
        Husk husk = EntityTypes.HUSK.create(h.getLevel(), EntitySpawnReason.EVENT);
        if (husk == null) throw new AssertionError("Could not create Remnant");
        OathboundRemnantService.prepareRemnant(husk, h.getLevel());
        OathboundRemnantService.selectWeaponForDistance(husk, 7.6D);
        h.assertTrue(husk.getMainHandItem().is(Items.CROSSBOW), "Crossbow is selected beyond 7.5 blocks");
        OathboundRemnantService.selectWeaponForDistance(husk, 7.5D);
        h.assertTrue(husk.getMainHandItem().is(Items.IRON_SWORD), "Sword is selected at or inside 7.5 blocks");
        h.assertTrue(OathboundRemnantService.getWeaponSwitchDistance() == 7.5D, "Weapon switch range is 7.5 blocks");
        h.assertTrue(OathboundRemnantService.getCrossbowShotIntervalTicks() == 40, "Normal three-arrow Crossbow volleys are spaced by 40 ticks");
        h.succeed();
    }

    @GameTest public void remnantNaturalSpawnRequiresZeroBlockLight(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.isDarkSpawnLocation(0),
                "A spawn location with block light level zero is dark enough.");
        h.assertTrue(!OathboundRemnantService.isDarkSpawnLocation(1),
                "Even block light level one prevents Remnant spawning.");
        h.assertTrue(!OathboundRemnantService.isDarkSpawnLocation(15),
                "A fully lit location cannot be used for Remnant spawning.");
        h.succeed();
    }

    @GameTest public void remnantNaturalSpawnUsesFiftyBlockRadius(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.getNaturalSpawnRadiusMin() == 50.0D, "Natural spawn minimum radius is 50 blocks");
        h.assertTrue(OathboundRemnantService.getNaturalSpawnRadiusMax() == 50.0D, "Natural spawn maximum radius is 50 blocks");
        h.succeed();
    }

    @GameTest public void remnantRapidFireUsesFiveSecondBurstAndTwentySecondCooldown(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        Husk remnant = createRemnant(h, h.absolutePos(BlockPos.ZERO));
        Husk target = EntityTypes.HUSK.create(level, EntitySpawnReason.EVENT);
        if (target == null) throw new AssertionError("Could not create Rapid Fire target");
        target.setPos(remnant.getX() + 12.0D, remnant.getY(), remnant.getZ());
        if (!level.addFreshEntity(target)) throw new AssertionError("Could not add Rapid Fire target");
        ItemStack crossbow = OathboundRemnantService.getInternalBackupWeapon(remnant);
        long start = level.getGameTime();

        h.assertTrue(OathvolleyService.getRapidFireDurationTicks() == 100, "Rapid Fire phase lasts five seconds");
        h.assertTrue(OathvolleyService.getRemnantRapidFireIntervalTicks() == 4, "Remnant emits each three-arrow burst every 0.2 seconds");
        h.assertTrue(OathvolleyService.getRemnantRapidFireCooldownTicks() == 400, "Post-burst Rapid Fire cooldown is twenty seconds");
        h.assertTrue(OathvolleyService.getBossRapidFireShotCount() == 3, "Each Rapid Fire burst retains three arrows");
        h.assertTrue(OathvolleyService.getRemnantRapidFireCooldownUntilForGameTest(remnant.getUUID()) == 0L,
                "Cooldown has not started when the firing phase begins");
        h.assertTrue(OathvolleyService.startBossLightRapidFire(remnant, target, level, crossbow), "Remnant can begin Rapid Fire when ready");
        h.assertTrue(OathvolleyService.isBossRapidFireActive(remnant), "Rapid Fire state remains active during its five-second phase");
        h.assertTrue(!OathvolleyService.startBossLightRapidFire(remnant, target, level, crossbow), "An active Rapid Fire phase cannot be restarted");

        OathvolleyService.tickBossRapidFire(remnant, level, start + OathvolleyService.getRapidFireDurationTicks());
        long cooldownUntil = start + OathvolleyService.getRapidFireDurationTicks() + OathvolleyService.getRemnantRapidFireCooldownTicks();
        h.assertTrue(!OathvolleyService.isBossRapidFireActive(remnant), "Rapid Fire ends after five seconds");
        h.assertTrue(OathvolleyService.getRemnantRapidFireCooldownUntilForGameTest(remnant.getUUID()) == cooldownUntil,
                "Twenty-second cooldown begins only after the five-second firing phase ends");
        h.assertTrue(!OathvolleyService.isRemnantRapidFireReady(cooldownUntil - 1L, cooldownUntil), "Rapid Fire remains unavailable one tick before cooldown ends");
        h.assertTrue(OathvolleyService.isRemnantRapidFireReady(cooldownUntil, cooldownUntil), "Rapid Fire is ready at the exact cooldown boundary");
        OathvolleyService.clearBoss(remnant);
        h.succeed();
    }

    @GameTest public void remnantAiStateRoundTripUsesVersionTwoWithoutLegacyPhaseFields(GameTestHelper h) {
        OathboundRemnantSavedData data = OathboundRemnantSavedData.get(h.getLevel().getServer());
        UUID id = UUID.randomUUID();
        String state = "v2,12,64,-8,100,150,175,90,99,220,280,310,340,,," + "false";
        OathboundRemnantSavedData.BossAiState before = new OathboundRemnantSavedData.BossAiState(id.toString(), state);
        data.putBossAiState(before);
        OathboundRemnantSavedData.BossAiState after = data.getBossAiState(id);
        h.assertTrue(before.equals(after), "SavedData preserves only home, target and lightweight cooldown state");
        h.assertTrue(!after.stateData().contains("phaseTwo") && !after.stateData().contains("weakPoint"), "Legacy phase and Weak Point state are absent");
        h.succeed();
    }

    @GameTest public void singlePhaseDeathRewardGrantsTwentyLevels(GameTestHelper h) {
        var player = h.makeMockServerPlayerInLevel();
        int before = player.experienceLevel;
        OathboundRemnantService.awardSinglePhaseDeathReward(player, h.getLevel(), player.position());
        h.assertTrue(player.experienceLevel == before + 20, "Single-phase Remnant death grants twenty XP levels");
        h.succeed();
    }

    @GameTest public void remnantPityUsesNightAttemptsAndSpawnRequiresNight(GameTestHelper h) {
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(10, false) == 20, "Failed spawn increments pity by ten");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(90, false) == 100, "Pity caps at 100 percent");
        h.assertTrue(OathboundRemnantService.getNextSpawnChance(70, true) == 10, "Successful spawn resets pity");
        h.assertTrue(OathboundRemnantService.isNightSpawnAllowed(13_000L)
                        && OathboundRemnantService.isNightSpawnAllowed(18_000L)
                        && OathboundRemnantService.isNightSpawnAllowed(23_000L),
                "Natural Remnant spawn is allowed only during the configured night interval.");
        h.assertTrue(!OathboundRemnantService.isNightSpawnAllowed(12_999L)
                        && !OathboundRemnantService.isNightSpawnAllowed(12_999L)
                        && !OathboundRemnantService.isNightSpawnAllowed(23_001L),
                "Daytime and out-of-window ticks must always block natural Remnant spawn.");
        h.succeed();
    }


    @GameTest
    public void remnantVictoryAwardsGuaranteedItemsAndFiftyKarshaOnce(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        UUID bossId = UUID.randomUUID();
        KarshaSavedData karsha = KarshaSavedData.get(player.level().getServer());
        OathboundRemnantService.awardRemnantVictoryForGameTest(player, bossId);
        helperAssertLoot(h, player, 10, 5, 2);
        h.assertTrue(karsha.getBalance(player.getUUID()) == 50L,
                "The Remnant victory grants exactly +50 Karsha.");
        OathboundRemnantService.awardRemnantVictoryForGameTest(player, bossId);
        helperAssertLoot(h, player, 10, 5, 2);
        h.assertTrue(karsha.getBalance(player.getUUID()) == 50L,
                "The same Remnant victory cannot duplicate item loot or Karsha.");
        h.succeed();
    }

    @GameTest
    public void remnantLootUsesSoulboundQueueWhenInventoryIsFull(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++)
            player.getInventory().setItem(slot, new ItemStack(Items.NETHERITE_SWORD));
        UUID bossId = UUID.randomUUID();
        OathboundRemnantService.awardRemnantVictoryForGameTest(player, bossId);
        var pending = OathboundSavedData.get(player.level().getServer()).takePendingSoulbound(player.getUUID());
        int diamonds = 0, gold = 0, totems = 0;
        for (ItemStack stack : pending) {
            if (stack.is(Items.DIAMOND)) diamonds += stack.getCount();
            if (stack.is(Items.GOLD_BLOCK)) gold += stack.getCount();
            if (stack.is(Items.TOTEM_OF_UNDYING)) totems += stack.getCount();
        }
        h.assertTrue(diamonds == 10 && gold == 5 && totems == 2,
                "Every Remnant reward item must be queued when the player's inventory is full.");
        h.succeed();
    }

    private static void helperAssertLoot(GameTestHelper h, ServerPlayer player, int diamonds, int gold, int totems) {
        int diamondCount = 0, goldCount = 0, totemCount = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.DIAMOND)) diamondCount += stack.getCount();
            if (stack.is(Items.GOLD_BLOCK)) goldCount += stack.getCount();
            if (stack.is(Items.TOTEM_OF_UNDYING)) totemCount += stack.getCount();
        }
        h.assertTrue(diamondCount == diamonds && goldCount == gold && totemCount == totems,
                "Remnant loot must contain the exact guaranteed Diamond, Gold Block, and Totem counts.");
    }

    @GameTest public void damagedHeirloomKeepsItsCustomIdentity(GameTestHelper h) {
        ItemStack item = DamagedHeirloomItem.createStack();
        h.assertTrue(item.is(DamagedHeirloomItem.INSTANCE), "Damaged Heirloom uses its registered custom item");
        h.assertTrue(!item.is(Items.ECHO_SHARD), "Damaged Heirloom is not an Echo Shard");
        h.succeed();
    }

    @Override public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
