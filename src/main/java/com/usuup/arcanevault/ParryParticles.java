package com.usuup.arcanevault;

import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class ParryParticles {
    public static final SimpleParticleType PARRY = FabricParticleTypes.simple();

    private ParryParticles() {
    }

    public static void register() {
        Registry.register(
                BuiltInRegistries.PARTICLE_TYPE,
                Identifier.fromNamespaceAndPath(ArcaneVault.MOD_ID, "parry"),
                PARRY
        );
    }
}
