package com.usuup.arcanevault;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.ItemEnchantments;
public final class OathstrikeEnchantment {
 public static final int MAX_LEVEL=10;
 public static final ResourceKey<Enchantment> KEY=ResourceKey.create(Registries.ENCHANTMENT,Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,"oathstrike"));
 private OathstrikeEnchantment(){}
 public static int getLevel(ItemStack stack){
  if(stack==null||stack.isEmpty()) return 0;
  ItemEnchantments ench=stack.getOrDefault(DataComponents.ENCHANTMENTS,ItemEnchantments.EMPTY);
  for(Holder<Enchantment> holder:ench.keySet()) if(holder.is(KEY)) return ench.getLevel(holder);
  return 0;
 }
}
