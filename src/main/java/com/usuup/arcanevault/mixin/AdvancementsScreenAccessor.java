package com.usuup.arcanevault.mixin;

import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementsScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Access to the active vanilla Advancement tab and its screen-space origin. */
@Mixin(AdvancementsScreen.class)
public interface AdvancementsScreenAccessor {
    @Accessor("selectedTab")
    AdvancementTab arcanevault$getSelectedTab();

    @Accessor("leftPos")
    int arcanevault$getLeftPos();

    @Accessor("topPos")
    int arcanevault$getTopPos();
}
