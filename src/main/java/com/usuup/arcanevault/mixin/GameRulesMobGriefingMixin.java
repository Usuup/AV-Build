package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonMobGriefingService;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Overrides only mob-related block-griefing rule reads during UnboundDungeon entity ticks. */
@Mixin(GameRules.class)
public abstract class GameRulesMobGriefingMixin {
    @SuppressWarnings("unchecked")
    @Inject(method = "get", at = @At("HEAD"), cancellable = true)
    private <T> void arcanevault$disableDungeonMobGriefing(GameRule<T> rule,
            CallbackInfoReturnable<T> cir) {
        if (DungeonMobGriefingService.shouldSuppressCurrentRule(rule)) {
            cir.setReturnValue((T) Boolean.FALSE);
        }
    }
}
