package com.usuup.arcanevault;

import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.ProblemReporter;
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
    public void hoardholdPickupCapturesOnlyTaggedTalentMaterialOverflow(GameTestHelper h) {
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
                "Hoardhold must capture only its 128-item capacity and leave the 384-item remainder on the ground; removed="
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
    public void hoardholdTwoDrawersCapAtLevelCapacityAndRefillInventory(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        HoardholdService.setProgressForGameTest(player, 1, 128);
        int first = HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.RAW_IRON, 64));
        int second = HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.OAK_LOG, 64));
        int third = HoardholdService.storeOverflowForGameTest(player, new ItemStack(Items.DIAMOND, 64));
        h.assertTrue(first == 64 && second == 64 && third == 0,
                "Two drawers must accept two component-identical material types and reject a third type");
        h.assertTrue(HoardholdService.storedCount(player) == 128,
                "The two drawers must share the active 128-item capacity");

        fillAllInventorySlots(player);
        player.getInventory().setItem(0, new ItemStack(Items.RAW_IRON,
                Items.RAW_IRON.getDefaultInstance().getMaxStackSize() - 1));
        HoardholdService.refillForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64,
                "A newly opened inventory slot must refill from Hoardhold automatically");
        h.assertTrue(HoardholdService.storedCount(player) < 128,
                "Refilling inventory must decrement the matching drawer count");

        player.getInventory().getItem(0).shrink(1);
        HoardholdService.refillForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).getCount() == 64,
                "Consumed material must be replenished from its drawer");

        int storedBeforeMove = HoardholdService.storedCount(player);
        player.getInventory().setItem(0, ItemStack.EMPTY);
        HoardholdService.refillForGameTest(player);
        h.assertTrue(player.getInventory().getItem(0).is(Items.RAW_IRON)
                        && player.getInventory().getItem(0).getCount() > 0
                        && player.getInventory().getItem(0).getCount() <= player.getInventory().getItem(0).getMaxStackSize()
                        && HoardholdService.storedCount(player) < storedBeforeMove,
                "A moved or discarded stack must be replenished automatically");
        h.assertTrue(HoardholdService.getData(player).drawers().stream().allMatch(drawer ->
                        drawer.item().getCount() >= 1
                                && drawer.item().getCount() <= drawer.item().getMaxStackSize()),
                "Drawer template ItemStacks must always have valid vanilla counts");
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
    public void hoardholdRequirementPanelFormatsNextLevelProgress(GameTestHelper h) {
        HoardholdProgressPayload progress = new HoardholdProgressPayload(
                0, 64, 1, false, false, false, false, 0, 0);
        String text = TalentNodeTooltipFormatter.formatHoardholdRequirements(progress).stream()
                .map(Component::getString).reduce("", (a, b) -> a + "\n" + b);
        h.assertTrue(text.contains("1/2") && text.contains("64/128"),
                "The Left Ctrl requirement panel must show each next-level requirement as X/N");
        TalentNodeInfoPanelLayout.Bounds bounds = TalentNodeInfoPanelLayout.compute(10, 20, 320, 240);
        h.assertTrue(bounds.panelRight() == 10 + 320 - TalentNodeInfoPanelLayout.OUTER_MARGIN
                        && bounds.panelBottom() == 20 + 240 - TalentNodeInfoPanelLayout.OUTER_MARGIN,
                "The scrollable information panel must remain anchored to the inner canvas lower-right corner");
        h.succeed();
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
