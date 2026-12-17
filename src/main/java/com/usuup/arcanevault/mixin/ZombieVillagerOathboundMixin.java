package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathboundQuestService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.zombie.ZombieVillager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.UUID;
@Mixin(ZombieVillager.class)
public abstract class ZombieVillagerOathboundMixin {
 @Inject(method="startConverting",at=@At("HEAD"))
 private void arcanevault$captureOathboundCureStart(UUID playerUuid,int conversionTime,CallbackInfo ci){
  if(playerUuid==null)return;ZombieVillager zombie=(ZombieVillager)(Object)this;
  if(!(zombie.level() instanceof ServerLevel level))return;
  ServerPlayer player=level.getServer().getPlayerList().getPlayer(playerUuid);
  if(player!=null)OathboundQuestService.recordCureStart(zombie,player);
 }
}
