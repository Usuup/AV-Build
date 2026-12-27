package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.KarshaItem;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Minecraft's ItemStack disk codec normally rejects counts above 99.
 * Widen that codec field so items may use their own declared stack limit.
 */
@Mixin(ItemStack.class)
public abstract class ItemStackKarshaCodecMixin {
    @ModifyArg(
            method = "lambda$static$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/util/ExtraCodecs;intRange(II)Lcom/mojang/serialization/Codec;"
            ),
            index = 1
    )
    private static int arcanevault$allowKarshaSerializationCount(int vanillaMaximum) {
        return Math.max(vanillaMaximum, KarshaItem.MAX_STACK_SIZE);
    }
}
