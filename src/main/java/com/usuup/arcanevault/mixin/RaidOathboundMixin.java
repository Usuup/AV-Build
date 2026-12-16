package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.OathboundQuestService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.raid.Raid;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.OptionalInt;
@Mixin(Raid.class)
public abstract class RaidOathboundMixin {
 @Unique private boolean arcanevault$victoryHandled;
 @Inject(method="tick",at=@At("TAIL"))
 private void arcanevault$creditOathboundRaidVictory(ServerLevel level,CallbackInfo ci){
  Raid raid=(Raid)(Object)this;if(!raid.isVictory()||arcanevault$victoryHandled)return;
  arcanevault$victoryHandled=true;OptionalInt id=level.getRaids().getId(raid);
  if(id.isPresent())OathboundQuestService.onRaidVictory(level,raid,id.getAsInt());
 }
}
