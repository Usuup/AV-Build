package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.MagnetismService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Prediction;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
@Mixin(ServerPlayer.class)
public abstract class ServerPlayerMagnetismDropMixin {
    @Inject(method="drop(Lnet/minecraft/world/item/ItemStack;ZLnet/minecraft/util/Prediction;)Lnet/minecraft/world/entity/item/ItemEntity;",at=@At("RETURN"))
    private void arcanevault$markHandDrop(ItemStack stack,boolean thrownFromHand,Prediction prediction,CallbackInfoReturnable<ItemEntity> cir){
        if(!thrownFromHand)return;ItemEntity item=cir.getReturnValue();if(item!=null)item.addTag(MagnetismService.MANUAL_DROP_TAG);
    }
}
