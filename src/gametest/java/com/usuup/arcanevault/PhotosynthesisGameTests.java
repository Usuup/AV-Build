package com.usuup.arcanevault;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.gametest.framework.GameTestHelper;
public final class PhotosynthesisGameTests implements CustomTestMethodInvoker {
    @GameTest
    public void photosynthesisRequiresRiftvaultOneAndEnablesPersistentWorldGrowth(GameTestHelper h) {
        PhotosynthesisWorldData.resetForGameTest(h.getLevel().getServer());
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        h.assertTrue(PhotosynthesisService.scaleCropGrowthSpeed(1.0F, h.getLevel()) == 1.0F,
                "Crop growth speed must remain vanilla before Photosynthesis is unlocked");
        h.assertTrue(RiftvaultService.getLevel(player) == 0, "Fresh player begins without Riftvault");
        h.assertTrue(!PhotosynthesisService.unlock(player), "Photosynthesis must reject unlock before Riftvault I");
        h.assertTrue(!PhotosynthesisWorldData.isEnabled(h.getLevel().getServer()),
                "Rejected unlock must not enable global crop growth");
        h.assertTrue(RiftvaultService.unlock(player, 1), "Riftvault I fixture unlock must succeed");
        h.assertTrue(PhotosynthesisService.unlock(player), "Photosynthesis unlock must succeed after Riftvault I");
        h.assertTrue(PhotosynthesisService.isUnlocked(player), "Photosynthesis Advancement must be awarded");
        h.assertTrue(PhotosynthesisWorldData.isEnabled(h.getLevel().getServer()),
                "Photosynthesis must permanently enable world-wide crop growth");
        h.assertTrue(Math.abs(PhotosynthesisService.scaleCropGrowthSpeed(1.0F, h.getLevel()) - 1.4F) < 0.0001F,
                "Photosynthesis must multiply vanilla crop growth speed by exactly 1.4");
        h.assertTrue(!PhotosynthesisService.unlock(player), "Photosynthesis must not be awarded twice");
        h.succeed();
    }
    @GameTest
    public void photosynthesisRepairsHeldItemAndArmorAndHealsWithoutHelmet(GameTestHelper h) {
        ServerPlayer player = h.makeMockServerPlayerInLevel();
        h.assertTrue(RiftvaultService.unlock(player, 1), "Riftvault I fixture unlock must succeed");
        h.assertTrue(PhotosynthesisService.unlock(player), "Photosynthesis fixture unlock must succeed");
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD); sword.setDamageValue(100);
        ItemStack chestplate = new ItemStack(Items.IRON_CHESTPLATE); chestplate.setDamageValue(100);
        player.setItemSlot(EquipmentSlot.MAINHAND, sword);
        player.setItemSlot(EquipmentSlot.CHEST, chestplate);
        player.setItemSlot(EquipmentSlot.HEAD, ItemStack.EMPTY);
        player.setHealth(10.0F);
        int swordRepair = PhotosynthesisService.repairAmountForGameTest(sword);
        int chestRepair = PhotosynthesisService.repairAmountForGameTest(chestplate);
        for (int tick=0; tick<PhotosynthesisService.SUNLIGHT_INTERVAL_TICKS; tick++)
            PhotosynthesisService.tickPlayerForGameTest(player, true);
        h.assertTrue(sword.getDamageValue()==100-swordRepair, "Main-hand item must recover 5% max durability");
        h.assertTrue(chestplate.getDamageValue()==100-chestRepair, "Armor must recover 5% max durability");
        h.assertTrue(player.getHealth()==12.0F, "No-helmet player must recover exactly one heart");
        h.succeed();
    }
    @GameTest
    public void photosynthesisHelmetBlocksHealingButNotEquipmentRepair(GameTestHelper h) {
        ServerPlayer player=h.makeMockServerPlayerInLevel();
        h.assertTrue(RiftvaultService.unlock(player,1),"Riftvault I fixture unlock must succeed");
        h.assertTrue(PhotosynthesisService.unlock(player),"Photosynthesis fixture unlock must succeed");
        ItemStack helmet=new ItemStack(Items.IRON_HELMET); helmet.setDamageValue(50);
        player.setItemSlot(EquipmentSlot.HEAD,helmet); player.setHealth(10.0F);
        for(int tick=0;tick<PhotosynthesisService.SUNLIGHT_INTERVAL_TICKS;tick++)
            PhotosynthesisService.tickPlayerForGameTest(player,true);
        h.assertTrue(helmet.getDamageValue()<50,"Helmet durability must still recover in sunlight");
        h.assertTrue(player.getHealth()==10.0F,"Any helmet must suppress Photosynthesis healing");
        h.succeed();
    }
    @GameTest
    public void photosynthesisSunlightTimerResetsWhenExposureStops(GameTestHelper h) {
        ServerPlayer player=h.makeMockServerPlayerInLevel();
        h.assertTrue(RiftvaultService.unlock(player,1),"Riftvault I fixture unlock must succeed");
        h.assertTrue(PhotosynthesisService.unlock(player),"Photosynthesis fixture unlock must succeed");
        player.setHealth(10.0F);
        for(int tick=0;tick<PhotosynthesisService.SUNLIGHT_INTERVAL_TICKS-1;tick++)
            PhotosynthesisService.tickPlayerForGameTest(player,true);
        PhotosynthesisService.tickPlayerForGameTest(player,false);
        PhotosynthesisService.tickPlayerForGameTest(player,true);
        h.assertTrue(player.getHealth()==10.0F,"Leaving direct sunlight must reset the 30-second timer");
        h.succeed();
    }
    @Override
    public void invokeTestMethod(GameTestHelper helper, Method method) throws ReflectiveOperationException {
        method.invoke(this, helper);
    }
}
