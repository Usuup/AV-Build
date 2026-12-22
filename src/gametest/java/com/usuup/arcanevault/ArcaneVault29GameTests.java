package com.usuup.arcanevault;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
public final class ArcaneVault29GameTests implements CustomTestMethodInvoker {

 @GameTest public void enchantedBookLootProfilesAndEnchantmentEligibility(GameTestHelper h){
  float glow=ArcaneVaultBuildProfile.isTestProfile()?1.0F:0.50F;
  float echo=ArcaneVaultBuildProfile.isTestProfile()?1.0F:0.55F;
  float bastion=ArcaneVaultBuildProfile.isTestProfile()?1.0F:0.90F;
  h.assertTrue(Math.abs(ArcaneVaultBuildProfile.glowcapLootChance()-glow)<1.0E-6F,"Glowcap loot chance must match release/test profile");
  h.assertTrue(Math.abs(ArcaneVaultBuildProfile.echolocatorLootChance()-echo)<1.0E-6F,"Echolocator loot chance must match release/test profile");
  h.assertTrue(Math.abs(ArcaneVaultBuildProfile.bastionLootChance()-bastion)<1.0E-6F,"Bastion loot chance must match release/test profile");
  var registry=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
  TagKey<Enchantment> lootBooks=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","on_random_loot_books"));
  for(String name:new String[]{"glowcap","echolocator","bastion"}){
   var key=ResourceKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("arcanevault",name));
   var holder=registry.getOrThrow(key);
   h.assertTrue(holder.is(lootBooks),name+" must be in Penchant random enchanted-book loot tag");
   h.assertTrue(holder.is(EnchantmentTags.NON_TREASURE),name+" must remain non-treasure and eligible for vanilla enchanting-table rolls");
   if(name.equals("bastion"))h.assertTrue(holder.value().getMaxLevel()==5,"Bastion registry maximum level must be V");
  }
  var magnetismKey=ResourceKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("arcanevault","magnetism"));
  h.assertTrue(registry.get(magnetismKey).isEmpty(),"Magnetism must remain a Talent, not a registered enchantment");
  h.succeed();
 }

 @GameTest public void glowcapThresholdAndCost(GameTestHelper h){
  h.assertTrue(GlowcapService.isDark(0),"Glowcap works at light 0");h.assertTrue(GlowcapService.isDark(7),"Glowcap works through light 7");
  h.assertTrue(!GlowcapService.isDark(8),"Glowcap pauses at light 8");h.assertTrue(GlowcapService.COST_INTERVAL_TICKS==2400,"One Leyline XP per 120 seconds");
  h.assertTrue(GlowcapService.LIGHT_LEVEL==14,"Glowcap light level is 14");h.succeed();
 }
 @GameTest public void echolocatorRangeAndHostileCategory(GameTestHelper h){
  ServerPlayer p=h.makeMockServerPlayerInLevel();var hostile=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  h.assertTrue(hostile!=null&&hostile instanceof Enemy,"Husks are hostile");h.assertTrue(EcholocatorService.classify(hostile)==EcholocatorService.HOSTILE,"Hostiles use red");
  h.assertTrue(EcholocatorService.RANGE==24.0D,"Radar range is reduced to 24 blocks");
  var second=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  h.assertTrue(second!=null,"Second test Husk is created");
  hostile.setPos(p.getX()+3.0D,p.getY(),p.getZ());
  second.setPos(p.getX()+4.0D,p.getY(),p.getZ());
  h.getLevel().addFreshEntity(hostile);h.getLevel().addFreshEntity(second);
  var contacts=EcholocatorService.scan(p);
  h.assertTrue(contacts.size()>=2,"Nearby mobs remain separate contacts instead of being clustered");
  h.assertTrue(contacts.stream().filter(c->c.count()==1).count()>=2,"Each mob contact has an independent marker");
  h.succeed();
 }
 @GameTest public void echolocatorSeparatesSurfaceAndCaveContacts(GameTestHelper h){
  ServerPlayer p=h.makeMockServerPlayerInLevel();p.setPos(2.0D,2.0D,2.0D);
  for(int x=0;x<=5;x++)for(int z=0;z<=5;z++)h.getLevel().setBlock(new BlockPos(x,12,z),Blocks.STONE.defaultBlockState(),3);
  var caveTarget=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  var surfaceTarget=EntityTypes.HUSK.create(h.getLevel(),EntitySpawnReason.EVENT);
  h.assertTrue(caveTarget!=null&&surfaceTarget!=null,"Both layer test targets are created");
  caveTarget.setPos(4.0D,2.0D,2.0D);surfaceTarget.setPos(8.0D,2.0D,2.0D);
  h.getLevel().addFreshEntity(caveTarget);h.getLevel().addFreshEntity(surfaceTarget);
  var contacts=EcholocatorService.scan(p);
  h.assertTrue(contacts.stream().anyMatch(c->Math.abs(c.x()-caveTarget.getX())<0.01D),"Cave player detects targets in the same cave layer");
  h.assertTrue(contacts.stream().noneMatch(c->Math.abs(c.x()-surfaceTarget.getX())<0.01D),"Cave player does not detect surface targets");
  h.succeed();
 }
 @GameTest public void bastionPostMitigationMath(GameTestHelper h){
  float[] rates={0.0F,0.25F,0.30F,0.45F,0.55F,0.75F};
  for(int level=1;level<=5;level++){
   h.assertTrue(Math.abs(BastionEnchantment.rate(level)-rates[level])<1.0E-6F,"Bastion level "+level+" rate");
   float incoming=8.0F;float reduced=BastionEnchantment.reduceAmount(incoming,level);float prevented=incoming-reduced;
   h.assertTrue(Math.abs(reduced-incoming*(1.0F-rates[level]))<1.0E-6F,"Bastion level "+level+" damage reduction");
   h.assertTrue(BastionEnchantment.healingFor(incoming,reduced,level)==(float)Math.ceil(prevented*rates[level]),"Bastion level "+level+" prevented-damage healing");
  }
  h.assertTrue(BastionEnchantment.healingFor(2.0F,BastionEnchantment.reduceAmount(2.0F,1),1)==0.0F,"Less than one prevented damage does not heal");
  h.assertTrue(BastionEnchantment.healingFor(4.0F,BastionEnchantment.reduceAmount(4.0F,1),1)==1.0F,"One prevented damage reaches the healing threshold");
  h.succeed();
 }
   @GameTest public void magnetismPoleLootProfileAndTableTargetsAreCorrect(GameTestHelper h){
    float expected=ArcaneVaultBuildProfile.isTestProfile()?1.0F:0.30F;
    h.assertTrue(Math.abs(ArcaneVaultBuildProfile.magnetismCrimsonPoleDropChance()-expected)<1.0E-6F,"Crimson Pole drop chance must match the active profile");
    h.assertTrue(Math.abs(ArcaneVaultBuildProfile.magnetismAzurePoleDropChance()-expected)<1.0E-6F,"Azure Pole drop chance must match the active profile");
    h.assertTrue(MagnetismLoot.isTrialChamberContainerTable(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft","chests/trial_chambers/reward")),"Trial Chambers reward table must receive Pole drops");
    h.assertTrue(MagnetismLoot.isTrialChamberContainerTable(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft","chests/trial_chambers/chests/entrance")),"Trial Chambers chest tables must receive Pole drops");
    h.assertTrue(!MagnetismLoot.isTrialChamberContainerTable(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft","chests/trial_chambers/chests/flower_pot")),"Decorative pot tables must not receive Pole drops");
    h.assertTrue(MagnetismItems.CRIMSON_POLE!=null&&MagnetismItems.AZURE_POLE!=null,"Both Pole items must be registered");
    h.succeed();
  }

@GameTest public void magnetismUnlockAndManualDropExclusion(GameTestHelper h){
  ServerPlayer p=h.makeMockServerPlayerInLevel();h.assertTrue(!MagnetismService.hasMagnet(p),"Requires Magnet in inventory");
  ItemStack magnet=new ItemStack(MagnetismItems.MAGNET);p.getInventory().setItem(0,magnet);
  h.assertTrue(MagnetismService.hasMagnet(p),"Magnet satisfies requirement");h.assertTrue(MagnetismService.unlock(p),"Node unlocks");
  h.assertTrue(MagnetismService.isActive(p),"Talent stays active while carrying Magnet");h.assertTrue(!magnet.isEmpty(),"Magnet is not consumed");
  ItemEntity item=new ItemEntity(h.getLevel(),2,2,2,new ItemStack(Items.DIAMOND));MagnetismService.markManualDrop(item);
  h.assertTrue(MagnetismService.isManualDrop(item),"Manually dropped items are excluded from Magnetism attraction");
  h.assertTrue(MagnetismService.getXpFollowRange()==9.5D,"XP range is vanilla eight plus 1.5");h.succeed();
 }
 @Override public void invokeTestMethod(GameTestHelper helper,Method method)throws ReflectiveOperationException{method.invoke(this,helper);}
}
