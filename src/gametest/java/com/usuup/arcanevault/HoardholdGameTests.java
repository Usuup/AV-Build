package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.ChatFormatting;
import net.minecraft.world.Container;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.world.level.GameType;
import net.minecraft.server.level.ServerPlayerGameMode;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import com.mojang.authlib.GameProfile;
import java.lang.reflect.Field;
import java.util.UUID;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;
import java.lang.reflect.Method;

public final class HoardholdGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void groundItemClumpsWorkWithoutTalentUnlockAndRespect512Cap(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        ItemEntity first = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.DIAMOND, 64));
        level.addFreshEntity(first);
        for (int i = 0; i < 8; i++) {
            ItemEntity next = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                    new ItemStack(Items.DIAMOND, 64));
            level.addFreshEntity(next);
        }

        GroundItemClumpService.mergeNearbyForGameTest(first);
        h.assertTrue(GroundItemClumpService.totalCountForGameTest(first) == 512,
                "Ground clumps must merge to 512 from the start without a Talent unlock");
        h.assertTrue(first.getItem().getCount() >= 1
                        && first.getItem().getCount() <= first.getItem().getMaxStackSize(),
                "The visible ItemStack count must remain within its vanilla maximum");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpsKeepSilkTouchAndRawDropsSeparate(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        ItemStack namedDiamond = new ItemStack(Items.DIAMOND, 32);
        namedDiamond.set(DataComponents.CUSTOM_NAME, Component.literal("Silk Touch output"));
        ItemEntity silk = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), namedDiamond);
        ItemEntity ordinary = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.DIAMOND, 32));
        ItemEntity oreBlock = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.DIAMOND_ORE, 32));
        level.addFreshEntity(silk);
        level.addFreshEntity(ordinary);
        level.addFreshEntity(oreBlock);

        GroundItemClumpService.mergeNearbyForGameTest(silk);
        h.assertTrue(GroundItemClumpService.totalCountForGameTest(silk) == 32,
                "Different data components must never merge");
        h.assertTrue(GroundItemClumpService.totalCountForGameTest(ordinary) == 32,
                "Unmodified diamond output must remain a separate component identity");
        h.assertTrue(GroundItemClumpService.totalCountForGameTest(oreBlock) == 32,
                "Silk Touch ore blocks and raw ore/resource drops must remain different item identities");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpPickupSplitsAndLeavesUnacceptedRemainder(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        fillAllInventorySlots(player);
        h.assertTrue(countEmptyInventorySlots(player) == 0,
                "Pickup test inventory must have no empty slots; empty=" + countEmptyInventorySlots(player)
                        + ", size=" + player.getInventory().getContainerSize());
        int max = Items.DIAMOND.getDefaultInstance().getMaxStackSize();
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, max - 1));

        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.DIAMOND, max));
        pile.setNoPickUpDelay();
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 512);

        h.assertTrue(GroundItemClumpService.shouldHandlePlayerTouch(pile, player),
                "A clump larger than one valid ItemStack must use the custom split-pickup path");
        h.assertTrue(GroundItemClumpService.handlePlayerTouch(pile, player),
                "The clump pickup path must claim the pickup attempt");
        h.assertTrue(player.getInventory().getItem(0).getCount() == max,
                "The available inventory slot must receive a valid max-sized stack");
        h.assertTrue(!pile.isRemoved() && GroundItemClumpService.totalCountForGameTest(pile) == 511
                        && pile.getItem().getCount() >= 1
                        && pile.getItem().getCount() <= pile.getItem().getMaxStackSize(),
                "Unaccepted items must remain in the ground entity with a valid visible ItemStack count; removed="
                        + pile.isRemoved() + ", total=" + GroundItemClumpService.totalCountForGameTest(pile)
                        + ", slot0=" + player.getInventory().getItem(0).getCount());
        h.succeed();
    }

    @GameTest
    public void hoardholdPickupCapturesAnyStackableOverflow(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        fillAllInventorySlots(player);

        h.assertTrue(countEmptyInventorySlots(player) == 0,
                "Hoardhold pickup inventory must have no empty slots; empty=" + countEmptyInventorySlots(player)
                        + ", size=" + player.getInventory().getContainerSize());
        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.RAW_IRON, 64));
        pile.setNoPickUpDelay();
        HoardholdService.markEligibleDrop(pile);
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 512);

        h.assertTrue(HoardholdService.isEligibleDrop(pile) && HoardholdService.canCapture(player, pile),
                "The tagged drop must be recognized as eligible for this player's Hoardhold");
        h.assertTrue(GroundItemClumpService.shouldHandlePlayerTouch(pile, player),
                "A marked raw-material pile must route through Hoardhold when the player has an active level");
        GroundItemClumpService.handlePlayerTouch(pile, player);
        h.assertTrue(!pile.isRemoved() && HoardholdService.storedCount(player) == 128
                        && GroundItemClumpService.totalCountForGameTest(pile) == 384
                        && pile.getItem().getCount() >= 1
                        && pile.getItem().getCount() <= pile.getItem().getMaxStackSize(),
                "Hoardhold must capture up to this item's 128-item level-one capacity and leave the 384-item remainder on the ground; removed="
                        + pile.isRemoved() + ", stored=" + HoardholdService.storedCount(player)
                        + ", ground=" + GroundItemClumpService.totalCountForGameTest(pile)
                        + ", level=" + HoardholdService.getLevel(player));
        h.succeed();
    }

    @GameTest
    public void groundItemClumpAttachmentSurvivesEntityStorageSerialization(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        ItemEntity original = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.RAW_IRON, 200));
        level.addFreshEntity(original);
        h.assertTrue(original.getItem().getCount() >= 1
                        && original.getItem().getCount() <= original.getItem().getMaxStackSize()
                        && GroundItemClumpService.totalCountForGameTest(original) == 200,
                "An over-limit incoming stack must be normalized into a valid visible stack with its full attachment count");
        GroundItemClumpService.setTotalCountForGameTest(original, 512);

        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
        h.assertTrue(original.save(output), "EntityStorage's entity save path must serialize the item entity");
        CompoundTag saved = output.buildResult();
        ItemEntity restored = EntityTypes.ITEM.create(level, EntitySpawnReason.LOAD);
        h.assertTrue(restored != null, "A replacement item entity must be constructible for the load check");
        restored.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));

        h.assertTrue(restored.getItem().getCount() >= 1
                        && restored.getItem().getCount() <= restored.getItem().getMaxStackSize(),
                "Serialized visible ItemStack count must remain valid");
        h.assertTrue(GroundItemClumpService.totalCountForGameTest(restored) == 512,
                "Persistent entity attachment must restore the true clump count");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpsDisableWhenItemClumpsModIsDetected(GameTestHelper h) {
        h.assertTrue(GroundItemClumpService.isEnabledForGameTest(false),
                "ArcaneVault ground item clumps must be enabled when item_clumps is absent");
        h.assertTrue(!GroundItemClumpService.isEnabledForGameTest(true),
                "ArcaneVault ground item clumps must be disabled when item_clumps is detected");
        h.succeed();
    }

    @GameTest
    public void hoardholdAcceptsEveryStackableItemAndRejectsNonStackables(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        ItemEntity cooked = new ItemEntity(h.getLevel(), player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.COOKED_BEEF, 64));
        ItemEntity sword = new ItemEntity(h.getLevel(), player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.DIAMOND_SWORD));
        h.assertTrue(HoardholdService.canCapture(player, cooked),
                "Any stackable item, including finished food, must be eligible for Hoardhold");
        h.assertTrue(!HoardholdService.canCapture(player, sword),
                "An item with baseMaxStack == 1 must never enter Hoardhold");
        h.assertTrue(HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.COOKED_BEEF, 16)) == 16,
                "Stackable food must be accepted by the reserve storage boundary");
        h.assertTrue(HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.DIAMOND_SWORD, 1)) == 0,
                "Non-stackable equipment must be rejected by the reserve storage boundary");
        h.succeed();
    }

    @GameTest
    public void hoardholdLevelsOneThroughSevenRequireExplicitRightClick(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        completeTalent(player, h, "harvester");
        completeTalent(player, h, "timber");
        HoardholdService.setProgressForGameTest(player, 0, 128);
        h.assertTrue(HoardholdService.getLevel(player) == 0,
                "Meeting Level 1 requirements must not automatically unlock Hoardhold");
        h.assertTrue(HoardholdService.unlock(player, 1), "A valid right-click request must unlock Level 1");
        h.assertTrue(HoardholdService.capacityForLevel(1) == 128, "Level 1 capacity must be 128");

        player.getInventory().setItem(0, new ItemStack(Items.BUNDLE));
        HoardholdService.setProgressForGameTest(player, 1, 384);
        h.assertTrue(HoardholdService.unlock(player, 2), "Bundle plus 384 processed blocks must unlock Level 2");
        h.assertTrue(HoardholdService.capacityForLevel(2) == 192, "Level 2 capacity must be 192");

        completeTalent(player, h, "veinminer");
        HoardholdService.setProgressForGameTest(player, 2, 768);
        h.assertTrue(HoardholdService.unlock(player, 3), "Three utility talents plus 768 blocks must unlock Level 3");
        h.assertTrue(HoardholdService.capacityForLevel(3) == 256, "Level 3 capacity must be 256");

        player.getInventory().setItem(1, new ItemStack(Items.CHEST));
        player.getInventory().setItem(2, new ItemStack(Items.HOPPER));
        HoardholdService.setProgressForGameTest(player, 3, 1536);
        h.assertTrue(HoardholdService.unlock(player, 4), "Chest, Hopper and 1536 blocks must unlock Level 4");
        h.assertTrue(HoardholdService.capacityForLevel(4) == 320, "Level 4 capacity must be 320");

        completeTalent(player, h, "smart_mine_selector");
        HoardholdService.setProgressForGameTest(player, 4, 2560);
        h.assertTrue(HoardholdService.unlock(player, 5), "Four utility talents plus 2560 blocks must unlock Level 5");
        h.assertTrue(HoardholdService.capacityForLevel(5) == 384, "Level 5 capacity must be 384");

        player.getInventory().setItem(3, new ItemStack(Items.SHULKER_BOX));
        HoardholdService.setProgressForGameTest(player, 5, 4096);
        h.assertTrue(HoardholdService.unlock(player, 6), "Shulker Box plus 4096 blocks must unlock Level 6");
        h.assertTrue(HoardholdService.capacityForLevel(6) == 448, "Level 6 capacity must be 448");

        completeTalent(player, h, "broadwork");
        HoardholdService.setProgressForGameTest(player, 6, 6144);
        h.assertTrue(HoardholdService.unlock(player, 7), "Five utility talents plus 6144 blocks must unlock Level 7");
        h.assertTrue(HoardholdService.capacityForLevel(7) == 512, "Level 7 capacity must be 512");
        h.succeed();
    }

    @GameTest
    public void hoardholdUnlimitedItemIdentitiesRefillInventory(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        int first = HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.RAW_IRON, 64));
        int second = HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.OAK_LOG, 64));
        int third = HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.DIAMOND, 64));
        h.assertTrue(first == 64 && second == 64 && third == 64,
                "Every exact item/component identity must receive its own independent reserve");
        h.assertTrue(HoardholdService.storedCount(player) == 192
                        && HoardholdService.getData(player).drawers().size() == 3,
                "Hoardhold must have no two-identity drawer limit or global shared capacity");

        fillAllInventorySlots(player);
        player.getInventory().setItem(0, new ItemStack(Items.RAW_IRON,
                Items.RAW_IRON.getDefaultInstance().getMaxStackSize() - 1));
        HoardholdService.refillForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64,
                "A newly opened inventory slot must refill from Hoardhold automatically");
        h.assertTrue(HoardholdService.storedCount(player) < 192,
                "Refilling inventory must decrement the matching drawer count");

        player.getInventory().getItem(0).shrink(1);
        HoardholdService.refillForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64,
                "Consumed material must be replenished from its drawer");

        int storedBeforeMove = HoardholdService.storedCount(player);
        ItemStack movedStack = player.getInventory().getItem(0);
        player.getInventory().setItem(1, movedStack.copy());
        player.getInventory().setItem(0, ItemStack.EMPTY);
        HoardholdService.refillForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).isEmpty()
                        && player.getInventory().getItem(1).is(Items.RAW_IRON)
                        && player.getInventory().getItem(1).getCount() == 64
                        && HoardholdService.storedCount(player) == storedBeforeMove,
                "Moving an active stack to another slot must not spill its reserve into the newly empty source slot");
        h.assertTrue(HoardholdService.getData(player).drawers().stream().allMatch(drawer ->
                        drawer.item().getCount() >= 1
                                && drawer.item().getCount() <= drawer.item().getMaxStackSize()),
                "Drawer template ItemStacks must always have valid vanilla counts");
        h.succeed();
    }

    @GameTest
    public void hoardholdDrawersSeparateSilkTouchAndRawComponentIdentities(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        ItemStack silkTouchOutput = new ItemStack(Items.DIAMOND_ORE, 16);
        silkTouchOutput.set(DataComponents.CUSTOM_NAME, Component.literal("Silk Touch output"));
        ItemStack ordinaryOre = new ItemStack(Items.DIAMOND_ORE, 16);
        int silkStored = HoardholdService.storeOverflowForGameTest(player, silkTouchOutput);
        int ordinaryStored = HoardholdService.storeOverflowForGameTest(player, ordinaryOre);
        h.assertTrue(silkStored == 16 && ordinaryStored == 16
                        && HoardholdService.getData(player).drawers().size() == 2,
                "Silk Touch-tagged ore and ordinary ore with different components must occupy separate drawers");
        h.assertTrue(HoardholdService.getData(player).drawers().stream().allMatch(drawer ->
                        drawer.item().getCount() == 1
                                && drawer.item().getCount() <= drawer.item().getMaxStackSize()),
                "Both drawer templates must retain vanilla-valid one-count ItemStacks");
        h.succeed();
    }

    @GameTest
    public void hoardholdDataIsIsolatedPerPlayerUuid(GameTestHelper h) {
        ServerPlayer first = h.makeMockServerPlayerInLevel();
        ServerPlayer second = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(first, 4, 1536);
        HoardholdService.setProgressForGameTest(second, 1, 128);
        h.assertTrue(HoardholdService.getLevel(first) == 4 && HoardholdService.getLevel(second) == 1,
                "Hoardhold levels must be stored on each player's own attachment, not shared globally");
        h.succeed();
    }

    @GameTest
    public void hoardholdOverflowDropsOnlyWhenKeepInventoryIsFalse(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.RAW_IRON, 64));
        level.getGameRules().set(GameRules.KEEP_INVENTORY, true, level.getServer());
        HoardholdService.onDeath(player);
        h.assertTrue(HoardholdService.storedCount(player) == 64,
                "keep_inventory=true must preserve Hoardhold attachment contents");

        level.getGameRules().set(GameRules.KEEP_INVENTORY, false, level.getServer());
        HoardholdService.onDeath(player);
        h.assertTrue(HoardholdService.storedCount(player) == 0 && HoardholdService.getLevel(player) == 1,
                "keep_inventory=false must drop overflow while preserving permanent Hoardhold level progression");
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, player.getBoundingBox().inflate(4.0D));
        h.assertTrue(drops.stream().anyMatch(entity -> GroundItemClumpService.totalCountForGameTest(entity) == 64),
                "Death must create a ground item pile with the full count and a vanilla-valid ItemStack");
        h.succeed();
    }

    @GameTest
    public void hoardholdRequirementPanelFormatsEveryNextLevelRequirement(GameTestHelper h) {
        for (int level = 0; level < 7; level++) {
            HoardholdProgressPayload progress = new HoardholdProgressPayload(
                    level, 0, 0, false, false, false, false, 0, HoardholdService.capacityForLevel(level));
            String text = TalentNodeTooltipFormatter.formatHoardholdRequirements(progress).stream()
                    .map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
            String required = switch (level) {
                case 0 -> "0/2";
                case 1 -> "0/384";
                case 2 -> "0/768";
                case 3 -> "0/1536";
                case 4 -> "0/2560";
                case 5 -> "0/4096";
                default -> "0/6144";
            };
            h.assertTrue(text.contains(required),
                    "Left Ctrl panel must show the next-level progress for Hoardhold level " + level);
            if (level == 0) h.assertTrue(text.contains("0/128"), "Level 1 must show 0/128 processed blocks");
            if (level == 1) h.assertTrue(text.contains("0/1"), "Level 2 must show the Bundle requirement");
            if (level == 3) h.assertTrue(text.contains("Chest: 0/1") && text.contains("Hopper: 0/1"),
                    "Level 4 must show both Chest and Hopper requirements");
            if (level == 5) h.assertTrue(text.contains("Shulker Box: 0/1"),
                    "Level 6 must show the Shulker Box requirement");
        }
        TalentNodeInfoPanelLayout.Bounds bounds = TalentNodeInfoPanelLayout.compute(10, 20, 320, 240);
        h.assertTrue(bounds.panelRight() == 10 + 320 - TalentNodeInfoPanelLayout.OUTER_MARGIN
                        && bounds.panelBottom() == 20 + 240 - TalentNodeInfoPanelLayout.OUTER_MARGIN,
                "The scrollable information panel must remain anchored to the inner canvas lower-right corner");
        h.succeed();
    }


    @GameTest
    public void hoardholdInterceptsGenericInventoryAddOverflow(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 64));
        ItemStack incoming = new ItemStack(Items.DIAMOND, 64);
        boolean inserted = player.getInventory().add(incoming);
        h.assertTrue(inserted && incoming.isEmpty(),
                "A generic inventory insertion must route the overflow into Hoardhold storage");
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64
                        && player.getInventory().getItem(1).isEmpty(),
                "Generic insertion must not create a second vanilla stack for the same active identity");
        h.assertTrue(HoardholdService.storedCount(player, new ItemStack(Items.DIAMOND)) == 64,
                "Generic insertion overflow must be stored in the player's reserve");
        h.succeed();
    }

    @GameTest
    public void hoardholdStoresOverflowInsteadOfCreatingExtraInventoryStacks(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 64));
        ItemEntity pickup = new ItemEntity(h.getLevel(), player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.DIAMOND, 64));
        h.getLevel().addFreshEntity(pickup);
        h.assertTrue(HoardholdService.handlePickup(player, pickup),
                "Hoardhold must own pickups for stackable items after it is unlocked");
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64
                        && player.getInventory().getItem(1).isEmpty(),
                "Overflow must not be spread into another empty inventory slot");
        h.assertTrue(HoardholdService.storedCount(player, new ItemStack(Items.DIAMOND)) == 64,
                "The second vanilla stack must be stored in the UUID-owned reserve");
        h.succeed();
    }

    @GameTest
    public void hoardholdPerItemCapacityScalesFromTwoToEightBaseStacks(GameTestHelper h) {
        for (int level = 1; level <= 7; level++) {
            ServerPlayer player = h.makeMockServerPlayerInLevel();
            HoardholdService.setProgressForGameTest(player, level, 0);
            ItemStack diamond = new ItemStack(Items.DIAMOND, 1);
            ItemStack pearl = new ItemStack(Items.ENDER_PEARL, 1);
            int expected64 = 64 * (level + 1);
            int expected16 = 16 * (level + 1);
            h.assertTrue(HoardholdService.maxTotalForLevelForGameTest(level, diamond) == expected64,
                    "A 64-stack item must have " + (level + 1) + "x capacity at Hoardhold " + level);
            h.assertTrue(HoardholdService.maxTotalForLevelForGameTest(level, pearl) == expected16,
                    "A 16-stack item must have " + (level + 1) + "x capacity at Hoardhold " + level);
            int addedDiamond = 0;
            while (addedDiamond < expected64) {
                int offered = Math.min(64, expected64 - addedDiamond);
                addedDiamond += HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.DIAMOND, offered));
            }
            int addedPearl = 0;
            while (addedPearl < expected16) {
                int offered = Math.min(16, expected16 - addedPearl);
                addedPearl += HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.ENDER_PEARL, offered));
            }
            h.assertTrue(addedDiamond == expected64 && addedPearl == expected16,
                    "Both item classes must fill their own per-identity capacity at level " + level);
            h.assertTrue(HoardholdService.storedCount(player, diamond) == expected64
                            && HoardholdService.storedCount(player, pearl) == expected16,
                    "The reserve must preserve exact counts independently for each item identity");
            h.assertTrue(HoardholdService.getData(player).drawers().stream().allMatch(entry ->
                            entry.item().getCount() == 1
                                    && entry.item().getCount() <= entry.item().getMaxStackSize()),
                    "Every persisted template ItemStack must remain codec-valid at count one");
        }
        h.succeed();
    }

    @GameTest
    public void hoardholdTooltipAndHudFormattingMatchTheApprovedTextAndLungeHeight(GameTestHelper h) {
        ItemStack held = new ItemStack(Items.DIAMOND, 32);
        HoardholdInventoryPayload.Entry entry = new HoardholdInventoryPayload.Entry(held, 64, 64, 128);
        List<Component> lines = HoardholdDisplayFormatter.formatTooltip(held, entry);
        h.assertTrue(lines.size() == 2
                        && lines.get(0).getString().equals("Total Items : 128/128")
                        && lines.get(1).getString().equals("Total stack : 2 [32/64]"),
                "Hoardhold tooltip must add exactly the two requested lines and calculate the current stack");
        h.assertTrue(HoardholdDisplayFormatter.formatHud(entry).equals("Total : 128/128"),
                "Hoardhold HUD must show the exact compact total format");
        HoardholdInventoryPayload first = new HoardholdInventoryPayload(List.of(entry));
        HoardholdInventoryPayload unchanged = new HoardholdInventoryPayload(List.of(
                new HoardholdInventoryPayload.Entry(held, 64, 64, 128)));
        HoardholdInventoryPayload changed = new HoardholdInventoryPayload(List.of(
                new HoardholdInventoryPayload.Entry(held, 64, 63, 128)));
        h.assertTrue(first.sameValues(unchanged) && !first.sameValues(changed),
                "Inventory synchronization snapshots must compare item values and only change when counts change");
        h.assertTrue(HoardholdDisplayFormatter.lungeAlignedHudY(240) == 158
                        && HoardholdDisplayFormatter.lungeAlignedHudY(240) == ArcaneVaultHudLayout.getLungeHudY(240),
                "Hoardhold HUD must use exactly the Lunge HUD vertical coordinate");
        h.assertTrue(HoardholdDisplayFormatter.centeredHudX(320, 100) == 110
                        && HoardholdDisplayFormatter.centeredHudX(1920, 200) == 860,
                "Hoardhold HUD text must be horizontally centered at every GUI width");
        h.succeed();
    }

    @GameTest
    public void hoardholdReserveAndLevelAreIsolatedAcrossPlayers(GameTestHelper h) {
        ServerPlayer first = h.makeMockServerPlayerInLevel();
        ServerPlayer second = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(first, 7, 6144);
        HoardholdService.setProgressForGameTest(second, 2, 384);
        HoardholdService.storeOverflowForGameTest(first, new ItemStack(Items.DIAMOND, 64));
        HoardholdService.storeOverflowForGameTest(second, new ItemStack(Items.ENDER_PEARL, 16));
        h.assertTrue(HoardholdService.storedCount(first, new ItemStack(Items.DIAMOND)) == 64
                        && HoardholdService.storedCount(first, new ItemStack(Items.ENDER_PEARL)) == 0,
                "The first player's reserve must not expose the second player's item data");
        h.assertTrue(HoardholdService.storedCount(second, new ItemStack(Items.ENDER_PEARL)) == 16
                        && HoardholdService.storedCount(second, new ItemStack(Items.DIAMOND)) == 0,
                "The second player's reserve must remain isolated by player UUID");
        h.succeed();
    }

    @GameTest
    public void hoardholdRefillsAfterStackConsumptionWithoutInvalidCounts(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.OAK_PLANKS, 64));
        fillAllInventorySlots(player);
        player.getInventory().setItem(0, new ItemStack(Items.OAK_PLANKS, 64));
        player.getInventory().getItem(0).shrink(1);
        HoardholdService.refillForGameTest(player);
        ItemStack refilled = player.getInventory().getItem(0);
        h.assertTrue(refilled.is(Items.OAK_PLANKS) && refilled.getCount() == 64
                        && refilled.getCount() <= refilled.getMaxStackSize(),
                "A consumed block/item must refill the matching inventory stack from reserve");
        h.assertTrue(HoardholdService.storedCount(player, refilled) == 63,
                "Exactly one consumed item must be moved from reserve back into the inventory");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpLabelUsesWhiteAndGoldWithoutTouchingCustomName(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        ItemEntity pile = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.GRASS_BLOCK, 64));
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 512);

        Component label = GroundItemClumpLabelFormatter.format(pile);
        h.assertTrue(label != null && label.getString().equals("Grass Block x512"),
                "The label must format the item name followed by x<Total>");
        h.assertTrue(label.getStyle().getColor() != null
                        && label.getStyle().getColor().getValue() == 0xFFFFFF
                        && GroundItemClumpLabelFormatter.NAME_COLOR_ARGB == 0xFFFFFFFF
                        && (GroundItemClumpLabelFormatter.NAME_COLOR_ARGB >>> 24) == 0xFF,
                "The item name must use opaque white ARGB 0xFFFFFFFF");
        h.assertTrue(label.getSiblings().size() == 1
                        && label.getSiblings().get(0).getStyle().getColor() != null
                        && label.getSiblings().get(0).getStyle().getColor().getValue() == 0xFFAA00
                        && label.getSiblings().get(0).getString().equals(" x512")
                        && GroundItemClumpLabelFormatter.COUNT_COLOR_ARGB == 0xFFFFAA00
                        && (GroundItemClumpLabelFormatter.COUNT_COLOR_ARGB >>> 24) == 0xFF
                        && GroundItemClumpLabelFormatter.FULL_BRIGHT == 0x00F000F0
                        && GroundItemClumpLabelFormatter.FULL_BRIGHT == LightCoordsUtil.FULL_BRIGHT
                        && GroundItemClumpLabelFormatter.LABEL_BACKGROUND_ARGB == 0x40000000
                        && (GroundItemClumpLabelFormatter.LABEL_BACKGROUND_ARGB >>> 24) == 0x40,
                "The quantity suffix must use opaque gold ARGB 0xFFFFAA00 and the renderer must use full-bright packed light");

        GroundItemClumpService.setTotalCountForGameTest(pile, 64);
        h.assertTrue(GroundItemClumpLabelFormatter.shouldDisplay(pile)
                        && GroundItemClumpLabelFormatter.format(pile).getString().equals("Grass Block x64"),
                "A normal stack-sized ItemEntity must still display its total label");
        GroundItemClumpService.setTotalCountForGameTest(pile, 1);
        h.assertTrue(GroundItemClumpLabelFormatter.shouldDisplay(pile)
                        && GroundItemClumpLabelFormatter.format(pile).getString().equals("Grass Block x1"),
                "A single dropped item must also display its total label");
        GroundItemClumpService.setTotalCountForGameTest(pile, 512);
        ItemEntity vanillaSingle = new ItemEntity(level, pos.getX() + 1, pos.getY(), pos.getZ(),
                new ItemStack(Items.DIAMOND, 1));
        level.addFreshEntity(vanillaSingle);
        h.assertTrue(GroundItemClumpLabelFormatter.shouldDisplay(vanillaSingle)
                        && GroundItemClumpLabelFormatter.format(vanillaSingle).getString().equals("Diamond x1"),
                "A vanilla ItemEntity without clump attachment must use its ordinary stack count, including one");
        ItemEntity vanillaStack = new ItemEntity(level, pos.getX() + 2, pos.getY(), pos.getZ(),
                new ItemStack(Items.IRON_INGOT, 32));
        level.addFreshEntity(vanillaStack);
        h.assertTrue(GroundItemClumpLabelFormatter.shouldDisplay(vanillaStack)
                        && GroundItemClumpLabelFormatter.format(vanillaStack).getString().equals("Iron Ingot x32"),
                "A vanilla ItemEntity without clump attachment must display stack.getCount()");
        pile.setCustomName(Component.literal("Vanilla custom name"));
        Component customNamedLabel = GroundItemClumpLabelFormatter.format(pile);
        h.assertTrue(customNamedLabel != null && customNamedLabel.getString().equals("Grass Block x512")
                        && pile.getCustomName().getString().equals("Vanilla custom name"),
                "The separate clump label must not write, replace, or suppress the vanilla customName");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpRaycastRejectsItemsOccludedBySolidBlocks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        player.setYRot(0.0F);
        player.setXRot(0.0F);

        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY() + 1.5D,
                player.getZ() + 4.5D, new ItemStack(Items.DIAMOND, 64));
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 200);
        level.setBlock(new BlockPos(origin.getX(), origin.getY() + 2, origin.getZ() + 2),
                Blocks.STONE.defaultBlockState(), 3);

        h.assertTrue(GroundItemClumpRaycast.findTarget(level, player, 1.0F) == null,
                "A solid block hit at or before the ItemEntity intersection must reject the item label");
        h.assertTrue(!GroundItemClumpRaycast.isStrictlyVisible(2.0D, 4.0D, true)
                        && !GroundItemClumpRaycast.isStrictlyVisible(3.0D, 3.0D, true),
                "hitBlockDist <= hitItemDist must always be treated as occluded");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpRaycastFindsEveryVisibleItemWithin64Blocks(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        player.setYRot(90.0F);
        player.setXRot(0.0F);

        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY() + 1.5D,
                player.getZ() + 5.5D, new ItemStack(Items.DIAMOND, 64));
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 200);

        ItemEntity secondPile = new ItemEntity(level, player.getX() + 0.2D, player.getY() + 1.5D,
                player.getZ() + 6.5D, new ItemStack(Items.IRON_INGOT, 32));
        level.addFreshEntity(secondPile);
        List<ItemEntity> visible = GroundItemClumpRaycast.findTargets(level, player, 1.0F);
        h.assertTrue(visible.contains(pile) && visible.contains(secondPile) && visible.size() == 2,
                "Every unobstructed ItemEntity within 64 blocks must be labeled, not only the nearest one");
        h.assertTrue(GroundItemClumpRaycast.findTarget(level, player, 1.0F) == pile,
                "The nearest directly visible ItemEntity must remain the first raycast result");
        h.assertTrue(GroundItemClumpRaycast.isStrictlyVisible(0.0D, 64.0D, false),
                "An item at the 64-block endpoint is allowed when no block is hit");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpRaycastIncludes64BlocksRejectsBeyondAndKeepsTrackingSyncRange(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos origin = h.absolutePos(new BlockPos(1, 1, 1));
        ServerPlayer player = createSurvivalServerPlayer(h);
        player.setPos(origin.getX() + 0.5D, origin.getY() + 1.0D, origin.getZ() + 0.5D);
        Vec3 eyePos = player.getEyePosition(1.0F);

        ItemEntity at64 = new ItemEntity(level, eyePos.x,
                eyePos.y + GroundItemClumpRaycast.MAX_DISTANCE, eyePos.z, new ItemStack(Items.DIAMOND, 64));
        at64.setPos(at64.getX(), eyePos.y + GroundItemClumpRaycast.MAX_DISTANCE
                - at64.getBbHeight() * 0.5D, at64.getZ());
        ItemEntity beyond64 = new ItemEntity(level, eyePos.x,
                eyePos.y + GroundItemClumpRaycast.MAX_DISTANCE + 0.01D, eyePos.z,
                new ItemStack(Items.IRON_INGOT, 32));
        beyond64.setPos(beyond64.getX(), eyePos.y + GroundItemClumpRaycast.MAX_DISTANCE + 0.01D
                - beyond64.getBbHeight() * 0.5D, beyond64.getZ());
        level.getChunkAt(at64.blockPosition());
        level.getChunkAt(beyond64.blockPosition());
        // The target is directly overhead. Clear this ray column so the test guarantees
        // an unobstructed segment rather than depending on terrain above the test template.
        int rayX = (int) Math.floor(eyePos.x);
        int rayZ = (int) Math.floor(eyePos.z);
        for (int y = (int) Math.floor(eyePos.y); y <= (int) Math.ceil(eyePos.y + 65.0D); y++) {
            level.setBlock(new BlockPos(rayX, y, rayZ), Blocks.AIR.defaultBlockState(), 3);
        }
        boolean addedAt64 = level.addFreshEntity(at64);
        boolean addedBeyond64 = level.addFreshEntity(beyond64);
        double measuredDistance = eyePos.distanceTo(at64.position().add(
                0.0D, at64.getBbHeight() * 0.5D, 0.0D));
        AABB searchBounds = new AABB(eyePos, eyePos).inflate(GroundItemClumpRaycast.MAX_DISTANCE);
        boolean candidateLoaded = level.getEntitiesOfClass(ItemEntity.class, searchBounds).contains(at64);

        List<ItemEntity> visible = GroundItemClumpRaycast.findTargets(level, player, 1.0F);
        h.assertTrue(addedAt64 && addedBeyond64 && candidateLoaded && measuredDistance <= 64.0D + 1.0E-7D
                        && visible.contains(at64) && !visible.contains(beyond64),
                "A clear ItemEntity exactly 64.0 blocks from eyePos must be included and one beyond 64.0 rejected; "
                        + "addedAt64=" + addedAt64 + ", addedBeyond64=" + addedBeyond64
                        + ", candidateLoaded=" + candidateLoaded + ", measuredDistance=" + measuredDistance
                        + ", visible=" + visible.size() + ", eye=" + eyePos + ", target=" + at64.position());
        h.assertTrue(GroundItemClumpRaycast.isWithinRange(64.0D)
                        && !GroundItemClumpRaycast.isWithinRange(64.0001D),
                "The label distance boundary must be inclusive at 64.0 and strict beyond it");
        h.assertTrue(EntityTypes.ITEM.clientTrackingRange() * 16.0D >= GroundItemClumpRaycast.MAX_DISTANCE,
                "Vanilla ItemEntity tracking must cover the full 64-block label radius so initial/update clump payloads remain available");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpClientTotalCacheUpdatesAndCleansUp(GameTestHelper h) {
        GroundItemClumpClientCache.clear();
        GroundItemClumpClientCache.update(42, 200);
        h.assertTrue(Integer.valueOf(200).equals(GroundItemClumpClientCache.get(42)),
                "The client cache must accept the initial tracking payload total");
        GroundItemClumpClientCache.update(42, 300);
        h.assertTrue(Integer.valueOf(300).equals(GroundItemClumpClientCache.get(42)),
                "The client cache must replace its value when the server sends a changed total");
        GroundItemClumpClientCache.remove(42);
        h.assertTrue(GroundItemClumpClientCache.get(42) == null,
                "Entity unload/discard cleanup must remove the cached total");
        GroundItemClumpClientCache.update(42, 512);
        GroundItemClumpClientCache.update(42, 0);
        h.assertTrue(Integer.valueOf(0).equals(GroundItemClumpClientCache.get(42)),
                "A zero-total discard payload must suppress stale totals until unload cleanup");
        GroundItemClumpClientCache.remove(42);
        h.assertTrue(GroundItemClumpClientCache.get(42) == null,
                "Entity unload/discard cleanup must remove the zero-total cache entry");
        GroundItemClumpClientCache.clear();
        h.assertTrue(GroundItemClumpClientCache.sizeForGameTest() == 0,
                "Disconnect cleanup must clear all cached clump totals");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpsNeverMergeNonStackableSwords(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        BlockPos pos = h.absolutePos(new BlockPos(1, 1, 1));
        ItemEntity first = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.DIAMOND_SWORD));
        ItemEntity second = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(),
                new ItemStack(Items.DIAMOND_SWORD));
        first.setNoPickUpDelay();
        second.setNoPickUpDelay();
        level.addFreshEntity(first);
        level.addFreshEntity(second);

        GroundItemClumpService.mergeNearbyForGameTest(first);
        h.assertTrue(!first.isRemoved() && !second.isRemoved()
                        && GroundItemClumpService.totalCountForGameTest(first) == 1
                        && GroundItemClumpService.totalCountForGameTest(second) == 1,
                "Identical non-stackable swords must remain separate entities and retain their full count");
        first.playerTouch(player);
        h.assertTrue(first.isRemoved() && !second.isRemoved()
                        && countItem(player, Items.DIAMOND_SWORD) == 1,
                "Vanilla pickup must collect one intact sword without consuming or merging the second");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpPickupAcceptsFortyAndLeavesTwoHundredSixty(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        fillAllInventorySlots(player);
        player.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 24));
        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.DIAMOND, 64));
        pile.setNoPickUpDelay();
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 300);

        h.assertTrue(GroundItemClumpService.handlePlayerTouch(pile, player),
                "The clump pickup handler must own a 300-item partial pickup");
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64
                        && countItem(player, Items.DIAMOND) == 64,
                "Exactly 40 available inventory spaces must be filled");
        h.assertTrue(!pile.isRemoved() && GroundItemClumpService.totalCountForGameTest(pile) == 260
                        && pile.getItem().getCount() == 64,
                "The remaining 260 items must stay on the ground with a vanilla-valid visible stack");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpPickupWithFullInventoryKeepsAllItems(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = createSurvivalServerPlayer(h);
        fillAllInventorySlots(player);
        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.DIAMOND, 64));
        pile.setNoPickUpDelay();
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 300);

        h.assertTrue(GroundItemClumpService.handlePlayerTouch(pile, player),
                "The custom pickup handler must claim a full-inventory attempt");
        h.assertTrue(!pile.isRemoved() && GroundItemClumpService.totalCountForGameTest(pile) == 300
                        && pile.getItem().getCount() == 64,
                "A zero-capacity pickup must not discard the entity or lose any of its 300 items");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpHopperPickupPreservesRemainder(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos hopperPos = h.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(hopperPos, Blocks.HOPPER.defaultBlockState(), 3);
        Container hopper = (Container) level.getBlockEntity(hopperPos);
        h.assertTrue(hopper != null, "The GameTest must create a real vanilla Hopper container");

        ItemEntity pile = new ItemEntity(level, hopperPos.getX() + 0.5D, hopperPos.getY() + 1.0D,
                hopperPos.getZ() + 0.5D, new ItemStack(Items.DIAMOND, 64));
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 200);

        h.assertTrue(HopperBlockEntity.addItem(hopper, pile),
                "Vanilla Hopper item-entity extraction must accept the visible stack through the atomic clump hook");
        h.assertTrue(hopper.getItem(0).getCount() == 64,
                "The Hopper must receive the 64 items it actually accepted");
        h.assertTrue(!pile.isRemoved() && GroundItemClumpService.totalCountForGameTest(pile) == 136
                        && pile.getItem().getCount() == 64,
                "The remaining 136 items must stay in the ItemEntity after Hopper extraction");
        h.succeed();
    }

    @GameTest
    public void groundItemClumpPickupIsIsolatedBetweenTwoPlayers(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer first = createSurvivalServerPlayer(h);
        ServerPlayer second = createSurvivalServerPlayer(h);
        fillAllInventorySlots(first);
        first.getInventory().setItem(0, new ItemStack(Items.DIAMOND, 24));

        ItemEntity pile = new ItemEntity(level, first.getX(), first.getY(), first.getZ(),
                new ItemStack(Items.DIAMOND, 64));
        pile.setNoPickUpDelay();
        level.addFreshEntity(pile);
        GroundItemClumpService.setTotalCountForGameTest(pile, 300);

        GroundItemClumpService.handlePlayerTouch(pile, first);
        h.assertTrue(countItem(first, Items.DIAMOND) == 64
                        && countItem(second, Items.DIAMOND) == 0
                        && GroundItemClumpService.totalCountForGameTest(pile) == 260,
                "The first player's 40-item pickup must affect only that player's inventory and the shared ground remainder");
        GroundItemClumpService.handlePlayerTouch(pile, second);
        h.assertTrue(countItem(first, Items.DIAMOND) == 64
                        && countItem(second, Items.DIAMOND) == 260
                        && pile.isRemoved(),
                "The second player must receive only the remaining 260 items without duplicating the first player's pickup");
        h.succeed();
    }

    @GameTest
    public void hoardholdPickupFallsBackToVanillaSlotsWhenReserveIsFull(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        h.assertTrue(HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64)) == 64,
                "The active stack plus reserve must fill the Level 1 capacity before testing fallback");

        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.GLASS, 64));
        pile.setNoPickUpDelay();
        level.addFreshEntity(pile);
        HoardholdService.markEligibleDrop(pile);
        h.assertTrue(HoardholdService.handlePickup(player, pile),
                "Hoardhold must own a stackable pickup even when its reserve is full");
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64
                        && player.getInventory().getItem(1).getCount() == 64
                        && HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 64
                        && pile.isRemoved(),
                "When reserve is full, pickup must fall back to a second vanilla stack instead of rejecting Glass");
        h.succeed();
    }

    @GameTest
    public void hoardholdFullReserveAndFullInventoryLeavePickupOnGround(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        fillAllInventorySlots(player);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64));

        ItemEntity pile = new ItemEntity(level, player.getX(), player.getY(), player.getZ(),
                new ItemStack(Items.GLASS, 64));
        pile.setNoPickUpDelay();
        level.addFreshEntity(pile);
        HoardholdService.handlePickup(player, pile);
        h.assertTrue(!pile.isRemoved() && GroundItemClumpService.totalCountForGameTest(pile) == 64
                        && HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 64
                        && player.getInventory().getItem(0).getCount() == 64,
                "If both reserve and vanilla inventory are full, the entire unaccepted pickup must remain on the ground");
        h.succeed();
    }

    @GameTest
    public void hoardholdGenericInventoryAddFallsBackWhenReserveIsFull(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64));
        ItemStack incoming = new ItemStack(Items.GLASS, 64);
        boolean inserted = player.getInventory().add(incoming);
        h.assertTrue(inserted && incoming.isEmpty()
                        && player.getInventory().getItem(1).getCount() == 64
                        && HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 64,
                "Generic Inventory.add must use ordinary empty slots when Hoardhold reserve is at capacity");
        h.succeed();
    }

    @GameTest
    public void hoardholdLegacyOverstackMigratesWithoutChangingTotal(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 100));
        HoardholdService.onJoin(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64
                        && HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 36
                        && HoardholdService.inventoryCount(player, new ItemStack(Items.GLASS)) == 64
                        && HoardholdService.totalCount(player, new ItemStack(Items.GLASS)) == 100,
                "A legacy 100-count stack must migrate to a valid 64-count active stack plus 36 reserve without item loss");
        h.succeed();
    }

    @GameTest
    public void hoardholdLegacyOverstackRollsBackWhenNoDestinationCanAcceptExcess(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        fillAllInventorySlots(player);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 100));
        HoardholdService.onJoin(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 100
                        && HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 0,
                "If migration cannot place every excess item, it must restore the original stack and reserve unchanged");
        h.succeed();
    }

    @GameTest
    public void hoardholdInventoryMovesDoNotConsumeReserveButEmptyStackConsumptionRefills(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64));
        HoardholdService.onJoin(player);

        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 32));
        player.getInventory().setItem(1, new ItemStack(Items.GLASS, 32));
        HoardholdService.trackInventoryForGameTest(player);
        h.assertTrue(HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 64
                        && HoardholdService.inventoryCount(player, new ItemStack(Items.GLASS)) == 64,
                "Splitting or moving a stack between slots must leave the reserve unchanged");

        player.getInventory().setItem(0, ItemStack.EMPTY);
        player.getInventory().setItem(1, ItemStack.EMPTY);
        HoardholdService.trackInventoryForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64
                        && HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 0
                        && HoardholdService.totalCount(player, new ItemStack(Items.GLASS)) == 64,
                "Consuming the entire active stack must refill an empty vanilla slot from reserve without losing items");
        h.succeed();
    }

    @GameTest
    public void hoardholdIntentionalDropDoesNotConsumeReserve(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64));
        HoardholdService.onJoin(player);
        HoardholdService.markIntentionalDrop(player, new ItemStack(Items.GLASS, 1));
        player.getInventory().getItem(0).shrink(1);
        HoardholdService.trackInventoryForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 63
                        && HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 64,
                "An intentional player drop must not be mistaken for consumption and refilled from reserve");
        h.succeed();
    }

    @GameTest
    public void hoardholdPlayerDataKeepsEqualDrawersIndependentAndLegacyCountsIntact(GameTestHelper h) {
        ItemStack glass = new ItemStack(Items.GLASS);
        HoardholdPlayerData data = new HoardholdPlayerData(1, 0, List.of(
                new HoardholdPlayerData.Drawer(glass, 64),
                new HoardholdPlayerData.Drawer(glass, 96),
                new HoardholdPlayerData.Drawer(glass, 1024)));
        h.assertTrue(data.drawers().size() == 3,
                "Equal item/component drawers must remain independent instead of being merged");
        h.assertTrue(data.drawers().stream().mapToInt(HoardholdPlayerData.Drawer::count).sum() == 1184,
                "Legacy reserve counts above the current level capacity must be preserved without clamping");
        h.assertTrue(!data.drawers().get(0).id().equals(data.drawers().get(1).id()),
                "Each reserve drawer must receive a distinct persistent identity");
        h.succeed();
    }

    @GameTest
    public void hoardholdPartialConsumptionRefillsOnlyTheObservedAmount(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64));
        HoardholdService.onJoin(player);

        player.getInventory().getItem(0).shrink(20);
        HoardholdService.trackInventoryForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64,
                "A partial consumption must refill the active stack only by the observed decrease");
        h.assertTrue(HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 44,
                "Exactly 20 reserve items must be removed after successful insertion");
        h.succeed();
    }

    @GameTest
    public void hoardholdSplitMoveAndSwapDoNotWithdrawReserve(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64));
        HoardholdService.onJoin(player);

        player.getInventory().setItem(1, new ItemStack(Items.GLASS, 24));
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 40));
        HoardholdService.trackInventoryForGameTest(player);
        ItemStack first = player.getInventory().getItem(0);
        player.getInventory().setItem(0, player.getInventory().getItem(1));
        player.getInventory().setItem(1, first);
        HoardholdService.trackInventoryForGameTest(player);
        h.assertTrue(HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 64
                        && HoardholdService.inventoryCount(player, new ItemStack(Items.GLASS)) == 64,
                "Split, slot movement and swap must preserve the aggregate item count and reserve");
        h.succeed();
    }

    @GameTest
    public void hoardholdFullInventoryDoesNotSpendReserveDuringRefill(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        fillAllInventorySlots(player);
        player.getInventory().setItem(0, new ItemStack(Items.GLASS, 64));
        HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.GLASS, 64));
        HoardholdService.onJoin(player);

        player.getInventory().getItem(0).shrink(12);
        player.getInventory().setItem(0, new ItemStack(Items.STONE, 64));
        HoardholdService.trackInventoryForGameTest(player);
        h.assertTrue(HoardholdService.storedCount(player, new ItemStack(Items.GLASS)) == 64
                        && countItem(player, Items.GLASS) == 0,
                "When all destination slots are occupied by other items, refill must leave every reserve item untouched");
        h.succeed();
    }

    private static int countItem(ServerPlayer player, net.minecraft.world.item.Item item) {
        int total = 0;
        for (int slot = 0; slot < 36; slot++) {
            ItemStack stack = player.getInventory().getItem(slot);
            if (stack.is(item)) total += stack.getCount();
        }
        return total;
    }

    private static void attachTestConnection(ServerPlayer player) {
        try {
            Connection connection = new Connection(PacketFlow.SERVERBOUND);
            CommonListenerCookie cookie = CommonListenerCookie.createInitial(player.getGameProfile(), false);
            ServerGamePacketListenerImpl listener = new ServerGamePacketListenerImpl(
                    player.level().getServer(), connection, player, cookie);
            Field connectionField = ServerPlayer.class.getDeclaredField("connection");
            connectionField.setAccessible(true);
            connectionField.set(player, listener);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to attach a packet listener to the Hoardhold GameTest player", exception);
        }
    }

    private static ServerPlayer createSurvivalServerPlayer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        ServerPlayer player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "ArcaneVaultHoardholdGameTest"),
                ClientInformation.createDefault());
        try {
            Field playerModeField = ServerPlayer.class.getDeclaredField("gameMode");
            playerModeField.setAccessible(true);
            Object playerMode = playerModeField.get(player);
            Field modeField = ServerPlayerGameMode.class.getDeclaredField("gameModeForPlayer");
            modeField.setAccessible(true);
            modeField.set(playerMode, GameType.SURVIVAL);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Unable to configure survival Hoardhold GameTest player", exception);
        }
        player.getAbilities().instabuild = false;
        player.getAbilities().mayBuild = true;
        attachTestConnection(player);
        return player;
    }

    private static int countEmptyInventorySlots(ServerPlayer player) {
        int empty = 0;
        for (ItemStack stack : player.getInventory().getNonEquipmentItems()) {
            if (stack.isEmpty()) empty++;
        }
        for (EquipmentSlot slot : List.of(EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
                EquipmentSlot.FEET, EquipmentSlot.OFFHAND, EquipmentSlot.BODY, EquipmentSlot.SADDLE)) {
            if (player.getItemBySlot(slot).isEmpty()) empty++;
        }
        return empty;
    }

    private static void fillAllInventorySlots(ServerPlayer player) {
        var main = player.getInventory().getNonEquipmentItems();
        for (int slot = 0; slot < main.size(); slot++) {
            main.set(slot, new ItemStack(Items.STONE, Items.STONE.getDefaultInstance().getMaxStackSize()));
        }
        player.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.DIAMOND_HELMET));
        player.setItemSlot(EquipmentSlot.CHEST, new ItemStack(Items.DIAMOND_CHESTPLATE));
        player.setItemSlot(EquipmentSlot.LEGS, new ItemStack(Items.DIAMOND_LEGGINGS));
        player.setItemSlot(EquipmentSlot.FEET, new ItemStack(Items.DIAMOND_BOOTS));
        player.setItemSlot(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        player.setItemSlot(EquipmentSlot.BODY, new ItemStack(Items.WOLF_ARMOR));
        player.setItemSlot(EquipmentSlot.SADDLE, new ItemStack(Items.SADDLE));
    }

    private static void completeTalent(ServerPlayer player, GameTestHelper h, String name) {
        var holder = h.getLevel().getServer().getAdvancements().get(
                Identifier.fromNamespaceAndPath("arcanevault", "talent_tree/skill/utility/" + name));
        if (holder == null) throw new AssertionError("Missing utility advancement: " + name);
        for (String criterion : holder.value().criteria().keySet()) player.getAdvancements().award(holder, criterion);
    }
    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
