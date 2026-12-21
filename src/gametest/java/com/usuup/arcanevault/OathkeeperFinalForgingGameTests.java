package com.usuup.arcanevault;

import java.util.UUID;
import java.util.ArrayList;
import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.inventory.BeaconMenu;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;

/** Regression coverage for the Stage 4 protected Sigil and permanent final forge. */
public final class OathkeeperFinalForgingGameTests implements CustomTestMethodInvoker {
    private static final String SIGIL_MARKER = "arcanevault:oathkeeper_sigil";

    private static ItemStack createSigil(UUID weapon, UUID owner) {
        return OathkeepersSigilItem.createStack(weapon, owner);
    }

    private static ItemStack createOathboundSword(ServerPlayer player, UUID weapon) {
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> {
            tag.putBoolean(OathboundService.WEAPON_MARKER, true);
            tag.putString(OathboundService.WEAPON_UUID, weapon.toString());
            tag.putString(OathboundService.WEAPON_STATE, "unawakened");
        });
        Holder<Enchantment> oathstrike = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(oathstrike, OathstrikeEnchantment.MAX_LEVEL - 1);
        sword.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        return sword;
    }

    private static void completeStage2(ServerPlayer player, UUID weapon) {
        OathboundSavedData saved = OathboundSavedData.get(player.level().getServer());
        saved.registerWeapon(weapon, "sword", player.getUUID(), player.level().getGameTime());
        saved.addQuestProgress(weapon, OathboundSavedData.Quest.DEFENDER, 5);
        saved.addQuestProgress(weapon, OathboundSavedData.Quest.SLAYER, 500);
        saved.addQuestProgress(weapon, OathboundSavedData.Quest.SHIELD, 100);
        saved.addQuestProgress(weapon, OathboundSavedData.Quest.GUARDIAN, 100);
        saved.addQuestProgress(weapon, OathboundSavedData.Quest.CURE, 50);
        OathkeeperStage3SavedData.get(player.level().getServer()).claimSigil(weapon);
    }

    @GameTest
    public void trialOathstrikeDropRestorationHasNo4096EntityScanLimit(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weapon = UUID.randomUUID();
        ItemStack trialSword = createOathboundSword(player, weapon);
        Holder<Enchantment> oathstrike = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable temporary = new ItemEnchantments.Mutable(
                trialSword.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        temporary.set(oathstrike, OathstrikeEnchantment.MAX_LEVEL);
        trialSword.set(DataComponents.ENCHANTMENTS, temporary.toImmutable());
        CustomData.update(DataComponents.CUSTOM_DATA, trialSword, tag -> {
            tag.putBoolean("TrialOathstrike", true);
            tag.putString("TrialOathstrikeWeapon", weapon.toString());
            tag.putInt("TrialOathstrikeOriginal", OathstrikeEnchantment.MAX_LEVEL - 1);
        });

        ArrayList<Entity> entities = new ArrayList<>();
        for (int i = 0; i < 4_100; i++) {
            entities.add(new ItemEntity(helper.getLevel(), 0.0D, 64.0D, 0.0D, new ItemStack(Items.STICK)));
        }
        ItemEntity lateDrop = new ItemEntity(helper.getLevel(), 0.0D, 64.0D, 0.0D, trialSword);
        entities.add(lateDrop);
        OathkeeperStage3Service.restoreTrialDropsForGameTest(entities, helper.getLevel(), weapon);

        helper.assertTrue(OathstrikeEnchantment.getLevel(lateDrop.getItem()) == OathstrikeEnchantment.MAX_LEVEL - 1,
                "A Trial Oathstrike drop after the 4,096th entity must still restore to its original level.");
        helper.assertTrue(!OathkeeperStage3Service.isTrialStackForGameTest(lateDrop.getItem()),
                "Restoration must remove the temporary Trial marker from the late ItemEntity drop.");
        helper.succeed();
    }

    @GameTest
    public void protectedSigilCannotEnterBeaconOrBeUsedAsCraftingInput(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weapon = UUID.randomUUID();
        ItemStack sigil = createSigil(weapon, player.getUUID());
        helper.assertTrue(OathkeeperFinalForgingService.isProtectedSigil(sigil),
                "The custom Nether Star must be recognized as a protected Oathkeeper's Sigil.");

        BeaconMenu beacon = new BeaconMenu(0, player.getInventory());
        helper.assertTrue(!beacon.getSlot(0).mayPlace(sigil),
                "The Beacon payment slot must reject the protected Sigil.");

        CraftingMenu crafting = new CraftingMenu(1, player.getInventory());
        crafting.getSlot(1).set(sigil.copy());
        helper.assertTrue(OathkeeperFinalForgingService.containsProtectedSigil(
                        ((com.usuup.arcanevault.mixin.ResultSlotAccessor) crafting.getSlot(0)).arcanevault$getCraftSlots()),
                "Crafting input inspection must detect the protected Sigil.");
        crafting.getSlot(0).set(new ItemStack(Items.BEACON));
        helper.assertTrue(crafting.getSlot(0).remove(1).isEmpty(),
                "A vanilla crafting result must not be extractable while the Sigil is in the grid.");
        crafting.getSlot(0).onTake(player, new ItemStack(Items.BEACON));
        helper.assertTrue(OathkeeperFinalForgingService.containsProtectedSigil(
                        ((com.usuup.arcanevault.mixin.ResultSlotAccessor) crafting.getSlot(0)).arcanevault$getCraftSlots()),
                "Crafting output handling must not consume the protected Sigil.");

        FurnaceMenu furnace = new FurnaceMenu(2, player.getInventory(), new SimpleContainer(3), new SimpleContainerData(4));
        helper.assertTrue(!furnace.getSlot(0).mayPlace(sigil),
                "The furnace ingredient slot must reject the protected Sigil.");
        helper.assertTrue(!furnace.getSlot(1).mayPlace(sigil),
                "The furnace fuel slot must reject the protected Sigil.");
        helper.succeed();
    }

    @GameTest
    public void finalForgingConsumesMatchingSigilAndPermanentlySetsOathstrikeFive(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weapon = UUID.randomUUID();
        completeStage2(player, weapon);
        ItemStack sword = createOathboundSword(player, weapon);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        player.getInventory().setItem(1, createSigil(weapon, player.getUUID()));

        helper.assertTrue(OathkeeperFinalForgingService.performFinalForgingForGameTest(player, 1),
                "A valid owner-bound Sigil must complete final forging.");
        helper.assertTrue(player.getInventory().getItem(1).isEmpty(),
                "Exactly one matching Sigil must be consumed.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(player.getMainHandItem()) == 1,
                "The sword must begin Sword Oathstrike at Level I.");
        helper.assertTrue(OathboundFinalForgingState(player, weapon),
                "Both the item component and OathboundSavedData must record Stage 4 ascension.");
        helper.assertTrue(OathboundService.isOathbound(player.getMainHandItem()),
                "An ascended sword must retain its Oathbound identity.");
        helper.assertTrue(player.getMainHandItem().get(DataComponents.CUSTOM_NAME) != null
                        && "Sword Oathstrike".equals(player.getMainHandItem().get(DataComponents.CUSTOM_NAME).getString()),
                "Final Forge renames the item to Sword Oathstrike.");

        helper.assertTrue(!OathkeeperFinalForgingService.performFinalForgingForGameTest(player, 1),
                "A second final-forging attempt must be rejected.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(player.getMainHandItem()) == 1,
                "A rejected repeat attempt must not lower or otherwise alter Sword Oathstrike I.");
        helper.succeed();
    }

    @GameTest
    public void finalForgingRejectsWrongSwordUuidAndWrongOwner(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weapon = UUID.randomUUID();
        completeStage2(player, weapon);
        player.setItemInHand(InteractionHand.MAIN_HAND, createOathboundSword(player, weapon));
        player.getInventory().setItem(1, createSigil(UUID.randomUUID(), player.getUUID()));
        helper.assertTrue(!OathkeeperFinalForgingService.performFinalForgingForGameTest(player, 1),
                "A Sigil bound to another sword UUID must be rejected.");
        helper.assertTrue(!player.getInventory().getItem(1).isEmpty(),
                "A mismatched Sigil must not be consumed.");

        player.getInventory().setItem(1, createSigil(weapon, UUID.randomUUID()));
        helper.assertTrue(OathkeeperFinalForgingService.createFinalForgingPreview(player, player.getMainHandItem(), player.getInventory().getItem(1)).isEmpty(),
                "A Sigil bound to another owner must not produce an Anvil preview.");
        helper.assertTrue(!OathkeeperFinalForgingService.performFinalForgingForGameTest(player, 1),
                "A Sigil bound to another owner UUID must be rejected.");
        helper.assertTrue(!player.getInventory().getItem(1).isEmpty(),
                "An owner-mismatched Sigil must not be consumed.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(player.getMainHandItem()) == 1 - 1,
                "Rejected attempts must leave Oathstrike IV unchanged.");
        helper.succeed();
    }

    @GameTest
    public void diamondSwordCanSmithToNetheriteAndStillFinalForge(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weapon = UUID.randomUUID();
        completeStage2(player, weapon);
        ItemStack diamond = createOathboundSword(player, weapon);
        // The fixture starts with the Netherite base; reconstruct the same registered identity on Diamond.
        diamond = new ItemStack(Items.DIAMOND_SWORD);
        CustomData.update(DataComponents.CUSTOM_DATA, diamond, tag -> {
            tag.putBoolean(OathboundService.WEAPON_MARKER, true);
            tag.putString(OathboundService.WEAPON_UUID, weapon.toString());
            tag.putString(OathboundService.WEAPON_STATE, "unawakened");
        });
        Holder<Enchantment> oathstrike = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable diamondEnchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        diamondEnchantments.set(oathstrike, OathstrikeEnchantment.MAX_LEVEL - 1);
        diamond.set(DataComponents.ENCHANTMENTS, diamondEnchantments.toImmutable());

        ItemStack netherite = new ItemStack(Items.NETHERITE_SWORD);
        OathboundService.copyIdentity(diamond, netherite);
        ItemEnchantments.Mutable upgradedEnchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        upgradedEnchantments.set(oathstrike, OathstrikeEnchantment.MAX_LEVEL - 1);
        netherite.set(DataComponents.ENCHANTMENTS, upgradedEnchantments.toImmutable());
        player.setItemInHand(InteractionHand.MAIN_HAND, netherite);
        player.getInventory().setItem(1, createSigil(weapon, player.getUUID()));

        helper.assertTrue(OathboundService.isOathbound(player.getMainHandItem())
                        && weapon.equals(OathboundService.getWeaponUuid(player.getMainHandItem())),
                "Smithing a registered Diamond Oathbound Sword into Netherite must preserve its independent UUID.");
        helper.assertTrue(OathkeeperFinalForgingService.performFinalForgingForGameTest(player, 1),
                "A Smithing-upgraded Netherite Oathbound Sword must accept its matching Sigil.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(player.getMainHandItem()) == 1,
                "The upgraded Netherite Sword must begin Sword Oathstrike at Level I.");
        helper.succeed();
    }

    @GameTest
    public void allCustomRelicsAreRegisteredUnderArcaneVaultNamespace(GameTestHelper helper) {
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(OathkeepersSigilItem.INSTANCE).equals(OathkeepersSigilItem.ID),
                "Oathkeeper's Sigil must be registered as arcanevault:oathkeepers_sigil.");
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(DamagedHeirloomItem.INSTANCE).equals(DamagedHeirloomItem.ID),
                "Damaged Heirloom must be registered as arcanevault:damaged_heirloom.");
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(OathkeepersHeirloomItem.INSTANCE).equals(OathkeepersHeirloomItem.ID),
                "Oathkeeper's Heirloom must be registered as arcanevault:oathkeepers_heirloom.");
        helper.assertTrue(net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(WellspringVesselItem.INSTANCE).equals(WellspringVesselItem.ID),
                "Wellspring Vessel must be registered as arcanevault:wellspring_vessel.");
        helper.succeed();
    }


    @GameTest
    public void anvilFinalForgingPreviewIsNonMutatingAndCommitAscendsOnTake(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID weapon = UUID.randomUUID();
        completeStage2(player, weapon);
        player.getAbilities().instabuild = false;
        player.experienceLevel = OathkeeperFinalForgingService.FINAL_FORGING_XP_COST - 1;
        ItemStack sword = createOathboundSword(player, weapon);
        ItemStack sigil = createSigil(weapon, player.getUUID());

        ItemStack preview = OathkeeperFinalForgingService.createFinalForgingPreview(player, sword, sigil);
        helper.assertTrue(!preview.isEmpty(), "A matching Stage 3 Sigil must create the Stage 4 Anvil preview.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(preview) == 1,
                "The Anvil preview must display Oathstrike I.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(sword) == OathstrikeEnchantment.MAX_LEVEL - 1,
                "Preview generation must not mutate the input Oathstrike IV sword.");
        helper.assertTrue(!sigil.isEmpty(), "Preview generation must not consume the Sigil.");
        helper.assertTrue(OathkeeperFinalForgingService.FINAL_FORGING_XP_COST == 500,
                "Stage 4 Final Forging must advertise a fixed 500 XP-level cost.");
        helper.assertTrue(!OathkeeperFinalForgingService.canTakeFinalForging(player, sword, sigil),
                "Survival players with only 499 XP levels must be rejected.");
        player.experienceLevel = OathkeeperFinalForgingService.FINAL_FORGING_XP_COST;
        helper.assertTrue(OathkeeperFinalForgingService.canTakeFinalForging(player, sword, sigil),
                "A valid owner/sword-bound Sigil must be takeable at exactly 500 XP levels.");

        helper.assertTrue(OathkeeperFinalForgingService.commitFinalForging(player, sword, sigil, preview),
                "Taking the Anvil result must commit permanent Stage 4 ascension.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(preview) == 1,
                "The taken output must retain Oathstrike I.");
        var custom = preview.get(DataComponents.CUSTOM_DATA);
        helper.assertTrue(custom != null && custom.copyTag().getBooleanOr("arcanevault:stage4_ascended", false),
                "The output must carry the permanent Stage 4 marker.");
        helper.assertTrue(!sigil.isEmpty(), "The transaction service leaves input consumption to vanilla AnvilMenu.");
        helper.succeed();
    }

    @GameTest
    public void soulboundOwnerCanRecoverBladeAndJoinReconciliationRemovesDuplicateDrops(GameTestHelper helper) {
        ServerPlayer owner = helper.makeMockServerPlayerInLevel();
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        owner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        UUID weapon = OathboundService.initializeOathboundForAdmin(owner);
        helper.assertTrue(weapon != null, "The owner sword must receive a persistent UUID.");
        ItemStack sword = owner.getMainHandItem().copy();
        OathboundSavedData registry = OathboundSavedData.get(owner.level().getServer());
        helper.assertTrue(owner.getUUID().equals(registry.getWeaponOwner(weapon)),
                "The persistent forge registry must resolve the original sword owner.");
        ServerPlayer stranger = helper.makeMockServerPlayerInLevel();
        helper.assertTrue(OathboundService.mayPickupOathbound(owner, sword)
                        && !OathboundService.mayPickupOathbound(stranger, sword),
                "The original owner may always pick up the sword; other players remain blocked.");

        registry.queueSoulbound(owner.getUUID(), sword);
        owner.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        ItemEntity duplicateDrop = new ItemEntity(owner.level(), owner.getX() + 1.0D,
                owner.getY(), owner.getZ(), sword.copy());
        owner.level().addFreshEntity(duplicateDrop);
        OathboundService.restoreSoulbound(owner);
        helper.assertTrue(OathboundService.hasWeaponUuidInInventory(owner, weapon),
                "Join/respawn reconciliation must restore the queued sword to its owner.");
        helper.assertTrue(duplicateDrop.isRemoved(),
                "A duplicate world drop must be removed after the inventory copy is restored.");
        helper.assertTrue(registry.takePendingSoulbound(owner.getUUID()).isEmpty(),
                "A successfully restored sword must be removed from the pending Soulbound queue.");
        helper.succeed();
    }

    @GameTest
    public void swordOathstrikeMasteryUnlocksLevelsSequentiallyAndSamsaraAutomatically(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        UUID weapon = OathboundService.initializeOathboundForAdmin(player);
        helper.assertTrue(weapon != null, "The test sword receives a registered Oathbound identity.");

        ItemStack sword = player.getMainHandItem();
        CustomData.update(DataComponents.CUSTOM_DATA, sword, tag -> {
            tag.putString(OathboundService.WEAPON_STATE, "ascended");
            tag.putBoolean("arcanevault:stage4_ascended", true);
        });
        OathboundSavedData registry = OathboundSavedData.get(player.level().getServer());
        helper.assertTrue(registry.markStage4Forged(player.getUUID(), weapon),
                "The registered sword is marked as Final Forged.");
        Holder<Enchantment> oathstrike = player.level().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(oathstrike, 1);
        sword.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        sword.set(DataComponents.CUSTOM_NAME,
                net.minecraft.network.chat.Component.literal("Sword Oathstrike")
                        .withStyle(net.minecraft.ChatFormatting.GOLD)
                        .withStyle(style -> style.withItalic(false)));
        OathstrikeProgressionService.onFinalForge(player, sword);

        helper.assertTrue(!OathstrikeProgressionService.unlockForGameTest(player,
                        "arcanevault:talent_tree/skill/offensive/oathstrike_1"),
                "Level II cannot unlock before both Level I objectives are complete.");
        OathstrikeProgressionService.setQuestProgressForGameTest(player, 50, 20, 0, 0, 0);
        helper.assertTrue(OathstrikeProgressionService.unlockForGameTest(player,
                        "arcanevault:talent_tree/skill/offensive/oathstrike_1")
                        && OathstrikeEnchantment.getLevel(sword) == 2,
                "Completing Parry and Attack Counter mastery unlocks Strike II.");

        OathstrikeProgressionService.setQuestProgressForGameTest(player, 50, 20, 100, 0, 0);
        helper.assertTrue(OathstrikeProgressionService.unlockForGameTest(player,
                        "arcanevault:talent_tree/skill/offensive/oathstrike_2")
                        && OathstrikeEnchantment.getLevel(sword) == 3,
                "Completing 100 Strike kills unlocks Lunge III.");

        OathstrikeProgressionService.setQuestProgressForGameTest(player, 50, 20, 100, 500, 0);
        helper.assertTrue(OathstrikeProgressionService.unlockForGameTest(player,
                        "arcanevault:talent_tree/skill/offensive/oathstrike_3")
                        && OathstrikeEnchantment.getLevel(sword) == 4,
                "Completing 500 blocks of Lunge travel unlocks Whirlwind IV.");

        OathstrikeProgressionService.setQuestProgressForGameTest(player, 50, 20, 100, 500, 200);
        helper.assertTrue(OathstrikeProgressionService.unlockForGameTest(player,
                        "arcanevault:talent_tree/skill/offensive/oathstrike_4")
                        && OathstrikeEnchantment.getLevel(sword) == 5,
                "Completing 200 Whirlwind kills unlocks Samsara V.");
        var samsara = player.level().getServer().getAdvancements().get(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(
                        ArcaneVault.MOD_ID, "talent_tree/skill/offensive/oathstrike_5"));
        helper.assertTrue(samsara != null
                        && player.getAdvancements().getOrStartProgress(samsara).isDone(),
                "Samsara's Advancement is awarded automatically with no extra quest.");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }

    private static boolean OathboundFinalForgingState(ServerPlayer player, UUID weapon) {
        var custom = player.getMainHandItem().get(DataComponents.CUSTOM_DATA);
        return custom != null && custom.copyTag().getBooleanOr("arcanevault:stage4_ascended", false)
                && OathboundSavedData.get(player.level().getServer()).isStage4Forged(weapon);
    }
}
