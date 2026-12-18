package com.usuup.arcanevault;

import java.util.UUID;
import java.lang.reflect.Method;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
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
        ItemStack sigil = new ItemStack(Items.NETHER_STAR);
        CustomData.update(DataComponents.CUSTOM_DATA, sigil, tag -> {
            tag.putBoolean(SIGIL_MARKER, true);
            tag.putString("OathboundWeaponUUID", weapon.toString());
            tag.putString("OathboundOwnerUUID", owner.toString());
        });
        return sigil;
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
        helper.assertTrue(OathstrikeEnchantment.getLevel(player.getMainHandItem()) == OathstrikeEnchantment.MAX_LEVEL,
                "The sword must permanently receive Oathstrike V.");
        helper.assertTrue(OathboundFinalForgingState(player, weapon),
                "Both the item component and OathboundSavedData must record Stage 4 ascension.");
        helper.assertTrue(OathboundService.isOathbound(player.getMainHandItem()),
                "An ascended sword must retain its Oathbound identity.");

        helper.assertTrue(!OathkeeperFinalForgingService.performFinalForgingForGameTest(player, 1),
                "A second final-forging attempt must be rejected.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(player.getMainHandItem()) == OathstrikeEnchantment.MAX_LEVEL,
                "A rejected repeat attempt must not lower or otherwise alter Oathstrike V.");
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
        helper.assertTrue(!OathkeeperFinalForgingService.performFinalForgingForGameTest(player, 1),
                "A Sigil bound to another owner UUID must be rejected.");
        helper.assertTrue(!player.getInventory().getItem(1).isEmpty(),
                "An owner-mismatched Sigil must not be consumed.");
        helper.assertTrue(OathstrikeEnchantment.getLevel(player.getMainHandItem()) == OathstrikeEnchantment.MAX_LEVEL - 1,
                "Rejected attempts must leave Oathstrike IV unchanged.");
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
