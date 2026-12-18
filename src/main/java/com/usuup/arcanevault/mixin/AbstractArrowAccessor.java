package com.usuup.arcanevault.mixin;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractArrow.class)
public interface AbstractArrowAccessor {
    @Invoker("setPierceLevel")
    void arcanevault$setPierceLevel(byte level);

    @org.spongepowered.asm.mixin.gen.Accessor("inGround")
    boolean arcanevault$isInGround();

    @org.spongepowered.asm.mixin.gen.Accessor("inGround")
    void arcanevault$setInGround(boolean inGround);
}
