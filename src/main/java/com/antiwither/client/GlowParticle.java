package com.antiwither.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** Particula brillante con animacion de 4 frames. style: 0 = llama azul, 1 = orbe de energia, 2 = chispa del vacio. */
public class GlowParticle extends TextureSheetParticle {
    private final SpriteSet sprites;
    private final int style;
    private float baseSize;

    protected GlowParticle(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, int style) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.style = style;
        this.xd = dx;
        this.yd = dy;
        this.zd = dz;
        this.hasPhysics = false;
        switch (style) {
            case 0 -> { lifetime = 18 + random.nextInt(14); baseSize = 0.3F + random.nextFloat() * 0.25F; gravity = -0.02F; friction = 0.9F; }
            case 1 -> { lifetime = 36 + random.nextInt(10); baseSize = 0.22F; gravity = 0.0F; friction = 1.0F; }
            default -> { lifetime = 14 + random.nextInt(10); baseSize = 0.2F + random.nextFloat() * 0.15F; gravity = 0.04F; friction = 0.85F; }
        }
        this.quadSize = baseSize;
        setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        super.tick();
        if (!removed) {
            setSpriteFromAge(sprites);
            float f = (float) age / (float) lifetime;
            this.alpha = 1.0F - f * f;
            this.quadSize = baseSize * (style == 1 ? 1.0F + 0.4F * f : 1.0F - 0.6F * f);
        }
    }

    @Override protected int getLightColor(float partialTick) { return 0xF000F0; } // siempre brillante
    @Override public ParticleRenderType getRenderType() { return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT; }

    public static class Provider implements ParticleProvider<SimpleParticleType> {
        private final SpriteSet sprites;
        private final int style;
        public Provider(SpriteSet sprites, int style) { this.sprites = sprites; this.style = style; }

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double dx, double dy, double dz) {
            return new GlowParticle(level, x, y, z, dx, dy, dz, sprites, style);
        }
    }
}
