package com.palladiumgrab.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** A growing ring that lies flat on the ground, or faces the way someone was thrown. */
public class ShockwaveParticle extends TextureSheetParticle {

    private static final Vector3f[] CORNERS = {new Vector3f(-1, 0, -1), new Vector3f(-1, 0, 1), new Vector3f(1, 0, 1), new Vector3f(1, 0, -1)};

    private final Quaternionf facing;
    private final float size;

    private ShockwaveParticle(ClientLevel level, double x, double y, double z, Vec3 facing, SpriteSet sprites) {
        super(level, x, y, z);
        this.size = (float) facing.length();
        this.facing = new Quaternionf().rotationTo(new Vector3f(0, 1, 0), facing.normalize().toVector3f());
        this.lifetime = 9;
        this.pickSprite(sprites);
    }

    @Override
    public void tick() {
        if (this.age++ >= this.lifetime) {
            this.remove();
        }
    }

    @Override
    public void render(VertexConsumer consumer, Camera camera, float partialTicks) {
        float time = Math.min(1F, (this.age + partialTicks) / this.lifetime);
        // Shoots out fast and slows down while fading.
        float grown = 1F - (1F - time) * (1F - time) * (1F - time);
        float radius = this.size * (0.15F + 0.85F * grown);
        float alpha = 0.9F * (1F - time * time);
        var origin = new Vec3(this.x, this.y, this.z).subtract(camera.getPosition());
        float[][] uv = {{this.getU0(), this.getV0()}, {this.getU0(), this.getV1()}, {this.getU1(), this.getV1()}, {this.getU1(), this.getV0()}};

        // Drawn from both sides.
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                int corner = side == 0 ? i : 3 - i;
                var point = this.facing.transform(new Vector3f(CORNERS[corner]).mul(radius)).add((float) origin.x, (float) origin.y, (float) origin.z);
                consumer.vertex(point.x, point.y, point.z).uv(uv[corner][0], uv[corner][1])
                        .color(this.rCol, this.gCol, this.bCol, alpha).uv2(0xF000F0).endVertex();
            }
        }
    }

    @Override
    public ParticleRenderType getRenderType() {
        return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
    }

    /** The speed is used as the direction the ring faces, and its length as the size. */
    public record Provider(SpriteSet sprites) implements ParticleProvider<SimpleParticleType> {

        @Override
        public Particle createParticle(SimpleParticleType type, ClientLevel level, double x, double y, double z, double xSpeed, double ySpeed, double zSpeed) {
            return new ShockwaveParticle(level, x, y, z, new Vec3(xSpeed, ySpeed, zSpeed), this.sprites);
        }
    }
}
