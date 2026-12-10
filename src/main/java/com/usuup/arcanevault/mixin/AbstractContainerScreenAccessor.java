package com.usuup.arcanevault.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * Client-only access to the vanilla container panel origin.
 * Fabric's vanilla target exposes these fields as protected; NeoForge-only getters must not be assumed.
 */
@Mixin(AbstractContainerScreen.class)
public interface AbstractContainerScreenAccessor {
    @Accessor("leftPos")
    int arcanevault$getLeftPos();

    @Accessor("topPos")
    int arcanevault$getTopPos();
}
