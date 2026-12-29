package com.usuup.arcanevault;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.StreamSupport;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.npc.wanderingtrader.WanderingTrader;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.fabricmc.loader.api.FabricLoader;

public final class ArcaneVaultGameTests implements CustomTestMethodInvoker {
    private static final ResourceKey<Enchantment> QUARRY = enchantmentKey("arcanevault", "quarry");
    private static final ResourceKey<Enchantment> EFFICIENCY = enchantmentKey("minecraft", "efficiency");
    private static final ResourceKey<Enchantment> THERMAL_GLIDE = enchantmentKey("arcanevault", "thermal_glide");
    private static final ResourceKey<Enchantment> TAILWIND = enchantmentKey("arcanevault", "tailwind");
    private static final ResourceKey<Enchantment> PRESERVATION = enchantmentKey("arcanevault", "preservation");
    private static final ResourceKey<Enchantment> OATHSTRIKE = enchantmentKey("arcanevault", "oathstrike");
    private static final TagKey<Enchantment> PENCHANT_UNIQUE = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("penchant", "unique"));
    private static final TagKey<Enchantment> PENCHANT_COMMON = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("penchant", "common"));
    private static final TagKey<Enchantment> PENCHANT_UNCOMMON = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("penchant", "uncommon"));
    private static final TagKey<Enchantment> PENCHANT_NO_LEVELING = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("penchant", "no_leveling"));
    private static final TagKey<Item> ENCHANTABLE_MINING_ITEMS = TagKey.create(
            Registries.ITEM, Identifier.fromNamespaceAndPath("minecraft", "enchantable/mining"));
    private static final TagKey<Enchantment> PENCHANT_RARE = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("penchant", "rare"));
    private static final TagKey<Enchantment> PENCHANT_ON_RANDOM_LOOT_BOOKS = TagKey.create(
            Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("penchant", "on_random_loot_books"));

    @GameTest
    public void quarryAndLeylineHudShareFixedSegmentGeometry(GameTestHelper helper) {
        helper.assertTrue(ArcaneVaultHudLayout.BAR_SEGMENT_COUNT == 16,
                "Quarry and Leyline HUD bars must always contain exactly 16 segments");
        helper.assertTrue(ArcaneVaultHudLayout.BAR_SEGMENT_WIDTH == 6
                        && ArcaneVaultHudLayout.BAR_SEGMENT_HEIGHT == 6
                        && ArcaneVaultHudLayout.BAR_SEGMENT_GAP == 1,
                "Quarry and Leyline HUD segments must share the same dimensions and spacing");
        helper.assertTrue(ArcaneVaultHudLayout.getBarWidth() == 111,
                "Both HUD bars must have the same fixed 111-pixel unscaled width");
        helper.succeed();
    }

    @GameTest
    public void talentInfoPanelLeftShiftTogglesOncePerPress(GameTestHelper helper) {
        TalentNodeInfoPanelState state = new TalentNodeInfoPanelState();
        helper.assertTrue(!state.isOpen(), "Talent detail panel starts closed");
        helper.assertTrue(state.pressLeftShift() && state.isOpen(),
                "One Left Shift press opens the panel");
        helper.assertTrue(state.pressLeftShift() && state.isOpen(),
                "Key repeat while Left Shift remains down must not toggle the panel closed");
        state.releaseLeftShift();
        helper.assertTrue(state.isOpen(),
                "Releasing Left Shift must not close the persistent panel");
        helper.assertTrue(state.pressLeftShift() && !state.isOpen(),
                "A second physical Left Shift press closes the panel");
        state.releaseLeftShift();
        helper.succeed();
    }

    @GameTest
    public void talentInfoPanelContentOrderIsTitleProgressDescriptionRequirementsStatus(GameTestHelper helper) {
        List<Component> content = TalentNodeTooltipFormatter.composePanelContent(
                Component.literal("Hoardhold I"),
                Component.literal("Progress: 2/3"),
                Component.literal("Expands the reserve for stackable items."),
                List.of(Component.literal("✓ Requirement A: 1/1"), Component.literal("○ Requirement B: 0/1")),
                Component.literal("Use the Unlock button to open this talent."));
        helper.assertTrue(content.size() == 6, "Panel contains title, progress, description, criteria, and footer");
        helper.assertTrue(content.get(0).getString().equals("Hoardhold I"), "Title is first");
        helper.assertTrue(content.get(1).getString().equals("Progress: 2/3"), "Progress is directly below title");
        helper.assertTrue(content.get(2).getString().startsWith("Expands"), "Description follows progress");
        helper.assertTrue(content.get(3).getString().equals("Requirements & Progress"), "Criteria section follows description");
        helper.assertTrue(content.get(4).getString().contains("1/1")
                        && content.get(5).getString().contains("0/1"),
                "Every requirement keeps its individual X/N progress and completion mark");
        helper.succeed();
    }

    @GameTest
    public void talentTreeHorizontalWheelUsesZoomAndShiftFallback(GameTestHelper helper) {
        double nativeWheel = AdvancementZoomState.horizontalWheelPixels(1.0D, 0.0D, false);
        double shiftFallback = AdvancementZoomState.horizontalWheelPixels(0.0D, -1.0D, true);
        helper.assertTrue(nativeWheel == AdvancementZoomState.HORIZONTAL_WHEEL_PIXELS,
                "Native horizontalAmount pans horizontally");
        helper.assertTrue(shiftFallback == -AdvancementZoomState.HORIZONTAL_WHEEL_PIXELS,
                "Shift plus vertical wheel is the horizontal fallback");
        helper.assertTrue(AdvancementZoomState.horizontalWheelPixels(0.0D, 1.0D, false) == 0.0D,
                "Vertical wheel alone does not pan the tree horizontally");
        AdvancementZoomState.setZoom(0.5F);
        helper.assertTrue(AdvancementZoomState.toTreeScrollDelta(nativeWheel) * 0.5D == nativeWheel,
                "Horizontal pan is normalized against 0.5x zoom");
        AdvancementZoomState.setZoom(1.6F);
        helper.assertTrue(Math.abs(AdvancementZoomState.toTreeScrollDelta(nativeWheel) * 1.6D - nativeWheel) < 1.0E-6D,
                "Horizontal pan is normalized against 1.6x zoom");
        AdvancementZoomState.setZoom(1.0F);
        helper.succeed();
    }

    @GameTest
    public void talentInfoPanelResetsScrollWhenHoveredNodeChanges(GameTestHelper helper) {
        TalentNodeInfoPanelState state = new TalentNodeInfoPanelState();
        state.update("arcanevault:talent_tree/skill/utility/hoardhold_1", 300, 60);
        state.scrollBy(80);
        helper.assertTrue(state.scrollOffset() > 0, "Long panel content can scroll");
        state.update("arcanevault:talent_tree/skill/utility/hoardhold_2", 300, 60);
        helper.assertTrue(state.scrollOffset() == 0, "Changing the hovered node resets vertical scroll to zero");
        helper.succeed();
    }

    @GameTest
    public void quarryAwardsPointsAndAppliesMiningEfficiency(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        addEnchantment(helper, tool, QUARRY, 1);
        addEnchantment(helper, tool, EFFICIENCY, 3);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);

        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 3);
        BlockState state = level.getBlockState(pos);

        QuarryEnchantment.onBlockBroken(player, level, pos, state);
        helper.assertTrue(QuarryEnchantment.getCurrentPoints(tool) >= 1.0D,
                "Breaking an obsidian-hardness block should award one Quarry point");

        QuarryEnchantment.updateMiningEfficiency(player);
        AttributeInstance miningEfficiency = player.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MINING_EFFICIENCY);
        helper.assertTrue(miningEfficiency != null, "Player must have MINING_EFFICIENCY attribute");
        helper.assertTrue(miningEfficiency.getValue() > miningEfficiency.getBaseValue(),
                "Quarry stacks must add to the player's MINING_EFFICIENCY attribute");
        helper.succeed();
    }

    @GameTest
    public void quarryDecayHonorsGraceAndTickIntervals(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        addEnchantment(helper, tool, QUARRY, 1);
        addEnchantment(helper, tool, EFFICIENCY, 3);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);

        var level = helper.getLevel();
        BlockPos first = helper.absolutePos(new BlockPos(1, 1, 1));
        BlockPos second = helper.absolutePos(new BlockPos(2, 1, 1));
        level.setBlock(first, Blocks.OBSIDIAN.defaultBlockState(), 3);
        level.setBlock(second, Blocks.OBSIDIAN.defaultBlockState(), 3);
        long started = level.getGameTime();

        QuarryEnchantment.onBlockBroken(player, level, first, level.getBlockState(first));
        QuarryEnchantment.onBlockBroken(player, level, second, level.getBlockState(second));
        helper.assertTrue(Math.abs(QuarryEnchantment.getCurrentPoints(tool) - 2.0D) < 1.0E-6D,
                "Two qualifying blocks should accumulate two Quarry points");

        helper.assertTrue(!QuarryEnchantment.processDecay(tool, started + 99L),
                "Quarry must retain progress throughout its 100-tick grace period");
        helper.assertTrue(Math.abs(QuarryEnchantment.getCurrentPoints(tool) - 2.0D) < 1.0E-6D,
                "Quarry must not decay before the grace period ends");
        helper.assertTrue(QuarryEnchantment.processDecay(tool, started + 100L),
                "The first decay interval should remove one point");
        helper.assertTrue(Math.abs(QuarryEnchantment.getCurrentPoints(tool) - 1.0D) < 1.0E-6D,
                "The first decay interval should leave one point");
        helper.assertTrue(!QuarryEnchantment.processDecay(tool, started + 119L),
                "A second point must not decay before the next 20-tick interval");
        helper.assertTrue(QuarryEnchantment.processDecay(tool, started + 120L),
                "The next interval should remove the remaining point");
        helper.assertTrue(QuarryEnchantment.getCurrentPoints(tool) == 0.0D,
                "Quarry progress should return to zero after all points decay");
        helper.succeed();
    }

    @GameTest
    public void quarryRequiresEfficiencyAndSurvivalBlockBreak(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);

        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 3);
        BlockState state = level.getBlockState(pos);

        ItemStack quarryOnly = new ItemStack(Items.DIAMOND_PICKAXE);
        addEnchantment(helper, quarryOnly, QUARRY, 1);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, quarryOnly);
        QuarryEnchantment.onBlockBroken(player, level, pos, state);
        helper.assertTrue(QuarryEnchantment.getCurrentPoints(quarryOnly) == 0.0D,
                "Quarry must not accumulate points without Efficiency on the same item");

        ItemStack efficiencyOnly = new ItemStack(Items.DIAMOND_PICKAXE);
        addEnchantment(helper, efficiencyOnly, EFFICIENCY, 5);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, efficiencyOnly);
        QuarryEnchantment.onBlockBroken(player, level, pos, state);
        helper.assertTrue(QuarryEnchantment.getCurrentPoints(efficiencyOnly) == 0.0D,
                "Efficiency without Quarry must not accumulate Quarry points");

        ItemStack creativeTool = new ItemStack(Items.DIAMOND_PICKAXE);
        addEnchantment(helper, creativeTool, QUARRY, 3);
        addEnchantment(helper, creativeTool, EFFICIENCY, 5);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, creativeTool);
        player.setGameMode(GameType.CREATIVE);
        QuarryEnchantment.onBlockBroken(player, level, pos, state);
        helper.assertTrue(QuarryEnchantment.getCurrentPoints(creativeTool) == 0.0D,
                "Creative block breaking must not accumulate Quarry points");
        helper.succeed();
    }

    @GameTest
    public void quarryRemovesMiningSpeedModifierWhenHeldToolStopsQualifying(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);

        ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
        addEnchantment(helper, tool, QUARRY, 1);
        addEnchantment(helper, tool, EFFICIENCY, 3);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);

        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 3);
        QuarryEnchantment.onBlockBroken(player, level, pos, level.getBlockState(pos));

        AttributeInstance miningEfficiency = player.getAttribute(
                net.minecraft.world.entity.ai.attributes.Attributes.MINING_EFFICIENCY);
        helper.assertTrue(miningEfficiency != null,
                "Player must have MINING_EFFICIENCY attribute");
        double baseValue = miningEfficiency.getBaseValue();

        QuarryEnchantment.updateMiningEfficiency(player);
        helper.assertTrue(miningEfficiency.getValue() > baseValue,
                "A qualifying Quarry + Efficiency tool must apply the speed modifier");

        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND,
                new ItemStack(Items.DIAMOND_PICKAXE));
        QuarryEnchantment.updateMiningEfficiency(player);
        helper.assertTrue(Math.abs(miningEfficiency.getValue() - baseValue) < 1.0E-6D,
                "Changing to a tool without Quarry must remove the transient speed modifier");
        helper.succeed();
    }

    @GameTest
    public void quarryScalingCoversAllEfficiencyAndQuarryLevels(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);

        var level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(pos, Blocks.OBSIDIAN.defaultBlockState(), 3);
        BlockState state = level.getBlockState(pos);
        AttributeInstance miningEfficiency = player.getAttribute(
                net.minecraft.world.entity.ai.attributes.Attributes.MINING_EFFICIENCY);
        helper.assertTrue(miningEfficiency != null,
                "Player must have MINING_EFFICIENCY attribute before scaling tests");

        for (int quarryLevel = 1; quarryLevel <= 3; quarryLevel++) {
            int maxStacks = QuarryEnchantment.getMaxStacksForLevel(quarryLevel);

            for (int efficiencyLevel = 1; efficiencyLevel <= 5; efficiencyLevel++) {
                // Remove the prior trial's Quarry modifier before equipping the next stack.
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
                QuarryEnchantment.updateMiningEfficiency(player);

                ItemStack tool = new ItemStack(Items.DIAMOND_PICKAXE);
                addEnchantment(helper, tool, QUARRY, quarryLevel);
                addEnchantment(helper, tool, EFFICIENCY, efficiencyLevel);
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, tool);

                for (int i = 0; i < maxStacks; i++) {
                    QuarryEnchantment.onBlockBroken(player, level, pos, state);
                }

                helper.assertTrue(QuarryEnchantment.getCurrentStacks(tool) == maxStacks,
                        "Quarry " + quarryLevel + " should reach its " + maxStacks + "-stack cap");

                double before = miningEfficiency.getValue();
                QuarryEnchantment.updateMiningEfficiency(player);
                double actualBonus = miningEfficiency.getValue() - before;
                double expectedBonus = (efficiencyLevel * efficiencyLevel + 1.0D)
                        * maxStacks * QuarryEnchantment.getBonusPerStack(quarryLevel);

                helper.assertTrue(Math.abs(actualBonus - expectedBonus) < 1.0E-6D,
                        "Quarry " + quarryLevel + " + Efficiency " + efficiencyLevel
                                + " expected +" + expectedBonus + " Mining Efficiency, got +" + actualBonus);
            }
        }
        helper.succeed();
    }

    @GameTest
    public void quarrySupportsAllVanillaMiningToolFamilies(GameTestHelper helper) {
        var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> quarry = lookup.getOrThrow(QUARRY);
        java.util.List<Holder<Enchantment>> candidates = java.util.List.of(quarry);

        assertGenerated(helper, candidates, Items.DIAMOND_PICKAXE, quarry,
                "Quarry should be selectable for pickaxes");
        assertGenerated(helper, candidates, Items.DIAMOND_AXE, quarry,
                "Quarry should be selectable for axes");
        assertGenerated(helper, candidates, Items.DIAMOND_SHOVEL, quarry,
                "Quarry should be selectable for shovels");
        assertGenerated(helper, candidates, Items.DIAMOND_HOE, quarry,
                "Quarry should be selectable for hoes");
        helper.assertTrue(new ItemStack(Items.SHEARS).is(ENCHANTABLE_MINING_ITEMS),
                "Shears is present in the vanilla mining-enchantable item tag");
        helper.succeed();
    }

    @GameTest
    public void thermalGlideAddsLiftNearHeat(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos playerPos = helper.absolutePos(new BlockPos(0, 1, 0));
        player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
        ItemStack elytra = enchantedElytra(helper, THERMAL_GLIDE);
        player.setItemSlot(EquipmentSlot.CHEST, elytra);
        player.startFallFlying();
        player.setDeltaMovement(Vec3.ZERO);

        var level = helper.getLevel();
        BlockPos heatPos = helper.absolutePos(new BlockPos(10, 1, 0));
        level.setBlock(heatPos, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);

        ElytraEnchantments.processPlayer(level, player, 10L);
        helper.assertTrue(player.isFallFlying(), "Mock player should remain in fall-flying state");
        helper.assertTrue(player.getDeltaMovement().y > 0.0D,
                "Thermal Glide should add upward velocity near a thermal source");
        helper.succeed();
    }

    @GameTest
    public void thermalGlideDoesNotActivateOutsideTenBlockRadius(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos playerPos = helper.absolutePos(new BlockPos(0, 1, 0));
        player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
        player.setItemSlot(EquipmentSlot.CHEST, enchantedElytra(helper, THERMAL_GLIDE));
        player.startFallFlying();
        player.setDeltaMovement(Vec3.ZERO);

        var level = helper.getLevel();
        // GameTest structures can be placed near other tests. Clear every
        // thermal source in the scan radius so only the deliberately distant
        // magma block can influence this negative-radius assertion.
        for (int x = -10; x <= 10; x++) {
            for (int y = -10; y <= 10; y++) {
                for (int z = -10; z <= 10; z++) {
                    if (x * x + y * y + z * z > 100) continue;
                    BlockPos candidate = playerPos.offset(x, y, z);
                    var state = level.getBlockState(candidate);
                    if (state.is(Blocks.LAVA) || state.is(Blocks.FIRE)
                            || state.is(Blocks.SOUL_FIRE) || state.is(Blocks.MAGMA_BLOCK)) {
                        level.setBlock(candidate, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
        BlockPos distantHeat = helper.absolutePos(new BlockPos(15, 1, 0));
        level.setBlock(distantHeat, Blocks.MAGMA_BLOCK.defaultBlockState(), 3);

        ElytraEnchantments.processPlayer(level, player, 10L);
        helper.assertTrue(player.getDeltaMovement().y == 0.0D,
                "Thermal Glide must not lift the player when the nearest thermal source is outside 10 blocks");
        helper.succeed();
    }

    @GameTest
    public void tailwindBoostsAlignedGlide(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos playerPos = helper.absolutePos(new BlockPos(0, 1, 0));
        player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
        ItemStack elytra = enchantedElytra(helper, TAILWIND);
        player.setItemSlot(EquipmentSlot.CHEST, elytra);
        player.startFallFlying();
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.setYHeadRot(0.0F);
        player.setYBodyRot(0.0F);
        player.setDeltaMovement(0.0D, 0.0D, 0.8D);

        var level = helper.getLevel();
        double speedBefore = horizontalSpeed(player.getDeltaMovement());
        ElytraEnchantments.processPlayer(level, player, 5L);
        double speedAfter = horizontalSpeed(player.getDeltaMovement());

        helper.assertTrue(player.isFallFlying(), "Mock player should be in fall-flying state");
        helper.assertTrue(speedAfter > speedBefore,
                "Tailwind should accelerate a glide aligned with the player's look direction");
        helper.succeed();
    }

    @GameTest
    public void tailwindRejectsMisalignedAndOutOfRangeGlideSpeed(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos playerPos = helper.absolutePos(new BlockPos(0, 1, 0));
        player.setPos(playerPos.getX() + 0.5D, playerPos.getY(), playerPos.getZ() + 0.5D);
        player.setItemSlot(EquipmentSlot.CHEST, enchantedElytra(helper, TAILWIND));
        player.startFallFlying();
        player.setYRot(0.0F);
        player.setXRot(0.0F);
        player.setYHeadRot(0.0F);
        player.setYBodyRot(0.0F);

        // Crosswise movement must not pass the 25-degree direction check.
        player.setDeltaMovement(0.8D, 0.0D, 0.0D);
        ElytraEnchantments.processPlayer(helper.getLevel(), player, 5L);
        helper.assertTrue(Math.abs(horizontalSpeed(player.getDeltaMovement()) - 0.8D) < 1.0E-6D,
                "Tailwind must not boost movement that is misaligned with the player's look direction");

        // The upper bound is exclusive: 2.15 blocks/tick must not receive another impulse.
        player.setDeltaMovement(0.0D, 0.0D, 2.15D);
        ElytraEnchantments.processPlayer(helper.getLevel(), player, 10L);
        helper.assertTrue(Math.abs(horizontalSpeed(player.getDeltaMovement()) - 2.15D) < 1.0E-6D,
                "Tailwind must not boost when horizontal speed is already at its 2.15 cap");

        // The lower bound is inclusive at 0.40; anything below it must be rejected.
        player.setDeltaMovement(0.0D, 0.0D, 0.39D);
        ElytraEnchantments.processPlayer(helper.getLevel(), player, 15L);
        helper.assertTrue(Math.abs(horizontalSpeed(player.getDeltaMovement()) - 0.39D) < 1.0E-6D,
                "Tailwind must not boost horizontal speed below 0.40 blocks/tick");
        helper.succeed();
    }

    @GameTest
    public void quarryIsInEnchantingTableAndRandomLootGeneration(GameTestHelper helper) {
        assertPenchantLoaded(helper);
        var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> enchantment = lookup.getOrThrow(QUARRY);

        // Quarry is a common enchantment in Penchant, so it is available in the table by default.
        assertInTag(helper, enchantment, PENCHANT_COMMON, "Quarry must be in Penchant's common category");
        assertInTag(helper, enchantment, EnchantmentTags.IN_ENCHANTING_TABLE, "Quarry must be in the enchanting table tag");
        assertInTag(helper, enchantment, EnchantmentTags.ON_RANDOM_LOOT, "Quarry must be in the random loot tag");

        assertGenerated(helper, lookup.getTagOrEmpty(EnchantmentTags.IN_ENCHANTING_TABLE),
                Items.DIAMOND_PICKAXE, enchantment, "Quarry should be selectable by enchanting-table generation");
        assertGenerated(helper, lookup.getTagOrEmpty(EnchantmentTags.ON_RANDOM_LOOT),
                Items.DIAMOND_PICKAXE, enchantment, "Quarry should be selectable on random-loot equipment");
        helper.succeed();
    }

    @GameTest
    public void thermalGlideIsRareAndCanBeGeneratedAsRandomLoot(GameTestHelper helper) {
        assertPenchantLoaded(helper);
        var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> enchantment = lookup.getOrThrow(THERMAL_GLIDE);

        // Penchant keeps rare enchantments out of the default table pool; enchanted books unlock them.
        assertInTag(helper, enchantment, PENCHANT_RARE, "Thermal Glide must be in Penchant's rare category");
        // Penchant redirects enchanted-book loot to its dedicated tag instead of minecraft:on_random_loot.
        assertInTag(helper, enchantment, PENCHANT_ON_RANDOM_LOOT_BOOKS,
                "Thermal Glide must be in Penchant's random-loot book tag");

        assertGenerated(helper, lookup.getTagOrEmpty(PENCHANT_ON_RANDOM_LOOT_BOOKS),
                Items.BOOK, enchantment, "Thermal Glide should be selectable by Penchant random-loot book generation");
        helper.succeed();
    }

    @GameTest
    public void tailwindIsRareAndCanBeGeneratedAsRandomLoot(GameTestHelper helper) {
        assertPenchantLoaded(helper);
        var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> enchantment = lookup.getOrThrow(TAILWIND);

        // Penchant keeps rare enchantments out of the default table pool; enchanted books unlock them.
        assertInTag(helper, enchantment, PENCHANT_RARE, "Tailwind must be in Penchant's rare category");
        // Penchant redirects enchanted-book loot to its dedicated tag instead of minecraft:on_random_loot.
        assertInTag(helper, enchantment, PENCHANT_ON_RANDOM_LOOT_BOOKS,
                "Tailwind must be in Penchant's random-loot book tag");

        assertGenerated(helper, lookup.getTagOrEmpty(PENCHANT_ON_RANDOM_LOOT_BOOKS),
                Items.BOOK, enchantment, "Tailwind should be selectable by Penchant random-loot book generation");
        helper.succeed();
    }

    private static void assertPenchantLoaded(GameTestHelper helper) {
        helper.assertTrue(FabricLoader.getInstance().isModLoaded("penchant"),
                "Penchant must be present in the GameTest runtime");
    }

    private static void assertInTag(GameTestHelper helper, Holder<Enchantment> enchantment,
                                    net.minecraft.tags.TagKey<Enchantment> tag, String message) {
        var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        java.util.List<String> entries = new java.util.ArrayList<>();
        for (Holder<Enchantment> entry : lookup.getTagOrEmpty(tag)) {
            entries.add(entry.toString());
        }
        helper.assertTrue(enchantment.is(tag), message + "; loaded tag entries=" + entries);
    }

    private static void assertGenerated(GameTestHelper helper,
                                        Iterable<Holder<Enchantment>> candidates,
                                        net.minecraft.world.item.Item item,
                                        Holder<Enchantment> expected,
                                        String message) {
        java.util.List<Holder<Enchantment>> pool = StreamSupport.stream(candidates.spliterator(), false).toList();
        boolean generated = false;
        for (long seed = 0; seed < 256 && !generated; seed++) {
            ItemStack result = EnchantmentHelper.enchantItem(
                    RandomSource.create(seed), new ItemStack(item), 50, pool.stream());
            ItemEnchantments enchantments = result.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
            ItemEnchantments storedEnchantments = result.getOrDefault(
                    DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY);
            generated = enchantments.getLevel(expected) > 0 || storedEnchantments.getLevel(expected) > 0;
        }
        helper.assertTrue(generated, message + " (256 deterministic random seeds were tried)");
    }

    private static ItemStack enchantedElytra(GameTestHelper helper, ResourceKey<Enchantment> enchantment) {
        ItemStack stack = new ItemStack(Items.ELYTRA);
        addEnchantment(helper, stack, enchantment, 1);
        return stack;
    }

    private static void addEnchantment(GameTestHelper helper, ItemStack stack,
                                       ResourceKey<Enchantment> key, int level) {
        Holder<Enchantment> holder = helper.getLevel().registryAccess()
                .lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(key);
        ItemEnchantments.Mutable mutable = new ItemEnchantments.Mutable(
                stack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY));
        mutable.set(holder, level);
        stack.set(DataComponents.ENCHANTMENTS, mutable.toImmutable());
    }

    private static ResourceKey<Enchantment> enchantmentKey(String namespace, String path) {
        return ResourceKey.create(Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath(namespace, path));
    }

    private static double horizontalSpeed(Vec3 velocity) {
        return Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
    }

    @GameTest
    public void preservationIsDirectlyEnchantableAndLevelsOnShield(GameTestHelper helper) {
        assertPenchantLoaded(helper);
        var lookup = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> holder = lookup.getOrThrow(PRESERVATION);
        TagKey<Enchantment> vanillaTable = TagKey.create(
                Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", "in_enchanting_table"));
        TagKey<Enchantment> disabled = TagKey.create(
                Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("penchant", "disabled"));
        assertInTag(helper, holder, PENCHANT_COMMON,
                "Preservation must be in Penchant Common for direct table enchanting");
        assertInTag(helper, holder, vanillaTable,
                "Preservation must be in the enchanting-table pool");
        helper.assertTrue(!holder.is(PENCHANT_UNCOMMON) && !holder.is(disabled),
                "Preservation must not be restricted to the Uncommon book/Librarian pool or disabled");

        ItemStack shield = new ItemStack(Items.SHIELD);
        addEnchantment(helper, shield, PRESERVATION, 3);
        ItemEnchantments enchantments = shield.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);
        helper.assertTrue(enchantments.getLevel(holder) == 3,
                "Preservation must continue to support Level III on a Shield");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack nonShield = new ItemStack(Items.DIAMOND);
        addEnchantment(helper, nonShield, PRESERVATION, 1);
        PreservationEnchantment.applyForSuccessfulBlock(player, nonShield);
        helper.assertTrue(player.getEffect(MobEffects.RESISTANCE) == null
                        && player.getEffect(MobEffects.ABSORPTION) == null,
                "Preservation must not activate from a non-Shield item");
        helper.succeed();
    }

    @GameTest
    public void preservationAppliesMatchingEffectsForAllLevels(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int level = 1; level <= 3; level++) {
            ItemStack shield = new ItemStack(Items.SHIELD);
            addEnchantment(helper, shield, PRESERVATION, level);
            PreservationEnchantment.applyForSuccessfulBlock(player, shield);

            MobEffectInstance resistance = player.getEffect(MobEffects.RESISTANCE);
            MobEffectInstance absorption = player.getEffect(MobEffects.ABSORPTION);
            int amplifier = level - 1;
            helper.assertTrue(resistance != null && resistance.getAmplifier() == amplifier
                            && resistance.getDuration() == 40,
                    "Preservation " + level + " must grant matching Resistance for two seconds");
            helper.assertTrue(absorption != null && absorption.getAmplifier() == amplifier
                            && absorption.getDuration() == 40,
                    "Preservation " + level + " must grant matching Absorption for two seconds");
            player.removeEffect(MobEffects.RESISTANCE);
            player.removeEffect(MobEffects.ABSORPTION);
        }
        helper.succeed();
    }

    @GameTest
    public void preservationGrantsSpeedWhileShieldIsRaisedAtAllLevels(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);

        for (int level = 1; level <= 3; level++) {
            player.stopUsingItem();
            player.removeEffect(MobEffects.SPEED);

            ItemStack shield = new ItemStack(Items.SHIELD);
            addEnchantment(helper, shield, PRESERVATION, level);
            player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, shield);
            player.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);

            PreservationEnchantment.tickPlayer(player);
            MobEffectInstance speed = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(speed != null && speed.getAmplifier() == 0
                            && speed.getDuration() == 40,
                    "Preservation " + level + " must grant Speed I for 40 ticks while the Shield is raised");

            player.removeEffect(MobEffects.SPEED);
            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 10, 0));
            PreservationEnchantment.tickPlayer(player);
            speed = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(speed != null && speed.getAmplifier() == 0
                            && speed.getDuration() == 40,
                    "Speed I must refresh before it expires while the enchanted Shield stays raised");

            player.addEffect(new MobEffectInstance(MobEffects.SPEED, 80, 1));
            PreservationEnchantment.tickPlayer(player);
            speed = player.getEffect(MobEffects.SPEED);
            helper.assertTrue(speed != null && speed.getAmplifier() == 1
                            && speed.getDuration() == 80,
                    "Preservation must not downgrade or shorten a stronger Speed effect");
        }

        player.stopUsingItem();
        player.removeEffect(MobEffects.SPEED);
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 15, 0));
        PreservationEnchantment.tickPlayer(player);
        MobEffectInstance afterShieldLowered = player.getEffect(MobEffects.SPEED);
        helper.assertTrue(afterShieldLowered != null && afterShieldLowered.getDuration() == 15,
                "Lowering the Shield must stop refreshing Preservation Speed");

        player.removeEffect(MobEffects.SPEED);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
        player.startUsingItem(net.minecraft.world.InteractionHand.OFF_HAND);
        PreservationEnchantment.tickPlayer(player);
        helper.assertTrue(player.getEffect(MobEffects.SPEED) == null,
                "An ordinary Shield without Preservation must not grant Speed");
        helper.succeed();
    }

    @GameTest
    public void preservationRefreshesSameLevelAndPreservesStrongerEffects(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack shield = new ItemStack(Items.SHIELD);
        addEnchantment(helper, shield, PRESERVATION, 1);

        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 20, 0));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 20, 0));
        PreservationEnchantment.applyForSuccessfulBlock(player, shield);
        helper.assertTrue(player.getEffect(MobEffects.RESISTANCE).getDuration() == 40
                        && player.getEffect(MobEffects.ABSORPTION).getDuration() == 40,
                "A same-level effect should refresh to two seconds");

        player.removeEffect(MobEffects.RESISTANCE);
        player.removeEffect(MobEffects.ABSORPTION);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 2));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 80, 1));
        PreservationEnchantment.applyForSuccessfulBlock(player, shield);
        MobEffectInstance strongerResistance = player.getEffect(MobEffects.RESISTANCE);
        MobEffectInstance strongerAbsorption = player.getEffect(MobEffects.ABSORPTION);
        helper.assertTrue(strongerResistance != null && strongerResistance.getAmplifier() == 2
                        && strongerResistance.getDuration() == 80,
                "Preservation must not downgrade or refresh stronger Resistance");
        helper.assertTrue(strongerAbsorption != null && strongerAbsorption.getAmplifier() == 1
                        && strongerAbsorption.getDuration() == 80,
                "Preservation must not downgrade or refresh stronger Absorption");

        player.removeEffect(MobEffects.RESISTANCE);
        player.removeEffect(MobEffects.ABSORPTION);
        player.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 80, 0));
        player.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 80, 0));
        PreservationEnchantment.applyForSuccessfulBlock(player, shield);
        MobEffectInstance longerResistance = player.getEffect(MobEffects.RESISTANCE);
        MobEffectInstance longerAbsorption = player.getEffect(MobEffects.ABSORPTION);
        helper.assertTrue(longerResistance != null && longerResistance.getAmplifier() == 0
                        && longerResistance.getDuration() == 80,
                "Preservation must not shorten a longer same-level Resistance effect");
        helper.assertTrue(longerAbsorption != null && longerAbsorption.getAmplifier() == 0
                        && longerAbsorption.getDuration() == 80,
                "Preservation must not shorten a longer same-level Absorption effect");
        helper.succeed();
    }

    @GameTest
    public void buildProfileEmbedsExpectedTailwindTraderChance(GameTestHelper helper) {
        float expected = ArcaneVaultBuildProfile.isTestProfile() ? 1.0F : 0.50F;
        helper.assertTrue(Math.abs(TailwindTraderTrades.getOfferChance() - expected) < 1.0E-6F,
                "Trader offer chance must match " + ArcaneVaultBuildProfile.name() + " profile");
        helper.succeed();
    }

    @GameTest
    public void buildProfileAndNaturalTradeTagsAreCorrect(GameTestHelper helper) {
        helper.assertTrue("release".equals(ArcaneVaultBuildProfile.name()) || "test-100".equals(ArcaneVaultBuildProfile.name()),
                "GameTest artifact must embed a supported build profile");
        float expectedOfferChance = ArcaneVaultBuildProfile.isTestProfile() ? 1.0F : 0.50F;
        helper.assertTrue(Math.abs(TailwindTraderTrades.getOfferChance() - expectedOfferChance) < 1.0E-6F,
                "Wandering Trader Tailwind offer chance must match the active build profile");
        helper.assertTrue(TailwindTraderTrades.getOfferPrice() == 24,
                "Wandering Trader Tailwind offer must cost 24 emeralds");
        helper.assertTrue(TailwindTraderTrades.getOfferStock() == 1,
                "Wandering Trader Tailwind offer must have one stock");

        var registry = helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        helper.assertTrue(registry.getOrThrow(QUARRY).is(PENCHANT_COMMON),
                "Quarry must use Penchant Common and remain an enchanting-table enchantment");
        helper.assertTrue(registry.getOrThrow(PRESERVATION).is(PENCHANT_COMMON)
                        && registry.getOrThrow(PRESERVATION).is(TagKey.create(
                        Registries.ENCHANTMENT, Identifier.fromNamespaceAndPath("minecraft", "in_enchanting_table"))),
                "Preservation must use Penchant Common and the direct enchanting-table pool, not the Uncommon book pool");
        helper.assertTrue(registry.getOrThrow(THERMAL_GLIDE).is(PENCHANT_UNIQUE),
                "Thermal Glide must remain in Penchant Unique structure loot");
        helper.assertTrue(registry.getOrThrow(TAILWIND).is(PENCHANT_UNIQUE),
                "Tailwind must remain in Penchant Unique structure loot");
        helper.assertTrue(registry.getOrThrow(enchantmentKey("arcanevault", "leyline")).is(PENCHANT_UNIQUE),
                "Leyline must remain in Penchant Unique structure loot");
        helper.assertTrue(registry.getOrThrow(QUARRY).is(EnchantmentTags.ON_RANDOM_LOOT),
                "Quarry must remain in vanilla random loot");
        helper.assertTrue(registry.getOrThrow(THERMAL_GLIDE).is(PENCHANT_ON_RANDOM_LOOT_BOOKS),
                "Thermal Glide must remain in Penchant random loot books");
        helper.assertTrue(registry.getOrThrow(TAILWIND).is(PENCHANT_ON_RANDOM_LOOT_BOOKS),
                "Tailwind must remain in Penchant random loot books");
        helper.assertTrue(registry.getOrThrow(enchantmentKey("arcanevault", "leyline")).is(PENCHANT_ON_RANDOM_LOOT_BOOKS),
                "Leyline must remain in Penchant random loot books");
        helper.succeed();
    }

    @GameTest
    public void chestLootTablesGenerateTailwindAndThermalBooksAtProfileRates(GameTestHelper helper) {
        var level = helper.getLevel();
        var enchantments = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
        Holder<Enchantment> tailwind = enchantments.getOrThrow(TAILWIND);
        Holder<Enchantment> thermal = enchantments.getOrThrow(THERMAL_GLIDE);
        Vec3 origin = Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 1, 1)));
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN, origin)
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);
        String[] trialTables = {"reward", "reward_unique", "reward_ominous"};
        int tailwindBooks = 0, thermalBooks = 0;
        for (String tableName : trialTables) {
            var key = ResourceKey.create(Registries.LOOT_TABLE,
                    Identifier.fromNamespaceAndPath("minecraft", "chests/trial_chambers/" + tableName));
            var table = level.getServer().reloadableRegistries().getLootTable(key);
            for (int seed = 0; seed < 400; seed++) {
                for (ItemStack stack : table.getRandomItems(params, RandomSource.create(seed))) {
                    if (stack.is(Items.ENCHANTED_BOOK)
                            && stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(tailwind) > 0) tailwindBooks++;
                }
            }
        }
        var netherKey = ResourceKey.create(Registries.LOOT_TABLE,
                Identifier.fromNamespaceAndPath("minecraft", "chests/nether_bridge"));
        var netherTable = level.getServer().reloadableRegistries().getLootTable(netherKey);
        for (int seed = 0; seed < 400; seed++) {
            for (ItemStack stack : netherTable.getRandomItems(params, RandomSource.create(seed))) {
                if (stack.is(Items.ENCHANTED_BOOK)
                        && stack.getOrDefault(DataComponents.STORED_ENCHANTMENTS, ItemEnchantments.EMPTY).getLevel(thermal) > 0) thermalBooks++;
            }
        }
        if (ArcaneVaultBuildProfile.isTestProfile()) {
            helper.assertTrue(tailwindBooks >= 1150,
                    "test-100 profile should guarantee Tailwind book drops across Trial Chambers reward tables; observed " + tailwindBooks + "/1200");
        } else {
            helper.assertTrue(tailwindBooks >= 520 && tailwindBooks <= 680,
                    "Release Trial Chambers reward tables should generate Tailwind near 50%; observed " + tailwindBooks + "/1200");
        }
        if (ArcaneVaultBuildProfile.isTestProfile()) {
            helper.assertTrue(thermalBooks >= 380,
                    "test-100 profile should guarantee Thermal Glide book drops in Nether Bridge loot; observed " + thermalBooks + "/400");
        } else {
            helper.assertTrue(thermalBooks >= 140 && thermalBooks <= 220,
                    "Release Nether Bridge loot should generate Thermal Glide near 45%; observed " + thermalBooks + "/400");
        }
        helper.succeed();
    }

    @GameTest
    public void newWanderingTraderCanReceiveTailwindOffer(GameTestHelper helper) {
        boolean foundOffer = false;
        BlockPos spawn = helper.absolutePos(new BlockPos(1, 1, 1));
        for (int attempt = 0; attempt < 160 && !foundOffer; attempt++) {
            @SuppressWarnings("unchecked")
            EntityType<? extends WanderingTrader> traderType =
                    (EntityType<? extends WanderingTrader>) (EntityType<?>)
                            helper.getLevel().registryAccess().lookupOrThrow(Registries.ENTITY_TYPE)
                                    .getOrThrow(ResourceKey.create(
                                            Registries.ENTITY_TYPE,
                                            Identifier.fromNamespaceAndPath("minecraft", "wandering_trader")))
                                    .value();
            WanderingTrader trader = new WanderingTrader(traderType, helper.getLevel());
            trader.setPos(spawn.getX() + 0.5D, spawn.getY(), spawn.getZ() + 0.5D);
            helper.getLevel().addFreshEntity(trader);
            foundOffer = !trader.getOffers().isEmpty();
            trader.discard();
        }
        helper.assertTrue(foundOffer,
                "Repeated newly spawned Wandering Traders should receive Tailwind at the active profile's offer chance");
        helper.succeed();
    }

    @GameTest
    public void customAnvilTierOneChargesThirtyLevelsAndConsumesOneCatalyst(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.giveExperienceLevels(30);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack catalyst = new ItemStack(Items.ECHO_SHARD, 2);
        CustomAnvilTransaction.markCatalyst(catalyst, CustomAnvilTransaction.Tier.TIER_1);

        helper.assertTrue(CustomAnvilTransaction.execute(
                        player, sword, catalyst, CustomAnvilTransaction.Tier.TIER_1),
                "Tier-1 transaction should accept exactly 30 XP levels");
        helper.assertTrue(player.experienceLevel == 0,
                "Tier-1 must deduct exactly 30 XP levels");
        helper.assertTrue(catalyst.getCount() == 1,
                "Tier-1 must consume exactly one Custom Catalyst");
        helper.assertTrue(CustomAnvilTransaction.isBoundItem(sword),
                "Tier-1 must assign the Bound Item State");
        helper.succeed();
    }

    @GameTest
    public void customAnvilTierTwoChargesThirtyFiveLevelsAndConsumesOneCatalyst(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.giveExperienceLevels(65);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack tierOneCatalyst = new ItemStack(Items.ECHO_SHARD);
        CustomAnvilTransaction.markCatalyst(tierOneCatalyst, CustomAnvilTransaction.Tier.TIER_1);
        helper.assertTrue(CustomAnvilTransaction.execute(
                        player, sword, tierOneCatalyst, CustomAnvilTransaction.Tier.TIER_1),
                "Tier-1 setup transaction must succeed");

        ItemStack finalCatalyst = new ItemStack(Items.ENCHANTED_BOOK, 2);
        CustomAnvilTransaction.markCatalyst(finalCatalyst, CustomAnvilTransaction.Tier.TIER_2);
        helper.assertTrue(CustomAnvilTransaction.execute(
                        player, sword, finalCatalyst, CustomAnvilTransaction.Tier.TIER_2),
                "Tier-2 transaction should accept exactly 35 XP levels");
        helper.assertTrue(player.experienceLevel == 0,
                "Tier-1 plus Tier-2 must deduct exactly 65 XP levels total");
        helper.assertTrue(finalCatalyst.getCount() == 1,
                "Tier-2 must consume exactly one Custom Catalyst");
        helper.assertTrue(CustomAnvilTransaction.isFinalized(sword),
                "Tier-2 must transition the Bound Item State to finalized");
        helper.succeed();
    }

    @GameTest
    public void customAnvilRejectsUnmarkedCatalystWithoutChangingInputs(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.giveExperienceLevels(40);

        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack ordinaryEchoShard = new ItemStack(Items.ECHO_SHARD, 2);
        int initialLevel = player.experienceLevel;
        int initialCount = ordinaryEchoShard.getCount();

        helper.assertTrue(!CustomAnvilTransaction.execute(
                        player, sword, ordinaryEchoShard, CustomAnvilTransaction.Tier.TIER_1),
                "An ordinary Echo Shard without the ArcaneVault marker must be rejected");
        helper.assertTrue(player.experienceLevel == initialLevel,
                "Rejected transaction must not charge XP");
        helper.assertTrue(ordinaryEchoShard.getCount() == initialCount,
                "Rejected transaction must not consume the catalyst");
        helper.assertTrue(!CustomAnvilTransaction.isBoundItem(sword),
                "Rejected transaction must not change the target item");
        helper.succeed();
    }

    @GameTest
    public void customAnvilEnforcesThirtyAndThirtyFiveLevelBoundaries(GameTestHelper helper) {
        ServerPlayer tierOnePlayer = helper.makeMockServerPlayerInLevel();
        tierOnePlayer.setGameMode(GameType.SURVIVAL);
        tierOnePlayer.giveExperienceLevels(29);
        ItemStack tierOneSword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack tierOneCatalyst = new ItemStack(Items.ECHO_SHARD);
        CustomAnvilTransaction.markCatalyst(tierOneCatalyst, CustomAnvilTransaction.Tier.TIER_1);

        helper.assertTrue(!CustomAnvilTransaction.execute(
                        tierOnePlayer, tierOneSword, tierOneCatalyst, CustomAnvilTransaction.Tier.TIER_1),
                "Tier-1 must reject a player with 29 levels");
        helper.assertTrue(tierOnePlayer.experienceLevel == 29 && tierOneCatalyst.getCount() == 1,
                "Tier-1 rejection at 29 levels must preserve XP and catalyst");

        ServerPlayer tierTwoPlayer = helper.makeMockServerPlayerInLevel();
        tierTwoPlayer.setGameMode(GameType.SURVIVAL);
        tierTwoPlayer.giveExperienceLevels(30);
        ItemStack tierTwoSword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack firstCatalyst = new ItemStack(Items.ECHO_SHARD);
        CustomAnvilTransaction.markCatalyst(firstCatalyst, CustomAnvilTransaction.Tier.TIER_1);
        helper.assertTrue(CustomAnvilTransaction.execute(
                        tierTwoPlayer, tierTwoSword, firstCatalyst, CustomAnvilTransaction.Tier.TIER_1),
                "Tier-1 setup must succeed at 30 levels");
        tierTwoPlayer.giveExperienceLevels(34);

        ItemStack tierTwoCatalyst = new ItemStack(Items.ENCHANTED_BOOK);
        CustomAnvilTransaction.markCatalyst(tierTwoCatalyst, CustomAnvilTransaction.Tier.TIER_2);
        helper.assertTrue(!CustomAnvilTransaction.execute(
                        tierTwoPlayer, tierTwoSword, tierTwoCatalyst, CustomAnvilTransaction.Tier.TIER_2),
                "Tier-2 must reject a player with 34 levels");
        helper.assertTrue(tierTwoPlayer.experienceLevel == 34 && tierTwoCatalyst.getCount() == 1,
                "Tier-2 rejection at 34 levels must preserve XP and catalyst");
        helper.succeed();
    }

    @GameTest
    public void leylineCapacityScalesAndKeepsXpRemainder(GameTestHelper helper) {
        helper.assertTrue(LeylineEnchantment.capacityForCount(0) == 0,
                "No eligible Leyline stacks must disable capacity");
        helper.assertTrue(LeylineEnchantment.capacityForCount(1) == 2_000,
                "One eligible Leyline stack must provide 2,000 capacity");
        helper.assertTrue(LeylineEnchantment.capacityForCount(2) == 4_000,
                "Two eligible Leyline stacks must provide 4,000 capacity");
        helper.assertTrue(LeylineEnchantment.capacityForCount(3) == 8_000,
                "Three eligible Leyline stacks must provide 8,000 capacity");
        helper.assertTrue(LeylineEnchantment.capacityForCount(4) == 16_000,
                "Four eligible Leyline stacks must provide 16,000 capacity");
        helper.assertTrue(LeylineEnchantment.capacityForCount(5) == 32_000
                        && LeylineEnchantment.capacityForCount(20) == 32_000,
                "Capacity must stop doubling after five counted stacks");

        java.util.UUID playerId = java.util.UUID.randomUUID();
        LeylineSavedData data = new LeylineSavedData();
        data.recordExperience(playerId, 10, 2_000);
        helper.assertTrue(data.getBalance(playerId).bank() == 0
                        && data.getBalance(playerId).remainder() == 10,
                "Sub-15 player XP must remain as conversion remainder");

        data.recordExperience(playerId, 5, 2_000);
        helper.assertTrue(data.getBalance(playerId).bank() == 1
                        && data.getBalance(playerId).remainder() == 0,
                "Fifteen player XP must convert to exactly one Leyline XP");

        java.util.UUID overflowPlayer = java.util.UUID.randomUUID();
        data.recordExperience(overflowPlayer, 29_995, 2_000);
        helper.assertTrue(data.getBalance(overflowPlayer).bank() == 1_999
                        && data.getBalance(overflowPlayer).remainder() == 10,
                "The pre-overflow fixture must preserve 1,999 bank XP and 10 remainder");
        data.recordExperience(overflowPlayer, 20, 2_000);
        helper.assertTrue(data.getBalance(overflowPlayer).bank() == 2_000
                        && data.getBalance(overflowPlayer).remainder() == 0,
                "XP left in the same event after the bank fills must be discarded");
        data.recordExperience(overflowPlayer, 100, 2_000);
        helper.assertTrue(data.getBalance(overflowPlayer).bank() == 2_000
                        && data.getBalance(overflowPlayer).remainder() == 0,
                "A new XP event while already full must not change the bank");

        helper.succeed();
    }

    @GameTest
    public void leylineXpAwardContextDeduplicatesMendingRemainderAfterMultiplier(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        LeylineItemFlexData.get(player.level().getServer());

        ItemStack leylineArmor = new ItemStack(Items.IRON_CHESTPLATE);
        addEnchantment(helper, leylineArmor, enchantmentKey("arcanevault", "leyline"), 1);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, leylineArmor);

        LeylineSavedData bank = LeylineSavedData.get(player.level().getServer());

        // Orb 1: 10 XP is recorded before Mending. Its 6 XP remainder is
        // transformed to 12 before giveExperiencePoints; it must not be counted again.
        LeylineXpAccounting.onExperienceOrbPickup(player, 10);
        LeylineXpAccounting.captureOrbRemainder(player, 6);
        int transformedRemainder = LeylineXpAccounting.processPlayerExperienceAward(player, 12);
        helper.assertTrue(transformedRemainder == 12,
                "The accounting hook must preserve the already-transformed Player award");
        helper.assertTrue(bank.getBalance(player.getUUID()).bank() == 0
                        && bank.getBalance(player.getUUID()).remainder() == 10,
                "A transformed orb remainder must not be counted a second time by Leyline");
        LeylineXpAccounting.clearOrbPickup(player);

        // Orb 2: no Mending allocation. The full orb is both the Leyline input
        // and the vanilla player remainder, but it is still one Leyline award.
        LeylineXpAccounting.onExperienceOrbPickup(player, 10);
        LeylineXpAccounting.captureOrbRemainder(player, 10);
        LeylineXpAccounting.processPlayerExperienceAward(player, 20);
        helper.assertTrue(bank.getBalance(player.getUUID()).bank() == 1
                        && bank.getBalance(player.getUUID()).remainder() == 5,
                "An orb with no Mending repair must still be counted only once by Leyline");
        LeylineXpAccounting.clearOrbPickup(player);

        // Orb 3: Mending consumes all XP. No player-award hook is expected,
        // but the orb context must still be cleared on pickup completion.
        LeylineXpAccounting.onExperienceOrbPickup(player, 10);
        LeylineXpAccounting.captureOrbRemainder(player, 0);
        LeylineXpAccounting.clearOrbPickup(player);

        // A subsequent non-orb direct award must not be mistaken for a stale
        // remainder from the previous orb.
        int directAward = LeylineXpAccounting.processPlayerExperienceAward(player, 10);
        helper.assertTrue(directAward == 10
                        && bank.getBalance(player.getUUID()).bank() == 2
                        && bank.getBalance(player.getUUID()).remainder() == 10,
                "A direct XP award after an all-Mending orb must be counted as a new award");
        helper.succeed();
    }

    @GameTest
    public void leylineXpAwardContextsRemainIsolatedBetweenPlayers(GameTestHelper helper) {
        ServerPlayer firstPlayer = helper.makeMockServerPlayerInLevel();
        ServerPlayer secondPlayer = helper.makeMockServerPlayerInLevel();
        LeylineItemFlexData.get(firstPlayer.level().getServer());

        ItemStack firstLeylineItem = new ItemStack(Items.IRON_CHESTPLATE);
        addEnchantment(helper, firstLeylineItem, enchantmentKey("arcanevault", "leyline"), 1);
        firstPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, firstLeylineItem);

        ItemStack secondLeylineItem = new ItemStack(Items.IRON_CHESTPLATE);
        addEnchantment(helper, secondLeylineItem, enchantmentKey("arcanevault", "leyline"), 1);
        secondPlayer.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, secondLeylineItem);

        LeylineSavedData bank = LeylineSavedData.get(firstPlayer.level().getServer());

        // Interleave two active contexts on the same server thread.
        LeylineXpAccounting.onExperienceOrbPickup(firstPlayer, 10);
        LeylineXpAccounting.captureOrbRemainder(firstPlayer, 6);
        LeylineXpAccounting.onExperienceOrbPickup(secondPlayer, 5);
        LeylineXpAccounting.captureOrbRemainder(secondPlayer, 3);

        LeylineXpAccounting.processPlayerExperienceAward(secondPlayer, 6);
        LeylineXpAccounting.clearOrbPickup(secondPlayer);
        LeylineXpAccounting.processPlayerExperienceAward(firstPlayer, 12);
        LeylineXpAccounting.clearOrbPickup(firstPlayer);

        helper.assertTrue(bank.getBalance(firstPlayer.getUUID()).bank() == 0
                        && bank.getBalance(firstPlayer.getUUID()).remainder() == 10,
                "The first player's transformed orb remainder must stay isolated");
        helper.assertTrue(bank.getBalance(secondPlayer.getUUID()).bank() == 0
                        && bank.getBalance(secondPlayer.getUUID()).remainder() == 5,
                "The second player's orb must not consume or merge the first player's context");
        helper.succeed();
    }

    @GameTest
    public void leylineDefaultItemTagContainsBootstrapEquipmentAndUtilityItems(GameTestHelper helper) {
        helper.assertTrue(new ItemStack(Items.IRON_CHESTPLATE).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "The default Leyline set must include durable armor equipment");
        helper.assertTrue(new ItemStack(Items.ELYTRA).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support Elytra");
        helper.assertTrue(new ItemStack(Items.DIAMOND_PICKAXE).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support pickaxes");
        helper.assertTrue(new ItemStack(Items.DIAMOND_AXE).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support axes");
        helper.assertTrue(new ItemStack(Items.DIAMOND_SWORD).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support swords");
        helper.assertTrue(new ItemStack(Items.IRON_SHOVEL).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support shovels");
        helper.assertTrue(new ItemStack(Items.IRON_HOE).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support hoes");
        helper.assertTrue(new ItemStack(Items.SHEARS).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support shears");
        helper.assertTrue(new ItemStack(Items.FISHING_ROD).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support fishing rods");
        helper.assertTrue(new ItemStack(Items.FLINT_AND_STEEL).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support flint and steel");
        helper.assertTrue(new ItemStack(Items.CARROT_ON_A_STICK).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support carrot on a stick");
        helper.assertTrue(new ItemStack(Items.WARPED_FUNGUS_ON_A_STICK).is(LeylineEnchantment.SUPPORTED_ITEMS),
                "Leyline must support warped fungus on a stick");
        helper.succeed();
    }

    @GameTest
    public void leylineFlexOverridesArePersistedAndUsedForEnchantmentEligibility(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        var server = player.level().getServer();
        LeylineItemFlexData flexData = LeylineItemFlexData.get(server);
        ItemStack item = new ItemStack(Items.CARROT_ON_A_STICK);
        var leyline = server.registryAccess().lookupOrThrow(Registries.ENCHANTMENT)
                .getOrThrow(enchantmentKey("arcanevault", "leyline")).value();

        helper.assertTrue(leyline.isSupportedItem(item),
                "A baseline supported item must pass Leyline's supported-item check");
        helper.assertTrue(flexData.removeItem(item, server),
                "The server must be able to disable a baseline supported item");
        helper.assertTrue(!leyline.isSupportedItem(item),
                "A removed item must fail Leyline's supported-item check");
        helper.assertTrue(flexData.addItem(item, server),
                "The server must be able to re-enable an eligible vanilla utility item");
        helper.assertTrue(leyline.isSupportedItem(item),
                "An added baseline item must pass Leyline's supported-item check again");

        ItemStack bow = new ItemStack(Items.BOW);
        helper.assertTrue(bow.is(LeylineEnchantment.SUPPORTED_ITEMS)
                        && leyline.isSupportedItem(bow),
                "Bows must be included by the vanilla durability tag without manual registration");
        helper.assertTrue(LeylineItemFlexData.isSafeAddableItem(bow),
                "Any damageable non-block item must pass the flexible registration rule");
        helper.assertTrue(flexData.removeItem(bow, server),
                "The server must be able to disable any durability item, including bows");
        helper.assertTrue(!leyline.isSupportedItem(bow),
                "A removed durability item must fail Leyline's supported-item check");
        helper.assertTrue(flexData.addItem(bow, server),
                "The server must be able to re-enable a removed durability item");
        helper.assertTrue(leyline.isSupportedItem(bow),
                "A re-enabled bow must become Leyline-compatible again");

        helper.assertTrue(!LeylineItemFlexData.isSafeAddableItem(new ItemStack(Items.STONE)),
                "Block items must be rejected by the flex registration rule");
        helper.assertTrue(!LeylineItemFlexData.isSafeAddableItem(new ItemStack(Items.APPLE)),
                "Items without durability must be rejected by the flex registration rule");
        helper.succeed();
    }

    @GameTest
    public void alveusSingleTapRepairsSupportedArmorFromLeylineBank(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);

        ItemStack armor = new ItemStack(Items.IRON_CHESTPLATE);
        addEnchantment(helper, armor, enchantmentKey("arcanevault", "leyline"), 1);
        armor.setDamageValue(100);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, armor);

        BlockPos anvil = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlock(anvil, Blocks.ANVIL.defaultBlockState(), 3);

        LeylineSavedData bank = LeylineSavedData.get(player.level().getServer());
        bank.recordExperience(player.getUUID(), 15, 2_000);
        helper.assertTrue(bank.getBalance(player.getUUID()).bank() == 1,
                "The repair fixture must begin with one XP Leyline");

        helper.assertTrue(AlveusRepairService.repairOneUnit(player, anvil, false),
                "A supported damaged armor item with Leyline must repair without Unbreaking");
        helper.assertTrue(armor.getDamageValue() == 68,
                "One Leyline XP with one counted stack must restore up to 32 durability");
        helper.assertTrue(bank.getBalance(player.getUUID()).bank() == 0,
                "A successful single repair unit must consume exactly one XP Leyline");
        helper.succeed();
    }

    @GameTest
    public void alveusTapAndChannelingUseDistinctInputStates(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        LeylineItemFlexData.get(player.level().getServer());

        ItemStack target = new ItemStack(Items.IRON_CHESTPLATE);
        addEnchantment(helper, target, enchantmentKey("arcanevault", "leyline"), 1);
        target.setDamageValue(80);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, target);

        net.minecraft.server.level.ServerLevel level =
                (net.minecraft.server.level.ServerLevel) player.level();
        Vec3 eye = player.getEyePosition();
        BlockPos anvil = BlockPos.containing(eye.x, eye.y, eye.z);
        level.setBlock(anvil, Blocks.ANVIL.defaultBlockState(), 3);

        var server = player.level().getServer();
        var wellspring = server.getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/passive/resource/wellspring_1"));
        var alveus = server.getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/alveus"));
        helper.assertTrue(wellspring != null && alveus != null,
                "Wellspring I and Alveus advancements must be registered");
        player.getAdvancements().award(wellspring, "unlock");
        player.getAdvancements().award(alveus, "unlock");

        LeylineSavedData bank = LeylineSavedData.get(server);
        bank.recordExperience(player.getUUID(), 30, 2_000);
        player.setShiftKeyDown(true);

        // A tap executes one repair immediately but does not enable repeating.
        AlveusRepairService.begin(player, anvil);
        helper.assertTrue(target.getDamageValue() == 48,
                "A tap must perform exactly one 32-durability repair pulse");
        helper.assertTrue(bank.getBalance(player.getUUID()).bank() == 1,
                "A tap must consume exactly one Leyline Bank XP");
        helper.assertTrue(AlveusRepairService.hasActiveSession(player)
                        && !AlveusRepairService.isChanneling(player),
                "A tap must not start Channeling without a confirmed continuous hold");

        // The client sends held-state only after the 0.5-second threshold.
        AlveusRepairService.handleInputState(player, false);
        helper.assertTrue(AlveusRepairService.isChanneling(player),
                "Channeling may start only after the client confirms the hold threshold");

        player.setShiftKeyDown(false);
        helper.assertTrue(!AlveusRepairService.isChannelingSessionValid(
                        player, level, anvil, target),
                "Channeling must become invalid as soon as Shift is released");

        // A release packet must immediately destroy the active session.
        AlveusRepairService.handleInputState(player, true);
        helper.assertTrue(!AlveusRepairService.hasActiveSession(player),
                "Releasing Right Click must stop Channeling and clear the session");
        helper.succeed();
    }

    @GameTest
    public void alveusRepairCandidateRequiresOnlySupportedItemAndLeyline(GameTestHelper helper) {
        ItemStack armorWithoutUnbreaking = new ItemStack(Items.IRON_CHESTPLATE);
        addEnchantment(helper, armorWithoutUnbreaking,
                enchantmentKey("arcanevault", "leyline"), 1);
        helper.assertTrue(AlveusRepairService.isCandidate(armorWithoutUnbreaking),
                "A supported item with Leyline must be a repair candidate without Unbreaking");

        ItemStack armorWithRequirements = new ItemStack(Items.IRON_CHESTPLATE);
        addEnchantment(helper, armorWithRequirements,
                enchantmentKey("arcanevault", "leyline"), 1);
        addEnchantment(helper, armorWithRequirements,
                enchantmentKey("minecraft", "unbreaking"), 1);
        helper.assertTrue(AlveusRepairService.isCandidate(armorWithRequirements),
                "Supported armor with Leyline remains a repair candidate when Unbreaking is also present");
        helper.succeed();
    }

    @GameTest
    public void oathboundQuestProgressIsStoredPerSwordUuidAndClamped(GameTestHelper helper) {
        OathboundSavedData data = new OathboundSavedData();
        java.util.UUID first = java.util.UUID.randomUUID(), second = java.util.UUID.randomUUID();
        data.registerWeapon(first, "sword", 1L); data.registerWeapon(second, "sword", 1L);
        data.addQuestProgress(first, OathboundSavedData.Quest.SLAYER, 750);
        data.addQuestProgress(second, OathboundSavedData.Quest.SLAYER, 7);
        helper.assertTrue(data.getQuestProgress(first).slayersDuty() == 500, "Slayer's Duty caps at 500");
        helper.assertTrue(data.getQuestProgress(second).slayersDuty() == 7, "Sword UUIDs keep independent progress");
        helper.succeed();
    }

    @GameTest
    public void oathboundQuestCodecPersistsProgressCureContextsAndRaidKeys(GameTestHelper helper) {
        OathboundSavedData data = new OathboundSavedData();
        java.util.UUID swordId = java.util.UUID.randomUUID(), zombieId = java.util.UUID.randomUUID();
        java.util.UUID ownerId = java.util.UUID.randomUUID();
        data.registerWeapon(swordId, OathboundSavedData.WeaponCategory.SWORD, ownerId, 10L);
        data.addQuestProgress(swordId, OathboundSavedData.Quest.DEFENDER, 3);
        data.recordCureStart(zombieId, ownerId, swordId, "minecraft:overworld", 123L);
        helper.assertTrue(data.claimRaidVictory("minecraft:overworld", 19), "First Raid claim is accepted");
        var encoded = OathboundSavedData.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, data).result().orElseThrow();
        OathboundSavedData restored = OathboundSavedData.CODEC.parse(net.minecraft.nbt.NbtOps.INSTANCE, encoded).result().orElseThrow();
        helper.assertTrue(restored.getQuestProgress(swordId).defenderOfTheRealm() == 3, "Quest counters survive serialization");
        helper.assertTrue(restored.isWeaponOwnedBy(ownerId, OathboundSavedData.WeaponCategory.SWORD, swordId),
                "Player/category forge ownership survives SavedData serialization.");
        helper.assertTrue(restored.getCureContext(zombieId) != null, "Cure context survives serialization and restart");
        helper.assertTrue(!restored.claimRaidVictory("minecraft:overworld", 19), "Raid idempotency survives reload");
        helper.succeed();
    }

    @GameTest
    public void oathboundSlayerAndGuardianClassifyIllagersWithoutWitchOrRavager(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack sword = createRegisteredOathboundSword(player);
        OathboundQuestService.recordHostileKill(player, new net.minecraft.world.entity.monster.illager.Pillager(EntityTypes.PILLAGER, player.level()), true);
        OathboundQuestService.recordHostileKill(player, new net.minecraft.world.entity.monster.Witch(EntityTypes.WITCH, player.level()), true);
        OathboundQuestService.recordHostileKill(player, new net.minecraft.world.entity.monster.Ravager(EntityTypes.RAVAGER, player.level()), true);
        OathboundQuestService.recordHostileKill(player, new net.minecraft.world.entity.monster.illager.Illusioner(EntityTypes.ILLUSIONER, player.level()), true);
        var p = OathboundSavedData.get(player.level().getServer()).getQuestProgress(OathboundService.getWeaponUuid(sword));
        helper.assertTrue(p.slayersDuty() == 4, "All four entities count as hostile melee kills");
        helper.assertTrue(p.guardianOfTheVillage() == 2, "AbstractIllager including Illusioner counts; Witch and Ravager do not");
        helper.succeed();
    }

    @GameTest
    public void oathboundSlayerRequiresDirectMeleeAndRegisteredMainhandSword(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack sword = createRegisteredOathboundSword(player);
        var pillager = new net.minecraft.world.entity.monster.illager.Pillager(EntityTypes.PILLAGER, player.level());
        OathboundQuestService.recordHostileKill(player, pillager, false);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        OathboundQuestService.recordHostileKill(player, pillager, true);
        var data = OathboundSavedData.get(player.level().getServer());
        helper.assertTrue(data.getQuestProgress(OathboundService.getWeaponUuid(sword)).slayersDuty() == 0, "Projectile and non-Oathbound kills do not count");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
        OathboundQuestService.recordHostileKill(player, pillager, true);
        helper.assertTrue(data.getQuestProgress(OathboundService.getWeaponUuid(sword)).slayersDuty() == 1, "Direct melee with the registered Sword counts");
        helper.succeed();
    }

    @GameTest
    public void oathboundShieldQuestRequiresPreservationThreeOffhandAndOathboundMainhand(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack sword = createRegisteredOathboundSword(player), shield = new ItemStack(Items.SHIELD);
        addEnchantment(helper, shield, PRESERVATION, 2);
        player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, shield);
        OathboundQuestService.onSuccessfulShieldBlock(player);
        java.util.UUID id = OathboundService.getWeaponUuid(sword);
        var data = OathboundSavedData.get(player.level().getServer());
        helper.assertTrue(data.getQuestProgress(id).shieldOfTheRealm() == 0, "Preservation II is insufficient");
        addEnchantment(helper, shield, PRESERVATION, 3);
        OathboundQuestService.onSuccessfulShieldBlock(player);
        helper.assertTrue(data.getQuestProgress(id).shieldOfTheRealm() == 1, "Preservation III offhand with Oathbound mainhand counts");
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.NETHERITE_SWORD));
        OathboundQuestService.onSuccessfulShieldBlock(player);
        helper.assertTrue(data.getQuestProgress(id).shieldOfTheRealm() == 1, "A non-Oathbound mainhand cannot advance the quest");
        helper.succeed();
    }

    @GameTest
    public void oathboundRaidVictoryCreditsEligiblePlayersOncePerDimensionAndRaidId(GameTestHelper helper) {
        ServerPlayer first = helper.makeMockServerPlayerInLevel(), second = helper.makeMockServerPlayerInLevel();
        ItemStack firstSword = createRegisteredOathboundSword(first), secondSword = createRegisteredOathboundSword(second);
        var server = helper.getLevel().getServer();
        OathboundQuestService.creditRaidVictory(server, "minecraft:overworld", 27, List.of(first, second));
        var data = OathboundSavedData.get(server);
        java.util.UUID firstId = OathboundService.getWeaponUuid(firstSword), secondId = OathboundService.getWeaponUuid(secondSword);
        helper.assertTrue(data.getQuestProgress(firstId).defenderOfTheRealm() == 1 && data.getQuestProgress(secondId).defenderOfTheRealm() == 1, "All eligible multiplayer players receive credit");
        OathboundQuestService.creditRaidVictory(server, "minecraft:overworld", 27, List.of(first, second));
        helper.assertTrue(data.getQuestProgress(firstId).defenderOfTheRealm() == 1 && data.getQuestProgress(secondId).defenderOfTheRealm() == 1, "Same dimension + Raid ID cannot double-credit");
        OathboundQuestService.creditRaidVictory(server, "minecraft:the_nether", 27, List.of(first, second));
        helper.assertTrue(data.getQuestProgress(firstId).defenderOfTheRealm() == 2 && data.getQuestProgress(secondId).defenderOfTheRealm() == 2, "Same Raid ID in another dimension is distinct");
        helper.succeed();
    }

    @GameTest
    public void oathboundCureCreditCompletesForOfflineInitiatorAndOnlyOnce(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        java.util.UUID swordId = java.util.UUID.randomUUID(), zombieId = java.util.UUID.randomUUID();
        java.util.UUID offlineOwner = java.util.UUID.randomUUID();
        var data = OathboundSavedData.get(player.level().getServer());
        helper.assertTrue(data.registerWeapon(swordId, OathboundSavedData.WeaponCategory.SWORD,
                        offlineOwner, 100L), "The offline initiator's Sword UUID must be registered to that owner.");
        data.recordCureStart(zombieId, offlineOwner, swordId, "minecraft:overworld", 100L);
        OathboundQuestService.completeCure(player.level().getServer(), zombieId);
        helper.assertTrue(data.getQuestProgress(swordId).aCureForThePlague() == 1, "Cure credits Sword UUID even if initiator is offline");
        OathboundQuestService.completeCure(player.level().getServer(), zombieId);
        helper.assertTrue(data.getQuestProgress(swordId).aCureForThePlague() == 1, "A cure context is consumed once");
        helper.succeed();
    }

    @GameTest
    public void oathboundCureStartRequiresRegisteredSwordInMainhand(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack sword = createRegisteredOathboundSword(player);
        var zombie = new net.minecraft.world.entity.monster.zombie.ZombieVillager(EntityTypes.ZOMBIE_VILLAGER, player.level());
        OathboundQuestService.recordCureStart(zombie, player);
        var data = OathboundSavedData.get(player.level().getServer());
        helper.assertTrue(data.getCureContext(zombie.getUUID()) != null, "Cure start captures the bound Sword UUID");
        var invalidZombie = new net.minecraft.world.entity.monster.zombie.ZombieVillager(EntityTypes.ZOMBIE_VILLAGER, player.level());
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.DIAMOND_SWORD));
        OathboundQuestService.recordCureStart(invalidZombie, player);
        helper.assertTrue(data.getCureContext(invalidZombie.getUUID()) == null, "Non-Oathbound mainhand cannot create cure context");
        helper.succeed();
    }

    @GameTest
    public void oathboundStageThreeGateRequiresAllFiveQuestsOnSameOwnedSword(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ServerPlayer secondPlayer = helper.makeMockServerPlayerInLevel();
        ItemStack firstSword = createRegisteredOathboundSword(player);
        ItemStack secondSword = createRegisteredOathboundSword(secondPlayer);
        player.getInventory().setItem(0, firstSword.copy());
        java.util.UUID firstId = OathboundService.getWeaponUuid(firstSword), secondId = OathboundService.getWeaponUuid(secondSword);
        var data = OathboundSavedData.get(player.level().getServer());
        data.addQuestProgress(firstId, OathboundSavedData.Quest.DEFENDER, 5);
        data.addQuestProgress(firstId, OathboundSavedData.Quest.SLAYER, 500);
        data.addQuestProgress(firstId, OathboundSavedData.Quest.SHIELD, 100);
        data.addQuestProgress(firstId, OathboundSavedData.Quest.GUARDIAN, 100);
        data.addQuestProgress(firstId, OathboundSavedData.Quest.CURE, 49);
        data.addQuestProgress(secondId, OathboundSavedData.Quest.CURE, 1);
        helper.assertTrue(!OathboundQuestService.canUnlockStage3(player, firstSword), "Progress never merges across Sword UUIDs");
        data.addQuestProgress(firstId, OathboundSavedData.Quest.CURE, 1);
        helper.assertTrue(OathboundQuestService.canUnlockStage3(player, firstSword), "One owned Sword with all five quests satisfies the gate");
        player.getInventory().setItem(0, ItemStack.EMPTY);
        helper.assertTrue(!OathboundQuestService.canUnlockStage3(player, firstSword), "The associated Sword must still be owned");
        helper.succeed();
    }

    @GameTest
    public void talentTreeAdvancementsAreRegisteredByMinecraftLoader(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        List<String> advancementPaths = List.of(
                "root",
                "passive",
                "skill",
                "ability",
                "passive/offensive",
                "passive/defensive",
                "passive/mobility",
                "passive/support",
                "passive/utility",
                "passive/exploration",
                "passive/resource",
                "passive/resource/wellspring_1",
                "passive/resource/wellspring_2",
                "passive/resource/wellspring_3",
                "skill/offensive",
                "skill/defensive",
                "skill/mobility",
                "skill/support",
                "skill/utility",
                "skill/utility/alveus",
                "skill/exploration",
                "skill/resource",
                "ability/offensive",
                "ability/defensive",
                "ability/mobility",
                "ability/support",
                "ability/utility",
                "ability/exploration",
                "ability/resource"
        );

        Identifier rootId = Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/root");
        helper.assertTrue(server.getAdvancements().get(rootId) != null,
                "Minecraft 26.3 must load the ArcaneVault built-in Talent Tree datapack and register its root advancement");

        for (String path : advancementPaths) {
            Identifier id = Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/" + path);
            helper.assertTrue(server.getAdvancements().get(id) != null,
                    "Minecraft 26.3 must register advancement " + id);
        }
        for (String path : List.of("a_remnant_of_an_oath", "the_first_vow", "defender_of_the_realm", "slayers_duty", "shield_of_the_realm", "guardian_of_the_village", "a_cure_for_the_plague")) {
            Identifier id = Identifier.fromNamespaceAndPath("arcanevault", path);
            helper.assertTrue(server.getAdvancements().get(id) != null,
                    "Minecraft 26.3 must register Oathbound Stage 1 advancement " + id);
        }
        helper.succeed();
    }

    @GameTest
    public void heirloomRecipeProducesArcaneVaultHeirloom(GameTestHelper helper) {
        List<ItemStack> grid = List.of(
                new ItemStack(Items.GOLD_INGOT), new ItemStack(Items.TOTEM_OF_UNDYING), new ItemStack(Items.GOLD_INGOT),
                new ItemStack(Items.SHIELD), DamagedHeirloomItem.createStack(), new ItemStack(Items.SHIELD),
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
            helper.assertTrue(result.is(OathkeepersHeirloomItem.INSTANCE), "The Heirloom recipe must output arcanevault:oathkeepers_heirloom.");
            List<String> expectedLore = List.of(
                    "A relic restored from a Damaged Heirloom.",
                    "Its maker's vow is waiting to be awakened.",
                    "Place it in an Anvil's additional slot for First Forging.");
            List<String> recipeLore = result.get(DataComponents.LORE).lines().stream()
                    .map(line -> line.getString()).toList();
            List<String> serviceLore = OathboundService.createHeirloom().get(DataComponents.LORE).lines().stream()
                    .map(line -> line.getString()).toList();
            helper.assertTrue(recipeLore.equals(expectedLore) && serviceLore.equals(expectedLore),
                    "Crafting recipe and service-created Heirloom must share the three exact official lore lines");
        }
        helper.succeed();
    }

    @GameTest
    public void ordinaryEchoShardCannotForgeOathboundSword(GameTestHelper helper) {
        ItemStack ordinaryShard = new ItemStack(Items.ECHO_SHARD);
        helper.assertTrue(!OathboundService.isMarkedHeirloom(ordinaryShard),
                "An ordinary Echo Shard must not satisfy the Heirloom marker check");
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.giveExperienceLevels(200);
        helper.assertTrue(!OathboundService.canTakeFirstForging(
                        player, new ItemStack(Items.DIAMOND_SWORD), ordinaryShard),
                "An ordinary Echo Shard must not satisfy the First Forging input validation");
        helper.assertTrue(OathboundService.canTakeFirstForging(
                        player, new ItemStack(Items.DIAMOND_SWORD), OathboundService.createHeirloom()),
                "Only the marked Heirloom may satisfy the First Forging input validation");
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
    public void anvilAdditionalSlotSupportsNormalClickPlacementAndExtraction(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlock(pos, Blocks.ANVIL.defaultBlockState(), 3);

        AnvilMenu menu = new AnvilMenu(3, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), pos));
        player.containerMenu = menu;

        menu.getSlot(3).set(new ItemStack(Items.DIAMOND_SWORD));
        menu.clicked(3, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().is(Items.DIAMOND_SWORD),
                "Normal pickup must take the target sword from the player inventory");
        menu.clicked(0, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty()
                        && menu.getSlot(0).getItem().is(Items.DIAMOND_SWORD),
                "Normal click must place the target sword in the first Anvil input");

        menu.getSlot(4).set(OathboundService.createHeirloom());
        menu.clicked(4, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        helper.assertTrue(OathboundService.isMarkedHeirloom(menu.getCarried()),
                "Normal pickup must preserve the Heirloom marker");
        menu.clicked(1, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getCarried().isEmpty()
                        && menu.getSlot(0).getItem().is(Items.DIAMOND_SWORD)
                        && OathboundService.isMarkedHeirloom(menu.getSlot(1).getItem()),
                "Clicking the additional input must fill slot 1 without overwriting slot 0");

        menu.clicked(1, 0, net.minecraft.world.inventory.ContainerInput.PICKUP, player);
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty()
                        && OathboundService.isMarkedHeirloom(menu.getCarried()),
                "Normal pickup from the additional input must return the Heirloom to the cursor");
        helper.succeed();
    }

    @GameTest
    public void anvilShiftClickMovesHeirloomIntoAndOutOfAdditionalSlot(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        helper.getLevel().setBlock(pos, Blocks.ANVIL.defaultBlockState(), 3);

        AnvilMenu menu = new AnvilMenu(4, player.getInventory(),
                ContainerLevelAccess.create(helper.getLevel(), pos));
        player.containerMenu = menu;
        menu.getSlot(0).set(new ItemStack(Items.DIAMOND_SWORD));
        menu.getSlot(4).set(OathboundService.createHeirloom());

        ItemStack shiftedIntoAnvil = menu.quickMoveStack(player, 4);
        helper.assertTrue(OathboundService.isMarkedHeirloom(shiftedIntoAnvil),
                "Shift-click from inventory must move the marked Heirloom into the additional input");
        helper.assertTrue(menu.getSlot(0).getItem().is(Items.DIAMOND_SWORD)
                        && OathboundService.isMarkedHeirloom(menu.getSlot(1).getItem())
                        && menu.getSlot(4).getItem().isEmpty(),
                "Shift-click must keep the first input intact and place the Heirloom in slot 1");

        ItemStack shiftedOutOfAnvil = menu.quickMoveStack(player, 1);
        helper.assertTrue(OathboundService.isMarkedHeirloom(shiftedOutOfAnvil),
                "Shift-click from the additional input must return the same marked Heirloom");
        helper.assertTrue(menu.getSlot(1).getItem().isEmpty(),
                "Shift-click extraction must clear the additional input slot");

        boolean returnedToInventory = false;
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            if (OathboundService.isMarkedHeirloom(player.getInventory().getItem(i))) {
                returnedToInventory = true;
                break;
            }
        }
        helper.assertTrue(returnedToInventory,
                "The extracted Heirloom must be present in the player's inventory, not stuck in the menu");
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
        ServerPlayer secondPlayer = helper.makeMockServerPlayerInLevel();
        secondPlayer.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        secondPlayer.giveExperienceLevels(200);
        ItemStack secondSword = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack secondOutput = secondSword.copy();
        helper.assertTrue(OathboundService.commitFirstForging(
                        secondPlayer, secondSword, OathboundService.createHeirloom(), secondOutput),
                "A different player may forge their own Sword category independently");
        helper.assertTrue(!id.equals(OathboundService.getWeaponUuid(secondOutput)),
                "Two separately forged swords must never share a UUID");
        helper.assertTrue(output.get(DataComponents.ENCHANTMENTS) == null
                        || output.get(DataComponents.ENCHANTMENTS).isEmpty(),
                "First Forging must not grant Oathstrike I or any enchantment");
        helper.assertTrue("Oathbound Sword".equals(output.getHoverName().getString()),
                "The forged item must use the Oathbound Sword name");
        var firstVow = player.level().getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "the_first_vow"));
        helper.assertTrue(firstVow != null
                        && player.getAdvancements().getOrStartProgress(firstVow).isDone(),
                "A successful First Forging must award The First Vow advancement");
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


    @GameTest
    public void playerLungeTriggersWhirlwindAndRepeatingSwirlWithoutReset(GameTestHelper helper) {
        var level = helper.getLevel();
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        addEnchantment(helper, sword, OATHSTRIKE, 4);
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sword);
        LeylineSavedData bank = LeylineSavedData.get(level.getServer());
        bank.recordExperience(player.getUUID(), 960, 2_000);
        helper.assertTrue(bank.getBalance(player.getUUID()).bank() == 64,
                "The fixture starts with enough Leyline XP for four Lunge-triggered Whirlwinds and one Swirl cycle.");
        helper.assertTrue(OathstrikeService.getWhirlwindSweepCountForGameTest(player) == 0,
                "Player starts with no Whirlwind stacks.");

        var ordinaryTarget = EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(ordinaryTarget != null, "The ordinary-hit fixture must be created.");
        if (ordinaryTarget == null) return;
        ordinaryTarget.setPos(4.0D, 2.0D, 2.5D);
        level.addFreshEntity(ordinaryTarget);
        OathstrikeService.onVanillaAttackVisual(player, ordinaryTarget, false);
        OathstrikeService.recordSweepAttackForGameTest(player, ordinaryTarget);
        helper.assertTrue(OathstrikeService.getWhirlwindSweepCountForGameTest(player) == 0,
                "Ordinary melee hits and Sweeping Attacks do not create Player Whirlwind stacks.");

        int first = OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
        helper.assertTrue(first == 1 && OathstrikeService.getWhirlwindStackForGameTest(player) == 1
                        && bank.getBalance(player.getUUID()).bank() == 56,
                "First Lunge produces one Whirlwind and one stack for eight Leyline XP.");
        int second = OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
        helper.assertTrue(second == 1 && OathstrikeService.getWhirlwindStackForGameTest(player) == 2
                        && bank.getBalance(player.getUUID()).bank() == 48,
                "Second Lunge produces one Whirlwind and fills the two-stack Swirl threshold.");
        int third = OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
        helper.assertTrue(third == 2 && OathstrikeService.getWhirlwindStackForGameTest(player) == 2
                        && bank.getBalance(player.getUUID()).bank() == 32,
                "Third Lunge produces two Whirlwinds and replenishes both consumed stacks.");
        int fourth = OathstrikeService.triggerPlayerLungeWhirlwindsForGameTest(player);
        helper.assertTrue(fourth == 2 && OathstrikeService.getWhirlwindStackForGameTest(player) == 2
                        && bank.getBalance(player.getUUID()).bank() == 16,
                "Every later Lunge repeats Swirl and retains two stacks.");
        helper.assertTrue(OathstrikeService.getWhirlwindCooldownTicks() == 0,
                "Whirlwind and Swirl have no timer-based cooldown.");
        helper.succeed();
    }

    @GameTest
    public void oathstrikeLungeNeverSpendsLeylineXpAndKeepsFixedRechargeAndTwentyTickBuff(GameTestHelper helper) {
        helper.assertTrue(OathstrikeService.getLungeXpCost() == 0
                        && OathstrikeService.getLungeXpCostForBalance(0) == 0
                        && OathstrikeService.getLungeXpCostForBalance(5) == 0
                        && OathstrikeService.getLungeXpCostForBalance(15) == 0
                        && OathstrikeService.getLungeXpCostForBalance(40) == 0,
                "Lunge never consumes Leyline XP, regardless of the bank balance.");
        for (int xp : new int[]{0, 1, 5, 6, 7, 15}) {
            helper.assertTrue(OathstrikeService.getLungeRechargeTicksForXp(xp) == 30,
                    "Lunge recharge remains fixed at thirty ticks regardless of XP: " + xp);
            helper.assertTrue(OathstrikeService.getLungeBonusDamageForXp(xp) == 0.0F
                            && OathstrikeService.getLungeArmorPiercingBonusDamage(xp) == 0.0F,
                    "Lunge XP adds no weapon or armor-piercing damage: " + xp);
        }

        OathstrikeService.LungeChargeState fiveXp = new OathstrikeService.LungeChargeState();
        fiveXp.consume(100L, 0);
        helper.assertTrue(fiveXp.refillTicks(100L) == 30,
                "Five Leyline XP does not shorten the next charge refill.");
        fiveXp.update(129L);
        helper.assertTrue(fiveXp.charges() == 2, "The charge does not return before thirty ticks.");
        fiveXp.update(130L);
        helper.assertTrue(fiveXp.charges() == 3, "The charge returns exactly at the thirty-tick boundary.");

        OathstrikeService.LungeChargeState maxXp = new OathstrikeService.LungeChargeState();
        maxXp.consume(200L, 0);
        helper.assertTrue(maxXp.refillTicks(200L) == 30,
                "Maximum Leyline XP also retains the thirty-tick recharge.");
        maxXp.update(230L);
        helper.assertTrue(maxXp.charges() == 3,
                "The maximum-XP charge returns at the same thirty-tick boundary.");

        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        OathstrikeService.applyLungeBuffForGameTest(player, 5);
        var speed = player.getEffect(MobEffects.SPEED);
        var absorption = player.getEffect(MobEffects.ABSORPTION);
        helper.assertTrue(speed != null && speed.getAmplifier() == 1 && speed.getDuration() == 20,
                "Lunge grants Speed II for exactly twenty ticks.");
        helper.assertTrue(absorption != null && absorption.getAmplifier() == 0 && absorption.getDuration() == 20,
                "Lunge grants Absorption I for exactly twenty ticks.");
        helper.succeed();
    }

    @GameTest
    public void oathstrikeParryCounterMirrorsMeleeDamageAndHealsWithinTwentyFiveTicks(GameTestHelper helper) {
        ServerPlayer defender = helper.makeMockServerPlayerInLevel();
        var attacker = EntityTypes.HUSK.create(helper.getLevel(), net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(attacker != null, "The melee Parry attacker must be created.");
        if (attacker == null) return;
        attacker.setPos(defender.getX() + 5.0D, defender.getY(), defender.getZ());
        helper.getLevel().addFreshEntity(attacker);
        defender.setHealth(10.0F);
        long now = defender.level().getGameTime();

        OathstrikeService.performParry(defender, attacker, attacker.damageSources().mobAttack(attacker), 7.5F, defender);
        helper.assertTrue(OathstrikeService.getCounterAttackWindowTicksForGameTest() == 25
                        && OathstrikeService.isCounterAttackWindowActive(defender, now + 24L)
                        && !OathstrikeService.isCounterAttackWindowActive(defender, now + 25L),
                "The melee Counter Attack window is active through tick 24 and expires at tick 25.");

        float mirroredDamage = OathstrikeService.applyCounterAttackForGameTest(
                attacker, defender.damageSources().playerAttack(defender), 1.0F);
        helper.assertTrue(Math.abs(mirroredDamage - 7.5F) < 0.001F,
                "The Counter Attack returns exactly the damage value of the parried melee hit.");
        helper.assertTrue(Math.abs(defender.getHealth() - 13.0F) < 0.001F,
                "A successful melee Counter Attack restores exactly three HP.");
        helper.succeed();
    }

    @GameTest
    public void remnantNaturalSpawnIsNightOnlyAndPityRemainsBounded(GameTestHelper helper) {
        helper.assertTrue(OathboundRemnantService.getNextSpawnChance(10, false) == 20
                        && OathboundRemnantService.getNextSpawnChance(90, false) == 100
                        && OathboundRemnantService.getNextSpawnChance(70, true) == 10,
                "Remnant pity increments by ten, caps at one hundred, and resets after a spawn");
        helper.assertTrue(OathboundRemnantService.isNightSpawnAllowed(13_000L)
                        && OathboundRemnantService.isNightSpawnAllowed(18_000L)
                        && OathboundRemnantService.isNightSpawnAllowed(23_000L),
                "Natural Remnant spawning is allowed during the configured night interval");
        helper.assertTrue(!OathboundRemnantService.isNightSpawnAllowed(12_999L)
                        && !OathboundRemnantService.isNightSpawnAllowed(23_001L),
                "Natural Remnant spawning is blocked during daytime and outside the night interval");
        helper.succeed();
    }

    @GameTest
    public void remnantVictoryAwardsExactLootAndFiftyKarshaOnce(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        UUID bossId = UUID.randomUUID();
        KarshaSavedData karsha = KarshaSavedData.get(player.level().getServer());
        OathboundRemnantService.awardRemnantVictoryForGameTest(player, bossId);
        assertRemnantLoot(helper, player, 10, 5, 2);
        helper.assertTrue(karsha.getBalance(player.getUUID()) == 50L,
                "The Remnant victory grants exactly +50 Karsha");
        OathboundRemnantService.awardRemnantVictoryForGameTest(player, bossId);
        assertRemnantLoot(helper, player, 10, 5, 2);
        helper.assertTrue(karsha.getBalance(player.getUUID()) == 50L,
                "The same Remnant victory cannot duplicate items or Karsha");
        helper.succeed();
    }

    @GameTest
    public void remnantLootQueuesWhenInventoryIsFull(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            player.getInventory().setItem(slot, new ItemStack(Items.NETHERITE_SWORD));
        }
        OathboundRemnantService.awardRemnantVictoryForGameTest(player, UUID.randomUUID());
        var pending = OathboundSavedData.get(player.level().getServer()).takePendingSoulbound(player.getUUID());
        int diamonds = 0, gold = 0, totems = 0;
        for (ItemStack stack : pending) {
            if (stack.is(Items.DIAMOND)) diamonds += stack.getCount();
            if (stack.is(Items.GOLD_BLOCK)) gold += stack.getCount();
            if (stack.is(Items.TOTEM_OF_UNDYING)) totems += stack.getCount();
        }
        helper.assertTrue(diamonds == 10 && gold == 5 && totems == 2,
                "Full inventory must queue all exact Remnant reward items");
        helper.succeed();
    }

    private static void assertRemnantLoot(GameTestHelper helper, ServerPlayer player,
                                          int diamonds, int gold, int totems) {
        int diamondCount = 0, goldCount = 0, totemCount = 0;
        for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(Items.DIAMOND)) diamondCount += stack.getCount();
            if (stack.is(Items.GOLD_BLOCK)) goldCount += stack.getCount();
            if (stack.is(Items.TOTEM_OF_UNDYING)) totemCount += stack.getCount();
        }
        helper.assertTrue(diamondCount == diamonds && goldCount == gold && totemCount == totems,
                "Remnant loot must contain exact Diamond, Gold Block, and Totem counts");
    }

    @GameTest
    public void targetedLungeVelocityClampsAtSafeStopAndPreservesVerticalMotion(GameTestHelper helper) {
        Vec3 nearVelocity = OathstrikeService.getLungeDashVelocity(
                new Vec3(0.4D, 0.42D, -0.2D), new Vec3(1.0D, 8.0D, 0.0D), 0.25D, 1.15D);
        helper.assertTrue(Math.abs(nearVelocity.x - 0.25D) < 1.0E-6D
                        && Math.abs(nearVelocity.y - 0.42D) < 1.0E-6D
                        && Math.abs(nearVelocity.z) < 1.0E-6D,
                "Targeted Lunge must clamp horizontal speed to the remaining safe-stop distance and preserve Y velocity");

        Vec3 stoppedVelocity = OathstrikeService.getLungeDashVelocity(
                new Vec3(0.8D, -0.31D, 0.6D), new Vec3(1.0D, 0.0D, 0.0D), 0.0D, 1.15D);
        helper.assertTrue(Math.abs(stoppedVelocity.x) < 1.0E-6D
                        && Math.abs(stoppedVelocity.y + 0.31D) < 1.0E-6D
                        && Math.abs(stoppedVelocity.z) < 1.0E-6D,
                "Stopping a dash must cancel horizontal pull without erasing vertical motion");
        helper.succeed();
    }

    @GameTest
    public void samsaraKarmaOverflowReducesCooldownByTwoTicksPerPoint(GameTestHelper helper) {
        OathstrikeSavedData.PlayerProgress progress = new OathstrikeSavedData.PlayerProgress();
        progress.karma = 97;
        progress.samsaraCooldownUntil = 1_000L;

        int overflow = OathstrikeService.applyKarmaGain(progress, 10, 100L);
        helper.assertTrue(overflow == 7 && progress.karma == 100,
                "Karma must cap at 100 and report all seven overflow points");
        helper.assertTrue(progress.samsaraCooldownUntil == 986L,
                "Seven overflow Karma must reduce the remaining cooldown by fourteen ticks");

        progress.samsaraCooldownUntil = 981L;
        int additionalOverflow = OathstrikeService.applyKarmaGain(progress, 5, 980L);
        helper.assertTrue(additionalOverflow == 5 && progress.samsaraCooldownUntil == 980L,
                "Cooldown reduction must clamp at the current tick and never become negative");
        helper.assertTrue(OathstrikeService.getSamsaraExplosionDamage() == 15.0F,
                "Samsara area damage must be exactly fifteen");
        helper.succeed();
    }

    @GameTest
    public void samsaraOrbKarmaKeepsFourPointRemainder(GameTestHelper helper) {
        helper.assertTrue(OathstrikeService.getSamsaraOrbKarma(4) == 0
                        && OathstrikeService.getSamsaraOrbRemainder(4) == 4,
                "Four base XP must remain as a four-point remainder");
        helper.assertTrue(OathstrikeService.getSamsaraOrbKarma(5) == 1
                        && OathstrikeService.getSamsaraOrbRemainder(9) == 4,
                "Every five base XP must grant one Karma and preserve the 0-4 remainder");
        helper.succeed();
    }

    @GameTest
    public void whirlwindNonPlayerUsesSharedSweepCreditsWithoutTargetLock(GameTestHelper helper) {
        var level = helper.getLevel();
        var attacker = EntityTypes.SKELETON.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        var firstSweepTarget = EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        var secondSweepTarget = EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        var firstLungeTarget = EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        var nextSweepTarget = EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        var secondLungeTarget = EntityTypes.HUSK.create(level, net.minecraft.world.entity.EntitySpawnReason.EVENT);
        helper.assertTrue(attacker != null && firstSweepTarget != null && secondSweepTarget != null
                        && firstLungeTarget != null && nextSweepTarget != null && secondLungeTarget != null,
                "All non-player Whirlwind combo fixtures must be created.");
        if (attacker == null || firstSweepTarget == null || secondSweepTarget == null
                || firstLungeTarget == null || nextSweepTarget == null || secondLungeTarget == null) return;

        BlockPos origin = helper.absolutePos(new BlockPos(2, 2, 2));
        attacker.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 0.5D);
        firstSweepTarget.setPos(origin.getX() + 2.5D, origin.getY(), origin.getZ() + 0.5D);
        secondSweepTarget.setPos(origin.getX() + 2.5D, origin.getY(), origin.getZ() + 1.5D);
        firstLungeTarget.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 2.5D);
        nextSweepTarget.setPos(origin.getX() + 2.5D, origin.getY(), origin.getZ() + 0.5D);
        secondLungeTarget.setPos(origin.getX() + 20.5D, origin.getY(), origin.getZ() + 20.5D);
        level.addFreshEntity(attacker);
        level.addFreshEntity(firstSweepTarget);
        level.addFreshEntity(secondSweepTarget);
        level.addFreshEntity(firstLungeTarget);
        level.addFreshEntity(nextSweepTarget);
        level.addFreshEntity(secondLungeTarget);

        Holder<Enchantment> oathstrike = level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OATHSTRIKE);
        ItemStack sword = new ItemStack(Items.NETHERITE_SWORD);
        ItemEnchantments.Mutable enchantments = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        enchantments.set(oathstrike, 4);
        sword.set(DataComponents.ENCHANTMENTS, enchantments.toImmutable());
        attacker.setItemSlot(EquipmentSlot.MAINHAND, sword);

        long now = level.getGameTime();
        OathstrikeService.recordBasicHitForGameTest(attacker, firstSweepTarget, now);
        OathstrikeService.recordBasicHitForGameTest(attacker, secondSweepTarget, now + 1L);
        helper.assertTrue(OathstrikeService.getWhirlwindSweepCountForGameTest(attacker) == 2
                        && !OathstrikeService.isWhirlwindComboReadyForGameTest(attacker),
                "Two successful basic hits against different targets prepare but do not activate the non-player Whirlwind.");
        float firstBefore = firstLungeTarget.getHealth();
        OathstrikeService.recordTargetedLungeHitForGameTest(attacker, firstLungeTarget, now + 2L);
        helper.assertTrue(firstLungeTarget.getHealth() < firstBefore
                        && OathstrikeService.getWhirlwindSweepCountForGameTest(attacker) == 1,
                "The targeted Lunge triggers Whirlwind and leaves one Whirlwind sweep credit.");

        OathstrikeService.recordBasicHitForGameTest(attacker, nextSweepTarget, now + 3L);
        helper.assertTrue(OathstrikeService.getWhirlwindSweepCountForGameTest(attacker) == 2,
                "One new basic hit combines with the prior Whirlwind credit.");
        secondLungeTarget.setPos(origin.getX() + 0.5D, origin.getY(), origin.getZ() + 3.0D);
        float secondBefore = secondLungeTarget.getHealth();
        OathstrikeService.recordTargetedLungeHitForGameTest(attacker, secondLungeTarget, now + 4L);
        helper.assertTrue(secondLungeTarget.getHealth() < secondBefore
                        && OathstrikeService.getWhirlwindSweepCountForGameTest(attacker) == 1,
                "A second targeted Lunge triggers the next Whirlwind without a timer cooldown.");
        helper.assertTrue(OathstrikeService.getWhirlwindCooldownTicks() == 0,
                "Whirlwind has no time-based cooldown.");
        helper.succeed();
    }

    @GameTest
    public void whirlwindAnimationUsesSequentialClockwiseOrCounterclockwiseAngles(GameTestHelper helper) {
        double clockwiseStart = OathstrikeService.getWhirlwindAnimationAngle(0, true, 0.0D);
        double clockwiseNext = OathstrikeService.getWhirlwindAnimationAngle(1, true, 0.0D);
        double counterclockwiseStart = OathstrikeService.getWhirlwindAnimationAngle(0, false, 0.0D);
        double counterclockwiseNext = OathstrikeService.getWhirlwindAnimationAngle(1, false, 0.0D);
        helper.assertTrue(clockwiseNext > clockwiseStart
                        && counterclockwiseNext < counterclockwiseStart,
                "Sequential Whirlwind particles must support both randomized rotation directions");
        helper.succeed();
    }

    @GameTest
    public void samsaraExplosionDamagesHostileMobsButNotItsUser(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        float playerHealthBefore = player.getHealth();
        net.minecraft.world.entity.monster.zombie.Zombie zombie =
                new net.minecraft.world.entity.monster.zombie.Zombie(EntityTypes.ZOMBIE, player.level());
        zombie.setPos(player.getX() + 2.0D, player.getY(), player.getZ());
        player.level().addFreshEntity(zombie);
        zombie.setNoAi(true);
        zombie.getAttribute(Attributes.ARMOR).setBaseValue(0.0D);
        float zombieHealthBefore = zombie.getHealth();

        helper.assertTrue(OathstrikeService.isSamsaraEnemyTarget(player, zombie),
                "A nearby hostile Zombie must pass the Samsara enemy filter");
        helper.assertTrue(!OathstrikeService.isSamsaraEnemyTarget(player, player),
                "The Samsara user must fail the area-damage target filter");
        int hitCount = OathstrikeService.applySamsaraExplosion(player, helper.getLevel());
        helper.assertTrue(hitCount >= 1,
                "The server-side Samsara burst must hit the hostile target; hitCount=" + hitCount);
        helper.assertTrue(Math.abs((zombieHealthBefore - zombie.getHealth()) - 15.0F) < 0.01F,
                "The Samsara burst must deal exactly fifteen damage; before=" + zombieHealthBefore
                        + ", after=" + zombie.getHealth());
        helper.assertTrue(Math.abs(player.getHealth() - playerHealthBefore) < 0.01F,
                "The Samsara user must never be included in their own area damage");
        helper.succeed();
    }

    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
    private static ItemStack createRegisteredOathboundSword(ServerPlayer player) {
        player.giveExperienceLevels(200);
        ItemStack input = new ItemStack(Items.DIAMOND_SWORD);
        ItemStack output = input.copy();
        if (!OathboundService.commitFirstForging(player, input, OathboundService.createHeirloom(), output)) {
            throw new IllegalStateException("Failed to create Oathbound Sword for GameTest");
        }
        player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, output);
        return output;
    }

}
