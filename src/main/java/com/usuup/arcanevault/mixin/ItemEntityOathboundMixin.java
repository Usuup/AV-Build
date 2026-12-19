package com.usuup.arcanevault.mixin;

import com.usuup.arcanevault.OathboundService;
import com.usuup.arcanevault.OathkeeperStage3Service;
import com.usuup.arcanevault.OathboundSavedData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Explosion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ItemEntity.class)
public abstract class ItemEntityOathboundMixin {
    @Inject(method = "tick", at = @At("HEAD"))
    private void arcanevault$preventOathboundDespawn(CallbackInfo ci) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (OathboundService.isOathbound(entity.getItem()) || OathkeeperStage3Service.isProtectedSigil(entity.getItem())) {
            entity.setUnlimitedLifetime();
        }
    }

    @Inject(method = "fireImmune", at = @At("HEAD"), cancellable = true)
    private void arcanevault$makeOathboundItemEntityFireImmune(CallbackInfoReturnable<Boolean> cir) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (OathboundService.isOathbound(entity.getItem()) || OathkeeperStage3Service.isProtectedSigil(entity.getItem())) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "hurtClient", at = @At("HEAD"), cancellable = true)
    private void arcanevault$protectOathboundClientDamage(DamageSource source,
                                                          CallbackInfoReturnable<Boolean> cir) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if ((OathboundService.isOathbound(entity.getItem()) || OathkeeperStage3Service.isProtectedSigil(entity.getItem()))
                && (source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)
                || (OathkeeperStage3Service.isProtectedSigil(entity.getItem()) && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)))) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "hurtServer", at = @At("HEAD"), cancellable = true)
    private void arcanevault$protectOathboundFromEnvironmentalDamage(ServerLevel level, DamageSource source,
                                                                     float amount, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if ((OathboundService.isOathbound(entity.getItem()) || OathkeeperStage3Service.isProtectedSigil(entity.getItem()))
                && (source.is(DamageTypeTags.IS_FIRE)
                || source.is(DamageTypeTags.IS_EXPLOSION)
                || source.is(net.minecraft.world.damagesource.DamageTypes.CACTUS)
                || (OathkeeperStage3Service.isProtectedSigil(entity.getItem()) && source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)))) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "playerTouch", at = @At("HEAD"), cancellable = true)
    private void arcanevault$allowOnlyRegisteredOwnerToPickUpOathbound(Player player, CallbackInfo ci) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (!OathboundService.isOathbound(entity.getItem()) || !(player instanceof ServerPlayer serverPlayer)) return;
        java.util.UUID weaponId = OathboundService.getWeaponUuid(entity.getItem());
        if (weaponId == null) return;
        net.minecraft.server.MinecraftServer server = serverPlayer.level().getServer();
        if (server == null) return;
        java.util.UUID owner = OathboundSavedData.get(server).getWeaponOwner(weaponId);
        // The registered owner is always allowed to recover their own dropped blade.
        if (owner != null && !owner.equals(serverPlayer.getUUID())) ci.cancel();
    }

    @Inject(method = "ignoreExplosion", at = @At("HEAD"), cancellable = true)
    private void arcanevault$ignoreOathboundExplosion(Explosion explosion, CallbackInfoReturnable<Boolean> cir) {
        ItemEntity entity = (ItemEntity) (Object) this;
        if (OathboundService.isOathbound(entity.getItem()) || OathkeeperStage3Service.isProtectedSigil(entity.getItem())) {
            cir.setReturnValue(true);
        }
    }
}
