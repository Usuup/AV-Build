package com.usuup.arcanevault.mixin;
import com.usuup.arcanevault.MagnetismService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import java.util.Comparator;
@Mixin(ExperienceOrb.class)
public abstract class ExperienceOrbMagnetismMixin {
    @Shadow @Nullable private Player followingPlayer;
    @Inject(method="followNearbyPlayer",at=@At("HEAD"),cancellable=true)
    private void arcanevault$extendAttraction(CallbackInfo ci){
        ExperienceOrb orb=(ExperienceOrb)(Object)this;
        if(!(orb.level() instanceof ServerLevel level))return;
        if(followingPlayer!=null&&!followingPlayer.isSpectator()&&followingPlayer.distanceToSqr(orb)<=64.0D)return;
        double range=MagnetismService.getXpFollowRange();
        ServerPlayer magnet=level.getEntitiesOfClass(ServerPlayer.class,orb.getBoundingBox().inflate(range),
                p->p.isAlive()&&!p.isSpectator()&&MagnetismService.isActive(p)).stream()
                .min(Comparator.comparingDouble(p->p.distanceToSqr(orb))).orElse(null);
        if(magnet==null||magnet.distanceToSqr(orb)>range*range)return;
        Player vanilla=level.getNearestPlayer(orb,8.0D);
        if(vanilla!=null&&!vanilla.isSpectator()&&!vanilla.isDeadOrDying()&&vanilla.distanceToSqr(orb)<=magnet.distanceToSqr(orb))return;
        followingPlayer=magnet;
        Vec3 delta=new Vec3(magnet.getX()-orb.getX(),magnet.getY()+magnet.getEyeHeight()/2.0D-orb.getY(),magnet.getZ()-orb.getZ());
        double power=1.0D-Math.sqrt(delta.lengthSqr())/range;
        if(power>0.0D)orb.setDeltaMovement(orb.getDeltaMovement().add(delta.normalize().scale(power*power*0.1D)));
        ci.cancel();
    }
}
