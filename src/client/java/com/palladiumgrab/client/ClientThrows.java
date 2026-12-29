package com.palladiumgrab.client;

import com.palladiumgrab.client.GrabAnimation.Bone;
import com.palladiumgrab.client.GrabAnimation.BonePose;
import com.palladiumgrab.client.GrabAnimation.Pose;
import com.palladiumgrab.grab.EffectInfo;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabMath;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;

import java.util.HashMap;
import java.util.Map;

/** People flying through the air after a throw. How they look comes from the "hold" clip of an animation file. */
public class ClientThrows {

    private static final Map<Integer, Thrown> THROWN = new HashMap<>();
    private static final int LAND_TICKS = 8;

    static class Thrown {

        private final Entity entity;
        private final ResourceLocation animation, trail;
        private Vec3 position;
        private Vec3 direction = Vec3.ZERO;
        private int ticks = 0;
        private int landed = -1;

        Thrown(Entity entity, ResourceLocation animation, ResourceLocation trail) {
            this.entity = entity;
            this.animation = animation;
            this.trail = trail;
            this.position = entity.position();
        }

        boolean tick() {
            this.ticks++;
            var moved = this.entity.position().subtract(this.position);
            this.position = this.entity.position();
            double speed = moved.length();

            if (moved.horizontalDistance() > 0.05D && this.landed < 0) {
                var flat = moved.multiply(1, 0, 1).normalize();
                this.direction = this.direction == Vec3.ZERO ? flat : this.direction.lerp(flat, 0.4D).normalize();
            }
            if (this.landed < 0 && this.ticks > 5 && (this.entity.onGround() || speed < 0.12D || this.entity.isInWater() || this.ticks > 60)) {
                this.landed = 0;
            }
            if (this.landed < 0 && speed > 0.5D) {
                GrabEffects.play(new EffectInfo(this.trail, this.entity.getBoundingBox().getCenter(), moved.normalize(), (float) speed / 3F, EffectInfo.WHITE));
            }
            return this.entity.isRemoved() || GrabLinked.hold(this.entity) != null || this.landed >= 0 && ++this.landed > LAND_TICKS;
        }

        float weight(float partialTicks) {
            float in = GrabMath.smooth((this.ticks + partialTicks) / 5F);
            return this.landed < 0 ? in : in * (1F - GrabMath.smooth((this.landed + partialTicks) / LAND_TICKS));
        }

        @Nullable
        private Pose sample(float partialTicks) {
            var file = GrabAnimations.get(this.animation);
            return file == null ? null : file.hold().sample(this.ticks + partialTicks);
        }

        /** Tips them over backwards, head first in the direction they fly. */
        Quaternionf tilt(float partialTicks) {
            var pose = this.sample(partialTicks);
            if (pose == null || this.direction == Vec3.ZERO) {
                return new Quaternionf();
            }
            float tilt = -pose.rotation.x * this.weight(partialTicks) * Mth.DEG_TO_RAD;
            return new Quaternionf().rotationAxis(tilt, (float) this.direction.z, 0F, (float) -this.direction.x);
        }

        Map<Bone, BonePose> pose(float partialTicks) {
            var pose = this.sample(partialTicks);
            if (pose == null) {
                return Map.of();
            }
            pose.fade(this.weight(partialTicks));
            return pose.victim;
        }
    }

    static void add(int entityId, ResourceLocation animation, ResourceLocation trail) {
        var level = Minecraft.getInstance().level;
        var entity = level == null ? null : level.getEntity(entityId);
        if (entity != null) {
            THROWN.put(entityId, new Thrown(entity, animation, trail));
        }
    }

    static void clear() {
        THROWN.clear();
    }

    static void tick() {
        THROWN.values().removeIf(Thrown::tick);
    }

    @Nullable
    public static Thrown get(Entity entity) {
        return THROWN.isEmpty() ? null : THROWN.get(entity.getId());
    }
}
