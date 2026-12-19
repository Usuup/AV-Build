package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathboundService;
import com.usuup.arcanevault.OathkeeperFinalForgingService;
import com.usuup.arcanevault.OathkeepersSigilItem;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.function.Predicate;

/** Adds a server-authoritative 200-level First Forging path to the vanilla Anvil. */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    @Shadow @Final protected Player player;

    /**
     * Extend only the vanilla additional-input predicate. Keeping the original Slot instance
     * preserves ItemCombinerMenu's click, quick-move, extraction, and synchronization behavior.
     */
    @ModifyArg(
            method = "createInputSlotDefinitions",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;withSlot(IIILjava/util/function/Predicate;)Lnet/minecraft/world/inventory/ItemCombinerMenuSlotDefinition$Builder;",
                    ordinal = 1
            ),
            index = 3
    )
    private static Predicate<ItemStack> arcanevault$allowHeirloomInAdditionalSlot(
            Predicate<ItemStack> vanillaPredicate) {
        return stack -> OathboundService.isMarkedHeirloom(stack) || OathkeepersSigilItem.isBoundSigil(stack) || vanillaPredicate.test(stack);
    }

    @Inject(method = "createResult", at = @At("HEAD"), cancellable = true)
    private void arcanevault$createFirstForgingPreview(CallbackInfo ci) {
        Container input = ((ItemCombinerMenuAccessor) this).arcanevault$getInputSlots();
        ItemStack target = input.getItem(0);
        ItemStack heirloom = input.getItem(1);
        if (OathkeepersSigilItem.isBoundSigil(heirloom)) {
            ItemStack preview = OathkeeperFinalForgingService.createFinalForgingPreview(player, target, heirloom);
            ((ItemCombinerMenuAccessor) this).arcanevault$getResultSlots().setItem(0, preview);
            ((AnvilMenuAccessor) this).arcanevault$getCostDataSlot()
                    .set(preview.isEmpty() ? 0 : OathkeeperFinalForgingService.FINAL_FORGING_XP_COST);
            ((AnvilMenuAccessor) this).arcanevault$setRepairItemCountCost(preview.isEmpty() ? 0 : 1);
            ci.cancel();
            return;
        }
        if (!OathboundService.isMarkedHeirloom(heirloom)) {
            return;
        }

        ItemStack preview = OathboundService.createFirstForgingPreview(target);
        ((ItemCombinerMenuAccessor) this).arcanevault$getResultSlots().setItem(0, preview);
        ((AnvilMenuAccessor) this).arcanevault$getCostDataSlot()
                .set(preview.isEmpty() ? 0 : OathboundService.FIRST_FORGING_XP_COST);
        ((AnvilMenuAccessor) this).arcanevault$setRepairItemCountCost(preview.isEmpty() ? 0 : 1);
        ci.cancel();
    }

    @Inject(method = "mayPickup", at = @At("HEAD"), cancellable = true)
    private void arcanevault$validateFirstForgingPickup(Player player, boolean hasItem,
                                                        CallbackInfoReturnable<Boolean> cir) {
        Container input = ((ItemCombinerMenuAccessor) this).arcanevault$getInputSlots();
        if (OathkeepersSigilItem.isBoundSigil(input.getItem(1))) {
            cir.setReturnValue(hasItem && OathkeeperFinalForgingService.canTakeFinalForging(
                    player, input.getItem(0), input.getItem(1)));
            return;
        }
        if (!OathboundService.isMarkedHeirloom(input.getItem(1))) {
            return;
        }
        cir.setReturnValue(hasItem && OathboundService.canTakeFirstForging(
                player, input.getItem(0), input.getItem(1)));
    }

    @Inject(method = "onTake", at = @At("HEAD"), cancellable = true)
    private void arcanevault$commitFirstForging(Player player, ItemStack carried, CallbackInfo ci) {
        Container input = ((ItemCombinerMenuAccessor) this).arcanevault$getInputSlots();
        ItemStack heirloom = input.getItem(1);
        if (OathkeepersSigilItem.isBoundSigil(heirloom)) {
            if (!(player instanceof ServerPlayer serverPlayer)) return;
            if (!OathkeeperFinalForgingService.commitFinalForging(serverPlayer, input.getItem(0), heirloom, carried)) {
                carried.setCount(0);
                ci.cancel();
                return;
            }
            ((AnvilMenuAccessor) this).arcanevault$setRepairItemCountCost(1);
            return;
        }
        if (!OathboundService.isMarkedHeirloom(heirloom)) {
            return;
        }

        // Client prediction must follow vanilla; only the server commits identity.
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return;
        }
        if (!OathboundService.commitFirstForging(serverPlayer, input.getItem(0), heirloom, carried)) {
            carried.setCount(0);
            ci.cancel();
            return;
        }

        // Let vanilla AnvilMenu.onTake apply the fixed 200-level cost,
        // consume the target plus one Heirloom, and retain normal Anvil wear/sound.
        ((AnvilMenuAccessor) this).arcanevault$setRepairItemCountCost(1);
    }
}
