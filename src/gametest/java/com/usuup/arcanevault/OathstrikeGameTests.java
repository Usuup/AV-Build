package com.usuup.arcanevault;
import java.lang.reflect.Method; import net.fabricmc.fabric.api.gametest.v1.CustomTestMethodInvoker; import net.fabricmc.fabric.api.gametest.v1.GameTest; import net.minecraft.core.Holder; import net.minecraft.core.component.DataComponents; import net.minecraft.core.registries.Registries; import net.minecraft.gametest.framework.GameTestHelper; import net.minecraft.world.item.ItemStack; import net.minecraft.world.item.Items; import net.minecraft.world.item.enchantment.Enchantment; import net.minecraft.world.item.enchantment.ItemEnchantments;
public final class OathstrikeGameTests implements CustomTestMethodInvoker {
 @GameTest public void oathstrikeRegistrySupportsTenLevels(GameTestHelper h){Holder<Enchantment> e=h.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(OathstrikeEnchantment.KEY);ItemStack s=new ItemStack(Items.DIAMOND_SWORD);ItemEnchantments.Mutable m=new ItemEnchantments.Mutable(s.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY));m.set(e,10);s.set(DataComponents.ENCHANTMENTS,m.toImmutable());h.assertTrue(OathstrikeEnchantment.getLevel(s)==10,"Oathstrike max level is 10");h.succeed();}
 @GameTest public void parryWindowIsThreeTicks(GameTestHelper h){h.assertTrue(OathstrikeService.isWithinParryWindow(103,100),"Accept +3 ticks");h.assertTrue(!OathstrikeService.isWithinParryWindow(104,100),"Reject +4 ticks");h.assertTrue(!OathstrikeService.isWithinParryWindow(99,100),"Reject earlier hit");h.succeed();}
 @GameTest public void parryCooldownIsHalfSwordRecharge(GameTestHelper h){h.assertTrue(OathstrikeService.getParryCooldownTicks(1.6D)==7,"Sword attack speed 1.6 yields 7 ticks");h.assertTrue(OathstrikeService.getParryCooldownTicks(0.0D)==1,"Invalid speed has safe minimum");h.succeed();}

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

 @Override public void invokeTestMethod(GameTestHelper h,Method m)throws ReflectiveOperationException{m.invoke(this,h);}
}
