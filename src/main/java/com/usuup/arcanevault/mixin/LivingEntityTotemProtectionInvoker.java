package com.usuup.arcanevault.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** GameTest access to the exact vanilla Totem decision point used by the recovery injection. */
@Mixin(LivingEntity.class)
public interface LivingEntityTotemProtectionInvoker {
    @Invoker("checkTotemDeathProtection")
    boolean arcanevault$invokeCheckTotemDeathProtection(DamageSource source);

    @Invoker("dropAllDeathLoot")
    void arcanevault$invokeDropAllDeathLoot(ServerLevel level, DamageSource source);

    @Invoker("updatingUsingItem")
    void arcanevault$invokeUpdatingUsingItem();
}
