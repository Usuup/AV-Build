package com.usuup.arcanevault;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.SingleQuadParticle;
import net.minecraft.client.particle.SpriteSet;

public final class ParryParticle extends SingleQuadParticle {
    private final SpriteSet spriteProvider;

    public ParryParticle(ClientLevel level, double x, double y, double z, SpriteSet spriteProvider) {
        super(level, x, y, z, spriteProvider.first());
        this.spriteProvider = spriteProvider;
        this.lifetime = 6;
        this.quadSize = 0.45F;
        this.setAlpha(1.0F);
        this.setSpriteFromAge(this.spriteProvider);
    }

    @Override
    public void tick() {
        super.tick();
        float progress = Math.min(1.0F, (float) this.age / (float) this.lifetime);
        this.quadSize = 0.45F + (0.75F - 0.45F) * progress;
        this.setAlpha(1.0F - progress);
        this.setSpriteFromAge(this.spriteProvider);
    }

    @Override
    public SingleQuadParticle.Layer getLayer() {
        return SingleQuadParticle.Layer.TRANSLUCENT;
    }
}
