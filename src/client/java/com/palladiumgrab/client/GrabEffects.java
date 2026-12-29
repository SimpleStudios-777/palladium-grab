package com.palladiumgrab.client;

import com.palladiumgrab.PalladiumGrab;
import com.palladiumgrab.grab.EffectInfo;
import com.palladiumgrab.grab.GrabStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.phys.Vec3;

/** Plays effect files: sounds, particles and camera shake for grabs, hits, throws and slams. */
public class GrabEffects {

    static final JsonFiles<GrabEffect> FILES = new JsonFiles<>("effects", GrabEffect::parse);
    private static final RandomSource RANDOM = RandomSource.create();
    private static float shake = 0F, shakeO = 0F;

    static void play(EffectInfo info) {
        var effect = FILES.get(info.effect());
        var level = Minecraft.getInstance().level;
        if (effect == null || level == null) {
            return;
        }

        var pos = info.pos();
        var direction = info.direction();
        float strength = Mth.clamp(info.strength(), 0F, 1F);

        for (var sound : effect.sounds()) {
            if (strength >= sound.minStrength()) {
                float pitch = sound.pitch().at(strength) + (RANDOM.nextFloat() * 2F - 1F) * sound.variation();
                level.playLocalSound(pos.x, pos.y, pos.z, SoundEvent.createVariableRangeEvent(sound.sound()), SoundSource.PLAYERS, sound.volume().at(strength), pitch, false);
            }
        }
        for (var flash : effect.flashes()) {
            if (strength >= flash.place().minStrength()) {
                star(flash.place().position(pos, direction), flash.size().at(strength), flash.color().color(info.color()));
            }
        }
        for (var ring : effect.rings()) {
            if (strength >= ring.place().minStrength()) {
                ring(ring.place().position(pos, direction), ring.place().facing(direction), ring.size().at(strength), ring.color().color(info.color()));
            }
        }
        for (var part : effect.particles()) {
            if (strength >= part.place().minStrength()) {
                var particle = part.particle() != null ? part.particle() : dust(part.color().color(info.color()), part.size().at(strength));
                var center = part.place().position(pos, direction);
                int count = Math.round(part.count().at(strength));
                float speed = part.speed().at(strength), spread = part.spread().at(strength);
                switch (part.shape()) {
                    case SPRAY -> spray(particle, center, part.place().facing(direction), count, speed, spread);
                    case CLOUD -> cloud(particle, center, count, speed, spread);
                    case CIRCLE -> circle(particle, center, count, speed, spread);
                }
            }
        }
        for (var bits : effect.blocks()) {
            if (strength >= bits.place().minStrength()) {
                blocks(bits.place().position(pos, direction), Math.round(bits.count().at(strength)), bits.spread().at(strength), bits.speed().at(strength));
            }
        }
        addShake(pos, effect.shake().at(strength));
    }

    /** Energy drifting around someone held with telekinesis, and around the hand that holds them. */
    static void tick(Minecraft minecraft) {
        shakeO = shake;
        shake = Math.max(0F, shake * 0.78F - 0.02F);

        for (ClientGrab grab : ClientGrabs.all()) {
            if (!glows(grab) || grab.isReleasing() || grab.victim == null || grab.grabber == null) {
                continue;
            }
            var box = grab.victim.getBoundingBox();
            var center = box.getCenter();
            double angle = grab.ticks * 0.35D;
            double height = (grab.ticks * 0.045D) % 1D;
            for (int side = 0; side < 2; side++) {
                double around = angle + side * Math.PI;
                double radius = box.getXsize() * 0.5D + 0.3D;
                add(dust(grab.info.color(), 0.8F), new Vec3(center.x + Math.cos(around) * radius,
                        box.minY + (side == 0 ? height : 1D - height) * box.getYsize(), center.z + Math.sin(around) * radius), Vec3.ZERO);
            }
            if (!GrabFrame.isFirstPerson(grab.grabber) && grab.ticks % 2 == 0) {
                var hand = grab.grabber.getEyePosition().add(grab.grabber.getLookAngle().scale(0.75D))
                        .add(Vec3.directionFromRotation(0F, grab.grabber.getYRot() + 90F).scale(0.3D)).subtract(0, 0.3D, 0);
                cloud(dust(grab.info.color(), 0.6F), hand, 1, 0D, 0.08D);
            }
        }
    }

    // ---- Camera ----

    private static void addShake(Vec3 pos, float amount) {
        double distance = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(pos);
        shake = Math.min(1.4F, Math.max(shake, amount * (float) Mth.clamp(1.2D - distance / 14D, 0D, 1D)));
    }

