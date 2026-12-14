package com.usuup.arcanevault.mixin;

import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AdvancementsScreen.class)
public interface AdvancementsScreenAccessor {
    @Accessor("selectedTab") AdvancementTab arcanevault$getSelectedTab();
    @Accessor("leftPos") int arcanevault$getLeftPos();
    @Accessor("topPos") int arcanevault$getTopPos();
}
