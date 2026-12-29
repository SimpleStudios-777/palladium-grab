package com.palladiumgrab.client;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;

/** The flash where a punch lands. */
public class ImpactParticle extends TextureSheetParticle {

    private final SpriteSet sprites;

    private ImpactParticle(ClientLevel level, double x, double y, double z, float size, SpriteSet sprites) {
        super(level, x, y, z);
        this.sprites = sprites;
        this.quadSize = size;
        this.lifetime = 5;
        // Quarter turns keep the pixels straight.
        this.roll = this.oRoll = this.random.nextInt(4) * (float) Math.PI / 2F;
        this.setSpriteFromAge(sprites);
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) {
            this.remove();
        } else {
            this.setSpriteFromAge(this.sprites);
        }
    }

    @Override
    protected int getLightColor(float partialTicks) {
        return 0xF000F0;
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** The x speed is used as the size. */
    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double size, double ySpeed, double zSpeed) {
            return new ImpactParticle(level, x, y, z, (float) size, this.sprites);
        }
    }
}