    /** Degrees to turn the camera by. Follows Minecraft's "damage tilt" accessibility setting. */
    public static float shake(float partialTicks, boolean vertical) {
        float amount = Mth.lerp(partialTicks, shakeO, shake);
        if (amount <= 0.01F) {
            return 0F;
        }
        float time = (Minecraft.getInstance().player.tickCount + partialTicks) * (vertical ? 2.9F : 2.3F);
        return Mth.sin(time) * amount * amount * 3.2F * Minecraft.getInstance().options.damageTiltStrength().get().floatValue();
    }

    static void clear() {
        shake = shakeO = 0F;
    }

    // ---- Particles ----

    private static DustParticleOptions dust(int color, float size) {
        return new DustParticleOptions(Vec3.fromRGB24(color).toVector3f(), size);
    }

    private static void add(ParticleOptions particle, Vec3 pos, Vec3 speed) {
        var level = Minecraft.getInstance().level;
        if (level != null) {
            level.addParticle(particle, true, pos.x, pos.y, pos.z, speed.x, speed.y, speed.z);
        }
    }

    private static void star(Vec3 pos, float size, int color) {
        // Up close, like in first person, a full size flash would cover the whole screen.
        double distance = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().distanceTo(pos);
        tinted(PalladiumGrab.IMPACT, pos, new Vec3(Math.min(size, 0.08D + distance * 0.22D), 0, 0), color);
    }

    /** @param facing the direction the ring faces */
    private static void ring(Vec3 pos, Vec3 facing, float size, int color) {
        tinted(PalladiumGrab.SHOCKWAVE, pos, facing.normalize().scale(size), color);
    }

    private static void tinted(ParticleOptions type, Vec3 pos, Vec3 data, int color) {
        var particle = Minecraft.getInstance().particleEngine.createParticle(type, pos.x, pos.y, pos.z, data.x, data.y, data.z);
        if (particle != null) {
            particle.setColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F);
        }
    }

    private static void spray(ParticleOptions particle, Vec3 pos, Vec3 direction, int count, double speed, double spread) {
        for (int i = 0; i < count; i++) {
            add(particle, scatter(pos, spread), scatter(direction.scale(speed * (0.4D + 0.6D * RANDOM.nextDouble())), speed * 0.45D));
        }
    }

    private static void cloud(ParticleOptions particle, Vec3 pos, int count, double speed, double spread) {
        for (int i = 0; i < count; i++) {
            add(particle, scatter(pos, spread), scatter(Vec3.ZERO, speed));
        }
    }

    private static void circle(ParticleOptions particle, Vec3 pos, int count, double speed, double radius) {
        for (int i = 0; i < count; i++) {
            double angle = i / (double) count * Math.PI * 2D;
            add(particle, pos.add(Math.cos(angle) * radius, 0D, Math.sin(angle) * radius), new Vec3(Math.cos(angle) * speed, 0.02D, Math.sin(angle) * speed));
        }
    }

    private static Vec3 scatter(Vec3 around, double amount) {
        return around.add(RANDOM.nextGaussian() * amount, RANDOM.nextGaussian() * amount, RANDOM.nextGaussian() * amount);
    }

    /** Bits of whatever block is at or just below this spot. */
    private static void blocks(Vec3 pos, int count, double spread, double speed) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }
        var state = level.getBlockState(BlockPos.containing(pos));
        if (state.getRenderShape() == RenderShape.INVISIBLE) {
            state = level.getBlockState(BlockPos.containing(pos.subtract(0, 0.6D, 0)));
        }
        if (state.getRenderShape() == RenderShape.INVISIBLE) {
            return;
        }
        for (int i = 0; i < count; i++) {
            double angle = RANDOM.nextDouble() * Math.PI * 2D, distance = Math.sqrt(RANDOM.nextDouble()) * spread;
            add(new BlockParticleOption(ParticleTypes.BLOCK, state), pos.add(Math.cos(angle) * distance, 0.15D, Math.sin(angle) * distance),
                    new Vec3(Math.cos(angle) * speed, speed * (0.8D + RANDOM.nextDouble()), Math.sin(angle) * speed));
        }
    }

    private static boolean glows(ClientGrab grab) {
        return grab.info.style() == GrabStyle.TELEKINESIS && grab.info.glow();
    }

    /** How strongly the energy shell around a telekinesis victim is drawn, or 0. */
    public static float glow(LivingEntity entity, float partialTicks) {
        var grab = ClientGrabs.byVictim(entity);
        return grab == null || !glows(grab) ? 0F : grab.poseWeight(partialTicks);
    }

    public static int glowColor(LivingEntity entity) {
        var grab = ClientGrabs.byVictim(entity);
        return grab == null ? EffectInfo.WHITE : grab.info.color();
    }
}
