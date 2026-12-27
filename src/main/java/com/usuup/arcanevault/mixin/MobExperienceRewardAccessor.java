package com.usuup.arcanevault.mixin;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** GameTest-only bridge to observe the exact base-XP method intercepted by MobExperienceRewardMixin. */
@Mixin(Mob.class)
public interface MobExperienceRewardAccessor {
    @Invoker("getBaseExperienceReward")
    int arcanevault$getBaseExperienceReward(ServerLevel level);
}
