package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.LeylineXpAccounting;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Player.class)
public abstract class PlayerLeylineExperienceMixin {
    @Inject(method = "giveExperiencePoints", at = @At("HEAD"))
    private void arcanevault$recordDirectExperience(int amount, CallbackInfo ci) {
        LeylineXpAccounting.onGiveExperiencePoints((Player) (Object) this, amount);
    }
}
