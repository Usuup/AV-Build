package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathboundService;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.SmithingMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SmithingMenu.class)
public abstract class SmithingMenuMixin {
    @Inject(method = "onTake", at = @At("HEAD"))
    private void arcanevault$preserveOathboundIdentity(Player player, ItemStack carried, CallbackInfo ci) {
        Container input = ((ItemCombinerMenuAccessor) this).arcanevault$getInputSlots();
        OathboundService.copyIdentity(input.getItem(1), carried);
    }
}
