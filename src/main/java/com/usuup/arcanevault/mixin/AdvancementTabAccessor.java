package com.usuup.arcanevault.mixin;

import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Access to vanilla Advancement tab hover and scroll state. */
@Mixin(AdvancementTab.class)
public interface AdvancementTabAccessor {
    @Accessor("hovered")
    AdvancementWidget arcanevault$getHovered();

    @Accessor("scrollX")
    double arcanevault$getScrollX();

    @Accessor("scrollX")
    void arcanevault$setScrollX(double value);

    @Accessor("scrollY")
    double arcanevault$getScrollY();

    @Accessor("scrollY")
    void arcanevault$setScrollY(double value);

    @Accessor("minX")
    int arcanevault$getMinX();

    @Accessor("maxX")
    int arcanevault$getMaxX();

    @Accessor("minY")
    int arcanevault$getMinY();

    @Accessor("maxY")
    int arcanevault$getMaxY();
}
