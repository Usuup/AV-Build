package com.usuup.arcanevault.mixin;

import net.minecraft.client.gui.screens.advancements.AdvancementTab;
import net.minecraft.client.gui.screens.advancements.AdvancementWidget;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Reads the node currently hovered in the vanilla Advancement tree. */
@Mixin(AdvancementTab.class)
public interface AdvancementTabAccessor {
    @Accessor("hovered")
    AdvancementWidget arcanevault$getHovered();
}
