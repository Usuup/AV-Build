package com.usuup.arcanevault;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;

public final class ParryParticle extends TextureSheetParticle {
    private final SpriteSet spriteProvider;

    public ParryParticle(ClientLevel level, double x, double y, double z, SpriteSet spriteProvider) {
        super(level, x, y, z);
        this.spriteProvider = spriteProvider;
        this.lifetime = 6;
        this.quadSize = 0.45F;
        this.alpha = 1.0F;
        this.setSpriteFromAge(this.spriteProvider);
    }

    @Override
    public void tick() {
        super.tick();
        float progress = Math.min(1.0F, (float) this.age / (float) this.lifetime);
        this.quadSize = 0.45F + (0.75F - 0.45F) * progress;
        this.alpha = 1.0F - progress;
        this.setSpriteFromAge(this.spriteProvider);
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }
}
