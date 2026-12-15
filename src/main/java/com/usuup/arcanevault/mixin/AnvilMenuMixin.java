package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathboundService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

/** Adds a server-authoritative 200-level First Forging path to the vanilla Anvil. */
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuMixin {
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V",
            at = @At("TAIL"))
    private void arcanevault$allowHeirloomInAdditionalSlot(int containerId, Inventory inventory,
                                                           ContainerLevelAccess access, CallbackInfo ci) {
        List<Slot> menuSlots = ((AbstractContainerMenuAccessor) this).arcanevault$getSlots();
        Container input = ((ItemCombinerMenuAccessor) this).arcanevault$getInputSlots();
        if (menuSlots.size() <= 1) {
            return;
        }
        Slot original = menuSlots.get(1);
        int x = ((SlotAccessor) original).arcanevault$getX();
        int y = ((SlotAccessor) original).arcanevault$getY();
        menuSlots.set(1, new Slot(input, 1, x, y) {
            @Override
            public boolean mayPlace(ItemStack stack) {
                return OathboundService.isMarkedHeirloom(stack) || original.mayPlace(stack);
            }
        });
    }

    @Inject(method = "createResultInternal", at = @At("HEAD"), cancellable = true)
    private void arcanevault$createFirstForgingPreview(CallbackInfo ci) {
        Container input = ((ItemCombinerMenuAccessor) this).arcanevault$getInputSlots();
        ItemStack target = input.getItem(0);
        ItemStack heirloom = input.getItem(1);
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
