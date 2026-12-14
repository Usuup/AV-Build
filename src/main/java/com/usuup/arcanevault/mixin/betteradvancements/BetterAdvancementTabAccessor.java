package com.usuup.arcanevault.mixin.betteradvancements;

import betteradvancements.common.gui.BetterAdvancementTab;
import betteradvancements.common.gui.BetterAdvancementWidget;
import net.minecraft.advancements.AdvancementHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Map;

@Mixin(value = BetterAdvancementTab.class, remap = false)
public interface BetterAdvancementTabAccessor {
    @Accessor(value = "widgets", remap = false)
    Map<AdvancementHolder, BetterAdvancementWidget> arcanevault$getWidgets();

    @Accessor(value = "scrollX", remap = false)
    int arcanevault$getScrollX();

    @Accessor(value = "scrollY", remap = false)
    int arcanevault$getScrollY();
}
