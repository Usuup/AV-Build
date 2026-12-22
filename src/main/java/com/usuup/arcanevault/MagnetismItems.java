package com.usuup.arcanevault;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
public final class MagnetismItems {
    public static final Item CRIMSON_CRYSTAL=register("crimson_crystal",64,Rarity.UNCOMMON);
    public static final Item AZURE_CRYSTAL=register("azure_crystal",64,Rarity.UNCOMMON);
    public static final Item CRIMSON_POLE=register("crimson_pole",64,Rarity.UNCOMMON);
    public static final Item AZURE_POLE=register("azure_pole",64,Rarity.UNCOMMON);
    public static final Item MAGNET=register("magnet",1,Rarity.RARE);
    private MagnetismItems(){}
    private static Item register(String name,int stackSize,Rarity rarity){
        Identifier id=Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID,name);
        ResourceKey<Item> key=ResourceKey.create(Registries.ITEM,id);
        return Registry.register(BuiltInRegistries.ITEM,id,new Item(new Item.Properties().setId(key).stacksTo(stackSize).rarity(rarity)));
    }
    public static void register(){}
}
