package com.usuup.arcanevault.mixin;

import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.DataSlot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AnvilMenu.class)
public interface AnvilMenuAccessor {
    @Accessor("cost")
    DataSlot arcanevault$getCostDataSlot();

    @Accessor("repairItemCountCost")
    void arcanevault$setRepairItemCountCost(int value);
}
