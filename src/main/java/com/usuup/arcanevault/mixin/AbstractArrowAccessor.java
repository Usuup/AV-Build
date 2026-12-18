package com.usuup.arcanevault.mixin;

import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(AbstractArrow.class)
public interface AbstractArrowAccessor {
    @Invoker("setPierceLevel")
    void arcanevault$setPierceLevel(byte level);

    @Invoker("getPierceLevel")
    byte arcanevault$getPierceLevel();

    @Invoker("isInGround")
    boolean arcanevault$isInGround();

    @Invoker("setInGround")
    void arcanevault$setInGround(boolean inGround);
}
