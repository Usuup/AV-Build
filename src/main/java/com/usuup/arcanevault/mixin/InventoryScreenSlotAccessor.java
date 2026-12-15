package com.usuup.arcanevault.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Invokes the vanilla slot lookup with the actual mouse coordinates. */
@Mixin(AbstractContainerScreen.class)
public interface InventoryScreenSlotAccessor {
    @Invoker("getHoveredSlot")
    Slot arcanevault$getHoveredSlot(double mouseX, double mouseY);
}
