package com.usuup.arcanevault;
import java.lang.reflect.Method;
import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
public final class OathstrikeGameTests implements CustomTestMethodInvoker {
 @GameTest public void oathstrikeRegistrySupportsTenLevels(GameTestHelper h){Holder<Enchantment> e=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);ItemStack s=new ItemStack(Items.DIAMOND_SWORD);ItemEnchantments.Mutable m=new ItemEnchantments.Mutable(s.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));m.set(e,10);s.set(DataComponents.ENCHANTMENTS,m.toImmutable());h.assertTrue(OathstrikeEnchantment.getLevel(s)==10,"Oathstrike max level is 10");h.succeed();}
 @GameTest public void parryWindowIsThreeTicks(GameTestHelper h){h.assertTrue(OathstrikeService.isWithinParryWindow(103,100),"Parry accepts +3 ticks");h.assertTrue(!OathstrikeService.isWithinParryWindow(104,100),"Parry rejects +4 ticks");h.assertTrue(!OathstrikeService.isWithinParryWindow(99,100),"Parry rejects earlier hit");h.succeed();}
 @GameTest public void parryCooldownIsHalfSwordRecharge(GameTestHelper h){h.assertTrue(OathstrikeService.getParryCooldownTicks(1.6D)==7,"Sword speed 1.6 gives 7 ticks");h.assertTrue(OathstrikeService.getParryCooldownTicks(0.0D)==1,"Invalid speed minimum");h.succeed();}
 @GameTest public void strikeCriticalChanceIsSeventyFivePercent(GameTestHelper h){h.assertTrue(OathstrikeService.rollStrikeCritical(0.0F),"Zero roll triggers");h.assertTrue(OathstrikeService.rollStrikeCritical(0.7499F),"Below .75 triggers");h.assertTrue(!OathstrikeService.rollStrikeCritical(0.75F),"At .75 fails");h.assertTrue(!OathstrikeService.rollStrikeCritical(1.0F),"At 1.0 fails");h.succeed();}
 @GameTest public void strikeCriticalAddsTwoTimesSwordBaseDamage(GameTestHelper h){h.assertTrue(Math.abs(OathstrikeService.getStrikeCriticalBonus(7.0F)-14.0F)<0.001F,"Strike bonus is 200%");h.assertTrue(OathstrikeService.getStrikeCriticalBonus(0.0F)==0.0F,"Zero base damage yields zero bonus");h.succeed();}
 @GameTest public void lungeTimingWindowUsesTwoTickTolerance(GameTestHelper h){h.assertTrue(OathstrikeService.isLungeTimingSuccess(10,12.0F),"Two ticks early accepted");h.assertTrue(OathstrikeService.isLungeTimingSuccess(14,12.0F),"Two ticks late accepted");h.assertTrue(!OathstrikeService.isLungeTimingSuccess(9,12.0F),"Three ticks early miss");h.assertTrue(!OathstrikeService.isLungeTimingSuccess(15,12.0F),"Three ticks late miss");h.succeed();}
 @GameTest public void lungeStreakResetsOnMiss(GameTestHelper h){h.assertTrue(OathstrikeService.getLungeStreak(12,true)==13,"Success increments streak");h.assertTrue(OathstrikeService.getLungeStreak(12,false)==0,"Miss resets streak");h.succeed();}
 @Override public void invokeTestMethod(GameTestHelper h,Method m)throws ReflectiveOperationException{m.invoke(this,h);}
}
