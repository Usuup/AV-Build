package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.MagnetismService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(ItemEntity.class)
public abstract class ItemEntityMagnetismMixin {
    @Inject(method="tick",at=@At("TAIL"))
    private void arcanevault$extendPickupRange(CallbackInfo ci){
        ItemEntity item=(ItemEntity)(Object)this;
        if(!(item.level() instanceof ServerLevel level))return;
        if(item.isRemoved()){MagnetismService.clearManualDrop(item);return;}
        if(MagnetismService.isManualDrop(item))return;
        AABB search=item.getBoundingBox().inflate(2.0D);
        for(ServerPlayer player:level.getEntitiesOfClass(ServerPlayer.class,search,MagnetismService::isActive)){
            if(!MagnetismService.isWithinExtendedPickupRange(item,player))continue;
            item.playerTouch(player);if(item.isRemoved())return;
        }
    }
}
