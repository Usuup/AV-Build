package com.usuup.arcanevault;
import java.util.List;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
public final class MagnetismLoot {
    private MagnetismLoot(){}
    public static void register(){LootTableEvents.MODIFY_DROPS.register(MagnetismLoot::addCrystals);}
    public static boolean isTrialChamberContainerTable(Identifier id){
        if(id==null||!"minecraft".equals(id.getNamespace()))return false;
        String path=id.getPath();
        if(path.startsWith("chests/trial_chambers/chests/"))return !path.contains("pot");
        if(path.equals("chests/trial_chambers/reward")||path.equals("chests/trial_chambers/reward_ominous")
                ||path.equals("chests/trial_chambers/reward/vault")||path.equals("chests/trial_chambers/reward/ominous_vault"))return true;
        if(!path.startsWith("chests/trial_chambers/")||path.contains("pot")||path.contains("reward_"))return false;
        return !path.substring("chests/trial_chambers/".length()).contains("/");
    }
    private static void addCrystals(Holder<LootTable> table,LootContext context,List<ItemStack> drops){
        Identifier id=table.unwrapKey().map(key->key.identifier()).orElse(null);
        if(!isTrialChamberContainerTable(id))return;
        if(context.getRandom().nextFloat()<ArcaneVaultBuildProfile.magnetismCrimsonCrystalDropChance())drops.add(new ItemStack(MagnetismItems.CRIMSON_CRYSTAL));
        if(context.getRandom().nextFloat()<ArcaneVaultBuildProfile.magnetismAzureCrystalDropChance())drops.add(new ItemStack(MagnetismItems.AZURE_CRYSTAL));
    }
}
