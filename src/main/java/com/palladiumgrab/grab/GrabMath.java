package com.palladiumgrab.grab;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.threetag.palladium.entity.PalladiumPlayerExtension;

public class GrabMath {

    private static final double HOLD_DISTANCE = 0.75D;
    private static final double HOLD_HEIGHT = 1.15D;
    /** How far below the grabber's feet a victim hangs. */
    private static final double HANG = 1.5D;

    /** 0 while standing or hovering, 1 in full speed flight. */
    public static float propulsion(Player player, float partialTicks) {
        return player instanceof PalladiumPlayerExtension ext ? ext.palladium$getFlightHandler().getPropulsionScale(partialTicks) : 0F;
    }

    /** Free space below someone's feet, up to a limit. */
    public static double heightAboveGround(Entity entity, double limit) {
        if (entity.onGround()) {
            return 0D;
        }
        var from = entity.position().add(0, 0.1D, 0);
        var hit = entity.level().clip(new ClipContext(from, from.subtract(0, limit + 0.1D, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.MISS ? limit : Math.max(0D, entity.getY() - hit.getLocation().y);
    }

    /** 0 with the grabber on the ground, 1 once there is room for someone below them. */
    public static float airborne(Player grabber) {
        return (float) Mth.clamp(heightAboveGround(grabber, HANG) / HANG, 0D, 1D);
    }

    /**
     * Where the held entity's hitbox goes. Follows the forward lean of the grabber's body during fast flight, so the
     * hitbox stays with the visible body.
     */
    public static Vec3 holdPosition(Hold hold, Entity victim) {
        var grabber = hold.grabber;
        double halfHeight = victim.getBbHeight() / 2D;
        double extraWidth = Math.max(0, (victim.getBbWidth() - 0.6D) / 2D);

        if (hold.style == GrabStyle.TELEKINESIS) {
            return grabber.getEyePosition().add(hold.drift != null ? hold.drift : floatingOffset(hold, victim));
        } else if (hold.style == GrabStyle.FEET) {
            // Lies on the ground, hangs from the feet in the air, and hangs below the whole body in fast flight.
            float air = airborne(grabber);
            float level = propulsion(grabber, 1F) * Mth.clamp((grabber.getXRot() + 80F) / 80F, 0F, 1F);
            double height = Mth.lerp(level, halfHeight - HANG * air, 0.4D);
            double distance = Mth.lerp(level, Mth.lerp(air, 0.45D + extraWidth, 0.25D), 1.4D);
            return onBody(grabber, height, distance).subtract(0, halfHeight, 0);
        }
        return onBody(grabber, HOLD_HEIGHT, HOLD_DISTANCE + extraWidth).subtract(0, halfHeight, 0);
    }

    /** Normally a player can look far to the side before their body follows. With someone in their hands it follows right away. */
    public static void faceForward(Player grabber) {
        grabber.yBodyRot += Mth.wrapDegrees(grabber.getYRot() - grabber.yBodyRot) * 0.4F;
    }

    /** A point on the grabber's leaning body, measured up from their feet and forward from their spine. */
    private static Vec3 onBody(Player grabber, double height, double distance) {
        float propulsion = propulsion(grabber, 1F);
        double lean = Math.toRadians(propulsion * (grabber.getXRot() + 80F));
        double yaw = Math.toRadians(grabber.yBodyRot);
        var forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        var up = new Vec3(0, 1, 0);
        var bodyUp = up.scale(Math.cos(lean)).add(forward.scale(Math.sin(lean)));
        var bodyForward = forward.scale(Math.cos(lean)).subtract(up.scale(Math.sin(lean)));

        return grabber.position()
                .add(0, 0.2D * propulsion, 0)
                .add(bodyUp.scale(height - 0.9D * propulsion))
                .add(bodyForward.scale(distance));
    }

    /** Moves a floating victim a step closer to where the grabber looks. Does nothing for other grabs. */
    public static void drift(Hold hold, Entity victim) {
        if (hold.style != GrabStyle.TELEKINESIS || hold.driftTick == hold.grabber.tickCount) {
            return;
        }
        hold.driftTick = hold.grabber.tickCount;
        var from = hold.drift != null ? hold.drift : victim.position().subtract(hold.grabber.getEyePosition());
        hold.drift = from.lerp(floatingOffset(hold, victim), 0.3D);
    }

    private static Vec3 floatingOffset(Hold hold, Entity victim) {
        var grabber = hold.grabber;
        var level = grabber.level();
        var eye = grabber.getEyePosition();
        var look = grabber.getLookAngle();
        double halfWidth = victim.getBbWidth() / 2D;
        double halfHeight = victim.getBbHeight() / 2D;
        double distance = hold.distance;

        // Walls and floors stop them.
        var wall = level.clip(new ClipContext(eye, eye.add(look.scale(distance + halfWidth)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, grabber));
        if (wall.getType() != HitResult.Type.MISS) {
            distance = Math.max(0.8D, wall.getLocation().distanceTo(eye) - halfWidth - 0.05D);
        }
        var center = eye.add(look.scale(distance));
        var floor = level.clip(new ClipContext(center, center.subtract(0, halfHeight + 0.1D, 0), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, grabber));
        double feet = floor.getType() == HitResult.Type.MISS ? center.y - halfHeight : floor.getLocation().y + 0.1D;
        return new Vec3(center.x - eye.x, feet - eye.y, center.z - eye.z);
    }

    /** The closest spot to where the victim is being held that isn't inside a block. */
    public static Vec3 releasePosition(Hold hold, Entity victim) {
        var held = holdPosition(hold, victim);
        var safe = hold.grabber.position();

        for (int i = 0; i <= 10; i++) {
            var pos = held.lerp(safe, i / 10D);
            for (double lift : new double[]{0D, 0.5D, 1D}) {
                var lifted = pos.add(0, lift, 0);
                if (victim.level().noCollision(victim, victim.getDimensions(victim.getPose()).makeBoundingBox(lifted).deflate(1.0E-4))) {
                    return lifted;
                }
            }
        }

        return safe;
    }

    public static float smooth(float t) {
        t = Mth.clamp(t, 0F, 1F);
        return t * t * (3F - 2F * t);
    }
}
