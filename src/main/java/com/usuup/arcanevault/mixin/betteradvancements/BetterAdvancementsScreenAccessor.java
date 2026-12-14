package com.usuup.arcanevault.mixin.betteradvancements;

import betteradvancements.common.gui.BetterAdvancementTab;
import betteradvancements.common.gui.BetterAdvancementsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = BetterAdvancementsScreen.class, remap = false)
public interface BetterAdvancementsScreenAccessor {
    @Accessor(value = "selectedTab", remap = false)
    BetterAdvancementTab arcanevault$getSelectedTab();

    @Accessor(value = "internalWidth", remap = false)
    int arcanevault$getInternalWidth();

    @Accessor(value = "internalHeight", remap = false)
    int arcanevault$getInternalHeight();
}
