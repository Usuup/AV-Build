package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathstrikeService;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
@Mixin(Player.class) public abstract class PlayerOathstrikeAttackMixin {
 @Inject(method="attack",at=@At("TAIL")) private void arcanevault$recordSwordAttack(Entity target,CallbackInfo ci){if((Object)this instanceof ServerPlayer p)OathstrikeService.onNormalSwordAttack(p);}
}
