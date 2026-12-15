package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.SimpleContainer;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public final class OathboundGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void heirloomRecipeProducesMarkedEchoShard(GameTestHelper helper) {
        List<ItemStack> grid = List.of(
                new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.GOLD_INGOT),
                new ItemStack(Items.SHIELD), new ItemStack(Items.ECHO_SHARD), new ItemStack(Items.SHIELD),
                new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.IRON_BLOCK), new ItemStack(Items.GOLD_INGOT)
        );
        CraftingInput input = CraftingInput.of(3, 3, grid);
        Optional<RecipeHolder<CraftingRecipe>> recipe = helper.getLevel().getServer().getRecipeManager()
                .getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel(), (ResourceKey<Recipe<?>>) null);
        helper.assertTrue(recipe.isPresent(), "The 3x3 Oathkeeper's Heirloom recipe must be registered");
        if (recipe.isPresent()) {
            ItemStack result = recipe.get().value().assemble(input);
            helper.assertTrue(OathboundService.isMarkedHeirloom(result),
                    "The recipe output must carry the ArcaneVault Heirloom marker");
            helper.assertTrue(result.is(Items.ECHO_SHARD), "The Heirloom must remain a vanilla Echo Shard");
            helper.assertTrue(result.get(DataComponents.LORE) != null
                            && result.get(DataComponents.LORE).lines().size() == 3,
                    "The Heirloom must retain exactly three approved lore lines");
        }
        helper.succeed();
    }

    @GameTest
    public void ordinaryEchoShardCannotForgeOathboundSword(GameTestHelper helper) {
        ItemStack ordinaryShard = new ItemStack(Items.ECHO_SHARD);
        helper.assertTrue(!OathboundService.isMarkedHeirloom(ordinaryShard),
                "An ordinary Echo Shard must not satisfy the Heirloom marker check");
        helper.assertTrue(OathboundService.createFirstForgingPreview(new ItemStack(Items.DIAMOND_SWORD)).isEmpty(),
                "A Diamond Sword without a marked Heirloom must not create a First Forging preview");
        helper.succeed();
    }

    @GameTest
    public void anvilShowsTwoHundredLevelCostAndCommitsOnlyOnTake(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.giveExperienceLevels(200);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlock(pos, Blocks.ANVIL.defaultBlockState(), 3);

        AnvilMenu menu = new AnvilMenu(1, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), pos));
        player.containerMenu = menu;
        Slot targetSlot = menu.getSlot(0);
        Slot heirloomSlot = menu.getSlot(1);
        helper.assertTrue(heirloomSlot.mayPlace(OathboundService.createHeirloom()),
                "The vanilla Anvil additional slot must accept a marked Oathkeeper's Heirloom");
        ItemStack priorWorkSword = new ItemStack(Items.DIAMOND_SWORD);
        priorWorkSword.set(DataComponents.REPAIR_COST, 127);
        targetSlot.set(priorWorkSword);
        heirloomSlot.set(OathboundService.createHeirloom());
        menu.createResult();

        helper.assertTrue(menu.getCost() == 200, "First Forging preview must show exactly 200 levels");
        helper.assertTrue(!menu.getSlot(2).getItem().isEmpty(), "The Anvil must show the Oathbound Sword output");
        helper.assertTrue(menu.getSlot(2).mayPickup(player),
                "The output must be takeable at 200 levels despite vanilla's 39-level limit");

        menu.clicked(2, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        ItemStack carried = menu.getCarried();
        helper.assertTrue(OathboundService.isOathbound(carried),
                "Taking the output must commit an Oathbound Sword with a UUID");
        helper.assertTrue(player.experienceLevel == 0, "Exactly 200 XP levels must be charged");
        helper.assertTrue(menu.getSlot(0).getItem().isEmpty(), "The original sword input must be consumed");
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(), "Exactly one Heirloom must be consumed");
        helper.succeed();
    }

    @GameTest
    public void firstForgingRejectsInsufficientLevelsWithoutMutatingInputs(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.giveExperienceLevels(199);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack heirloom = OathboundService.createHeirloom();
        ItemStack output = OathboundService.createFirstForgingPreview(sword);
        int catalystCount = heirloom.getCount();

        helper.assertTrue(!OathboundService.canTakeFirstForging(player, sword, heirloom),
                "199 levels must be rejected");
        helper.assertTrue(player.experienceLevel == 199 && heirloom.getCount() == catalystCount,
                "Rejected First Forging must not charge XP or consume the Heirloom");
        helper.assertTrue(!OathboundService.isOathbound(output),
                "A preview must not receive an authoritative UUID before output is taken");
        helper.succeed();
    }

    @GameTest
    public void firstForgingCreatesUniqueUuidAndWorldRegistryEntry(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.giveExperienceLevels(200);
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        ItemStack heirloom = OathboundService.createHeirloom();
        ItemStack output = sword.copy();

        helper.assertTrue(OathboundService.commitFirstForging(player, sword, heirloom, output),
                "A valid Netherite Sword and marked Heirloom should commit");
        UUID id = OathboundService.getWeaponUuid(output);
        helper.assertTrue(id != null, "A unique UUID must be written to the forged weapon");
        helper.assertTrue(OathboundSavedData.get(player.level().getServer()).containsWeapon(id),
                "The UUID must be registered in World Persistent Registry");
        player.giveExperienceLevels(200);
        ItemStack secondSword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack secondOutput = secondSword.copy();
        helper.assertTrue(OathboundService.commitFirstForging(
                        player, secondSword, OathboundService.createHeirloom(), secondOutput),
                "A second valid forging must also commit");
        helper.assertTrue(!id.equals(OathboundService.getWeaponUuid(secondOutput)),
                "Two separately forged swords must never share a UUID");
        helper.assertTrue(output.get(DataComponents.ENCHANTMENTS) == null
                        || output.get(DataComponents.ENCHANTMENTS).isEmpty(),
                "First Forging must not grant Oathstrike I or any enchantment");
        helper.assertTrue("Oathbound Sword".equals(output.getHoverName().getString()),
                "The forged item must use the Oathbound Sword name");
        helper.assertTrue(output.hasFoil(), "The Oathbound Sword must display enchantment glint");
        helper.succeed();
    }

    @GameTest
    public void oathboundItemEntitySurvivesFireLavaExplosionCactusAndDespawn(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.giveExperienceLevels(200);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack output = sword.copy();
        helper.assertTrue(OathboundService.commitFirstForging(
                        player, sword, OathboundService.createHeirloom(), output),
                "Test setup must create a valid Oathbound Sword");

        ItemEntity entity = new ItemEntity(helper.getLevel(), 1.5, 2.0, 1.5, output);
        helper.getLevel().addFreshEntity(entity);
        entity.tick();
        helper.assertTrue(entity.getAge() == -32768, "Oathbound ItemEntity must use unlimited lifetime");
        helper.assertTrue(entity.fireImmune(), "Oathbound ItemEntity must be fire immune on client and server");
        helper.assertTrue(!entity.hurtServer(helper.getLevel(), helper.getLevel().damageSources().inFire(), 20.0F),
                "Fire damage must not destroy the Oathbound ItemEntity");
        helper.assertTrue(!entity.hurtServer(helper.getLevel(), helper.getLevel().damageSources().lava(), 20.0F),
                "Lava damage must not destroy the Oathbound ItemEntity");
        helper.assertTrue(!entity.hurtServer(helper.getLevel(), helper.getLevel().damageSources().cactus(), 20.0F),
                "Cactus damage must not destroy the Oathbound ItemEntity");
        helper.assertTrue(entity.ignoreExplosion(null), "Explosions must ignore the Oathbound ItemEntity");
        helper.assertTrue(entity.isAlive(), "The protected Oathbound ItemEntity must remain alive");
        helper.succeed();
    }

    @GameTest
    public void oathboundSoulboundItemIsStashedAndRestoredOnRespawn(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.giveExperienceLevels(200);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack output = sword.copy();
        helper.assertTrue(OathboundService.commitFirstForging(
                        player, sword, OathboundService.createHeirloom(), output),
                "Test setup must create an Oathbound Sword");
        player.getInventory().setItem(0, output);

        OathboundService.captureSoulbound(player);
        helper.assertTrue(player.getInventory().getItem(0).isEmpty(),
                "Soulbound capture must remove the sword from ordinary death drops");
        OathboundService.restoreSoulbound(player);
        helper.assertTrue(OathboundService.isOathbound(player.getInventory().getItem(0)),
                "Soulbound restore must return the same Oathbound identity to the player");
        helper.succeed();
    }

    @GameTest
    public void uuidSurvivesContainerTransferAndDiamondToNetheriteSmithingCopy(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        player.giveExperienceLevels(200);
        ItemStack diamond = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack bound = diamond.copy();
        helper.assertTrue(OathboundService.commitFirstForging(
                        player, diamond, OathboundService.createHeirloom(), bound),
                "Test setup must create an Oathbound Diamond Sword");
        UUID originalId = OathboundService.getWeaponUuid(bound);

        SimpleContainer chest = new SimpleContainer(9);
        chest.setItem(4, bound.copy());
        ItemStack transferred = chest.getItem(4);
        helper.assertTrue(originalId.equals(OathboundService.getWeaponUuid(transferred)),
                "Container storage must preserve the exact Sword UUID");

        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 1));
        helper.getLevel().setBlock(pos, Blocks.SMITHING_TABLE.defaultBlockState(), 3);
        SmithingMenu menu = new SmithingMenu(2, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), pos));
        player.containerMenu = menu;
        menu.getSlot(0).set(new ItemStack(Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE));
        menu.getSlot(1).set(transferred.copy());
        menu.getSlot(2).set(new ItemStack(Items.NETHERITE_INGOT));
        menu.createResult();
        helper.assertTrue(menu.getSlot(3).getItem().is(Items.NETHERITE_SWORD),
                "Vanilla Smithing must produce a Netherite Sword");
        menu.clicked(3, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        ItemStack netherite = menu.getCarried();
        helper.assertTrue(originalId.equals(OathboundService.getWeaponUuid(netherite)),
                "The actual Smithing output transaction must preserve the same UUID");
        helper.assertTrue(OathboundService.isOathbound(netherite),
                "The Netherite upgrade must remain Oathbound");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
