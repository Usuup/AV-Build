package com.usuup.arcanevault;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
public final class OathstrikeGameTests implements CustomTestMethodInvoker {
 @GameTest public void oathstrikeRegistrySupportsTenLevels(GameTestHelper h){
  Holder<Enchantment> e=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  ItemStack sword=new ItemStack(Items.DIAMOND_SWORD);
  ItemEnchantments.Mutable m=new ItemEnchantments.Mutable(sword.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));
  m.set(e,OathstrikeEnchantment.MAX_LEVEL); sword.set(DataComponents.ENCHANTMENTS,m.toImmutable());
  h.assertTrue(OathstrikeEnchantment.getLevel(sword)==10,"Oathstrike must read its maximum level of 10"); h.succeed();
 }
 @GameTest public void oathstrikeIsExcludedFromPenchantMenuAndProgression(GameTestHelper h){
  Holder<Enchantment> e=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);
  TagKey<Enchantment> disabled=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","disabled"));
  TagKey<Enchantment> noLeveling=TagKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath("penchant","no_leveling"));
  h.assertTrue(e.is(disabled),"Oathstrike must be hidden from Penchant's enchantment menu");
  h.assertTrue(e.is(noLeveling),"Oathstrike must not gain Penchant progression");
  h.assertTrue(e.value().getMaxLevel()==OathstrikeEnchantment.MAX_LEVEL,"Oathstrike must remain registered with its own Level X cap");
  h.succeed();
 }
 @GameTest public void parryWindowIsThreeTicks(GameTestHelper h){
  h.assertTrue(OathstrikeService.isWithinParryWindow(103,100),"Parry accepts a hit at +3 ticks");
  h.assertTrue(!OathstrikeService.isWithinParryWindow(104,100),"Parry rejects a hit at +4 ticks");
  h.assertTrue(!OathstrikeService.isWithinParryWindow(99,100),"Parry rejects a hit before input"); h.succeed();
 }
 @GameTest public void parryCooldownIsHalfSwordRecharge(GameTestHelper h){
  h.assertTrue(OathstrikeService.getParryCooldownTicks(1.6D)==7,"Sword speed 1.6 has a 7-tick rounded half recharge");
  h.assertTrue(OathstrikeService.getParryCooldownTicks(0.0D)==1,"Invalid attack speed has a safe minimum cooldown"); h.succeed();
 }

 @GameTest public void strikeCriticalChanceIsSeventyFivePercent(GameTestHelper h){
  h.assertTrue(OathstrikeService.rollStrikeCritical(0.0F),"Zero roll should trigger Strike Critical");
  h.assertTrue(OathstrikeService.rollStrikeCritical(0.7499F),"Roll below 0.75 should trigger Strike Critical");
  h.assertTrue(!OathstrikeService.rollStrikeCritical(0.75F),"Roll at 0.75 should not trigger Strike Critical");
  h.assertTrue(!OathstrikeService.rollStrikeCritical(1.0F),"Roll at 1.0 should not trigger Strike Critical"); h.succeed();
 }
 @GameTest public void strikeCriticalAddsTwoTimesSwordBaseDamage(GameTestHelper h){
  h.assertTrue(Math.abs(OathstrikeService.getStrikeCriticalBonus(7.0F)-14.0F)<0.001F,"Strike Critical bonus is 200% of sword base damage");
  h.assertTrue(OathstrikeService.getStrikeCriticalBonus(0.0F)==0.0F,"Zero base damage must not create bonus damage"); h.succeed();
 }

 @GameTest public void lungeTimingWindowUsesTwoTickTolerance(GameTestHelper h){
  h.assertTrue(OathstrikeService.isLungeTimingSuccess(10,12.0F),"Two ticks early should be accepted");
  h.assertTrue(OathstrikeService.isLungeTimingSuccess(14,12.0F),"Two ticks late should be accepted");
  h.assertTrue(!OathstrikeService.isLungeTimingSuccess(9,12.0F),"Three ticks early should miss");
  h.assertTrue(!OathstrikeService.isLungeTimingSuccess(15,12.0F),"Three ticks late should miss");h.succeed();
 }
 @GameTest public void lungeChargesStartFullAndRespectUseDelay(GameTestHelper h){
  OathstrikeService.LungeChargeState state=new OathstrikeService.LungeChargeState();
  h.assertTrue(state.charges()==3,"Lunge starts with three charges");
  h.assertTrue(state.canUse(100),"First Lunge is immediately available");
  state.consume(100);
  h.assertTrue(state.charges()==2,"A successful Lunge consumes one charge");
  h.assertTrue(!state.canUse(109),"Lunge cannot be reused before ten ticks");
  h.assertTrue(state.canUse(110),"Lunge becomes usable after ten ticks");
  h.succeed();
 }
 @GameTest public void lungeChargesRechargeOneEveryThirtyTicks(GameTestHelper h){
  OathstrikeService.LungeChargeState state=new OathstrikeService.LungeChargeState();
  state.consume(100);state.consume(110);state.consume(120);
  h.assertTrue(state.charges()==0,"Three successful Lunges consume all charges");
  state.update(129);h.assertTrue(state.charges()==0,"No charge returns before thirty ticks");
  state.update(130);h.assertTrue(state.charges()==1,"One charge returns after thirty ticks");
  state.update(160);h.assertTrue(state.charges()==2,"A second charge returns thirty ticks later");
  state.update(190);h.assertTrue(state.charges()==3,"The third charge returns after another thirty ticks");
  h.succeed();
 }
 @GameTest public void lungeStreakResetsOnMiss(GameTestHelper h){
  h.assertTrue(OathstrikeService.getLungeStreak(12,true)==13,"Successful Lunge increments streak");
  h.assertTrue(OathstrikeService.getLungeStreak(12,false)==0,"Miss resets current streak");h.succeed();
 }

 @GameTest public void whirlwindDamageAndReachScaleWithSweepingEdge(GameTestHelper h){
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindDamage(10.0F,0)-6.0F)<0.001F,"Base Whirlwind damage is 60 percent");
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindDamage(10.0F,1)-9.0F)<0.001F,"Sweeping Edge I increases damage");
  h.assertTrue(Math.abs(OathstrikeService.getWhirlwindRadius(2)-4.0D)<0.001D,"Sweeping Edge II adds reach");h.succeed();
 }
 @GameTest public void samsaraRequiresFullKarmaLowHealthAndReadyCooldown(GameTestHelper h){
  h.assertTrue(OathstrikeService.isSamsaraReady(2.0F,20.0F,100,100,100),"At 10 percent with 100 Karma and ready cooldown triggers");
  h.assertTrue(!OathstrikeService.isSamsaraReady(5.0F,20.0F,100,100,100),"Above 20 percent does not trigger");
  h.assertTrue(!OathstrikeService.isSamsaraReady(2.0F,20.0F,99,100,100),"Less than 100 Karma does not trigger");
  h.assertTrue(!OathstrikeService.isSamsaraReady(2.0F,20.0F,100,99,100),"Cooldown blocks trigger");h.succeed();
 }
 @GameTest public void karmaIsClampedToOneHundred(GameTestHelper h){
  h.assertTrue(OathstrikeService.capKarma(99,2)==100,"Karma cannot exceed 100");
  h.assertTrue(OathstrikeService.capKarma(1,-5)==0,"Karma cannot fall below zero");h.succeed();
 }
 @Override public void invokeTestMethod(GameTestHelper h,Method m)throws ReflectiveOperationException{m.invoke(this,h);}
}
