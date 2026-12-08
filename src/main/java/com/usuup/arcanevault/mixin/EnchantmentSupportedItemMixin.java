package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.LeylineEnchantment;
import com.usuup.arcanevault.LeylineItemFlexState;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Makes the runtime server allowlist authoritative for Leyline's supported-item check.
 */
@Mixin(Enchantment.class)
public abstract class EnchantmentSupportedItemMixin {
    @Inject(method = "isSupportedItem", at = @At("HEAD"), cancellable = true)
    private void arcanevault$useServerLeylineItemList(
            ItemStack stack, CallbackInfoReturnable<Boolean> cir) {
        Enchantment enchantment = (Enchantment) (Object) this;
        if (enchantment.definition().supportedItems().unwrapKey()
                .filter(LeylineEnchantment.SUPPORTED_ITEMS::equals).isPresent()) {
            cir.setReturnValue(LeylineItemFlexState.isSupportedStack(stack));
        }
    }
}
