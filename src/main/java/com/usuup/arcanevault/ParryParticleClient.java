package com.usuup.arcanevault;

import net.fabricmc.fabric.api.client.particle.v1.ParticleProviderRegistry;

public final class ParryParticleClient {
    private ParryParticleClient() {
    }

    public static void register() {
        ParticleProviderRegistry.getInstance().register(
                ParryParticles.PARRY,
                spriteProvider -> (type, level, x, y, z, velocityX, velocityY, velocityZ, random) ->
                        new ParryParticle(level, x, y, z, spriteProvider)
        );
    }
}
