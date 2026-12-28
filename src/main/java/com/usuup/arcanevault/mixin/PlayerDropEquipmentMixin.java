package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.DungeonRecoveryService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Captures Dungeon inventory immediately before vanilla's committed death-drop routine. */
@Mixin(Player.class)
public abstract class PlayerDropEquipmentMixin {
    @Inject(method = "dropEquipment", at = @At("HEAD"))
    private void arcanevault$captureDungeonRecovery(ServerLevel level, CallbackInfo ci) {
        if ((Object) this instanceof ServerPlayer player) {
            DungeonRecoveryService.captureDeathInventory(player, level);
        }
    }
}
