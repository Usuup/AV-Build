package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.PhotosynthesisService;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
/** Applies the persistent world-wide Photosynthesis crop growth multiplier. */
@Mixin(CropBlock.class)
public abstract class CropBlockPhotosynthesisMixin {
    @Inject(method = "getGrowthSpeed", at = @At("RETURN"), cancellable = true)
    private static void arcanevault$applyPhotosynthesisGrowthBonus(
            BlockState state, BlockGetter level, BlockPos pos, CallbackInfoReturnable<Float> cir) {
        if (level instanceof ServerLevel serverLevel)
            cir.setReturnValue(PhotosynthesisService.scaleCropGrowthSpeed(cir.getReturnValue(), serverLevel));
    }
}
