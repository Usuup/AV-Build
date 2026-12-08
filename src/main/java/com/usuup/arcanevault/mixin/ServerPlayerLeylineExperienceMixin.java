package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.LeylineXpAccounting;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(ServerPlayer.class)
public abstract class ServerPlayerLeylineExperienceMixin {
    @ModifyVariable(
            method = "giveExperiencePoints",
            at = @At("HEAD"),
            argsOnly = true
    )
    private int arcanevault$processExperienceAward(int amount) {
        return LeylineXpAccounting.processPlayerExperienceAward(
                (ServerPlayer) (Object) this, amount);
    }
}
