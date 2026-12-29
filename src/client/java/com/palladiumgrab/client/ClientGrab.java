package com.palladiumgrab.client;

import com.palladiumgrab.client.GrabAnimation.Bone;
import com.palladiumgrab.client.GrabAnimation.BonePose;
import com.palladiumgrab.client.GrabAnimation.Pose;
import com.palladiumgrab.grab.GrabInfo;
import com.palladiumgrab.grab.GrabMath;
import com.palladiumgrab.grab.GrabStyle;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.threetag.palladium.entity.PalladiumPlayerExtension;
import org.jetbrains.annotations.Nullable;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** One grab as seen by this client, from the first reach until both bodies have eased back to normal. */
public class ClientGrab {

    static final float RELEASE_TICKS = 6F;
    private static final float SWITCH_TICKS = 7F;

    final int grabberId;
    final int victimId;
    GrabInfo info;
    private final boolean joinedLate;
    int ticks;
    int releaseTicks = -1;
    @Nullable
    Player grabber;
    @Nullable
    LivingEntity victim;

    /** The hold before switching to this one. */
    @Nullable
    private ResourceLocation previousAnimation;
    private int switchTicks = 0;

    /** Where the victim stood compared to the grabber when the grab started. */
    Vec3 startOffset = Vec3.ZERO;
    Quaternionf startRotation = new Quaternionf();
    /** Where the victim was last drawn, so letting go starts from there. */
    @Nullable
    Vec3 lastDrawnPosition;
    Quaternionf lastDrawnRotation = new Quaternionf();
    @Nullable
    Vec3 releaseOffset;

    private float air = -1F, airO;
    /** The victim's body swings like it has weight. x is forwards and backwards, z is sideways, in degrees. */
    private float swayX, swayXO, swayXSpeed;
    private float swayZ, swayZO, swayZSpeed;
    @Nullable
    private Vec3 lastPosition;
    private Vec3 lastVelocity = Vec3.ZERO;

    ClientGrab(int grabberId, int victimId, GrabInfo info) {
        this.grabberId = grabberId;
        this.victimId = victimId;
        this.info = info;
        this.ticks = info.ticks();
        this.joinedLate = info.ticks() > 2;
    }

    void switchTo(GrabInfo info) {
        this.previousAnimation = this.info.animation();
        this.switchTicks = 0;
        this.info = info;
        this.jolt(0F, 5F);
    }

    public boolean isReleasing() {
        return this.releaseTicks >= 0;
    }

    public float time(float partialTicks) {
        return this.ticks + partialTicks;
    }

    /** How strongly the arms and legs follow the animation. */
    public float poseWeight(float partialTicks) {
        if (this.isReleasing()) {
            return 1F - GrabMath.smooth((this.releaseTicks + partialTicks) / RELEASE_TICKS);
        }
        return this.joinedLate ? 1F : GrabMath.smooth(this.time(partialTicks) / 3F);
    }

    /** How far the victim has been pulled in from where they stood. */
    public float pullIn(float partialTicks) {
        var animation = this.animation();
        return this.joinedLate || animation == null || this.info.style() == GrabStyle.TELEKINESIS ? 1F
                : GrabMath.smooth(this.time(partialTicks) / animation.grab().length());
    }

    @Nullable
    public GrabAnimation animation() {
        return GrabAnimations.get(this.info.animation());
    }

    float air(float partialTicks) {
        return Mth.lerp(partialTicks, this.airO, Math.max(0F, this.air));
    }

    /** Gives the victim's body a shove, for hits and struggling. */
    void jolt(float x, float z) {
        this.swayXSpeed += x;
        this.swayZSpeed += z;
    }

    void tick() {
        this.ticks++;
        this.switchTicks++;
        if (this.grabber == null || this.victim == null) {
            return;
        }

        if (!this.isReleasing()) {
            GrabMath.faceForward(this.grabber);
        }

        float air = GrabMath.airborne(this.grabber);
        this.airO = this.air < 0F ? air : this.air;
        this.air = this.airO + (air - this.airO) * 0.4F;

        var body = this.info.style() == GrabStyle.TELEKINESIS ? this.victim : this.grabber;
        var velocity = this.lastPosition == null ? Vec3.ZERO : body.position().subtract(this.lastPosition);
        if (velocity.lengthSqr() > 100D) {
            velocity = Vec3.ZERO;
        }
        this.lastPosition = body.position();
        var push = velocity.subtract(this.lastVelocity);
        this.lastVelocity = velocity;

        // Legs trail behind when the pair moves, and swing on when they stop or turn.
        double yaw = Math.toRadians(this.grabber.yBodyRot);
        var forward = new Vec3(-Math.sin(yaw), 0, Math.cos(yaw));
        var right = new Vec3(-Math.cos(yaw), 0, -Math.sin(yaw));
        float steady = 1F - 0.8F * GrabMath.propulsion(this.grabber, 1F);
        float targetX = (float) -(velocity.dot(forward) * 45D * steady + push.dot(forward) * 90D);
        float targetZ = (float) (velocity.dot(right) * 45D * steady + push.dot(right) * 90D);

        this.swayXO = this.swayX;
        this.swayZO = this.swayZ;
        this.swayXSpeed = (this.swayXSpeed + (Mth.clamp(targetX, -35F, 35F) - this.swayX) * 0.16F) * 0.74F;
        this.swayZSpeed = (this.swayZSpeed + (Mth.clamp(targetZ, -30F, 30F) - this.swayZ) * 0.16F) * 0.74F;
        this.swayX = Mth.clamp(this.swayX + this.swayXSpeed, -40F, 40F);
        this.swayZ = Mth.clamp(this.swayZ + this.swayZSpeed, -35F, 35F);
    }

    @Nullable
    public Pose pose(float partialTicks) {
        var animation = this.animation();
        if (animation == null || this.grabber == null || this.victim == null) {
            return null;
        }

        float time = this.time(partialTicks);
        float air = this.air(partialTicks);
        float propulsion = Mth.clamp(GrabMath.propulsion(this.grabber, partialTicks), 0F, 1F);
        if (this.info.style() == GrabStyle.FEET) {
            // Flying straight up, the hero is upright again and the victim should hang below, not in front.
            propulsion *= Mth.clamp((this.grabber.getViewXRot(partialTicks) + 80F) / 80F, 0F, 1F);
        }
        boolean firstPerson = GrabFrame.isFirstPerson(this.grabber);
        var pose = animation.sample(time, air, propulsion, firstPerson);

        if (this.previousAnimation != null && this.switchTicks < SWITCH_TICKS) {
            var previous = GrabAnimations.get(this.previousAnimation);
            if (previous != null) {
                pose = Pose.blend(previous.sample(time, air, propulsion, firstPerson), pose, GrabMath.smooth((this.switchTicks + partialTicks) / SWITCH_TICKS));
            }
        }

        if (!firstPerson) {
            for (Bone bone : animation.look()) {
                float pitch = this.grabber.getViewXRot(partialTicks);
                float yaw = Mth.wrapDegrees(this.grabber.getViewYRot(partialTicks) - Mth.rotLerp(partialTicks, this.grabber.yBodyRotO, this.grabber.yBodyRot));
                pose.turn(pose.grabber, bone, pitch - propulsion * (pitch + 80F), yaw * (1F - propulsion), 0F);
            }
        }

        this.addSway(pose, partialTicks, propulsion, animation.sway());
        pose.fade(this.poseWeight(partialTicks));

        var action = ClientActions.get(this.grabber);
        if (action != null) {
            // Someone who was just thrown has left the shared animation, but the thrower still finishes theirs.
            action.overlay(pose, partialTicks, !this.isReleasing(), firstPerson);
        }
        return pose;
    }

    private void addSway(Pose pose, float partialTicks, float propulsion, float amount) {
        float x = Mth.lerp(partialTicks, this.swayXO, this.swayX);
        float z = Mth.lerp(partialTicks, this.swayZO, this.swayZ);

        // Turning hard swings the victim outwards.
        if (propulsion > 0F && this.grabber instanceof PalladiumPlayerExtension ext) {
            z += Mth.clamp(ext.palladium$getFlightHandler().getYawDelta(partialTicks) * 0.8F, -14F, 14F) * propulsion;
        }

        // Each step of the grabber bounces them a little.
        if (!this.grabber.isPassenger() && this.air(partialTicks) < 0.5F) {
            float speed = Math.min(1F, this.grabber.walkAnimation.speed(partialTicks));
            float step = this.grabber.walkAnimation.position(partialTicks) * 0.6662F;
            pose.position.y += Math.abs(Mth.cos(step)) * 0.05F * speed * amount;
            z += Mth.sin(step) * 3F * speed;
        }

        x *= amount;
        z *= amount;
        float body = this.info.style() == GrabStyle.FEET && this.air(partialTicks) < 0.5F ? 0.1F : 0.45F;
        pose.rotation.x += x * body;
        pose.rotation.z += z * body;
        for (Bone leg : new Bone[]{Bone.RIGHT_LEG, Bone.LEFT_LEG}) {
            pose.turn(pose.victim, leg, x * 0.8F, 0F, z * 0.7F);
        }
        for (Bone arm : new Bone[]{Bone.RIGHT_ARM, Bone.LEFT_ARM}) {
            pose.turn(pose.victim, arm, x * 0.15F, 0F, 0F);
        }

        if (!pose.victim.containsKey(Bone.HEAD)) {
            this.addLook(pose, partialTicks, propulsion, x);
        }
    }

    /** Held players can still look around, as far as a neck allows. */
    private void addLook(Pose pose, float partialTicks, float propulsion, float sway) {
        // In first person the pair follows the camera instead of the body.
        boolean followsView = GrabFrame.isFirstPerson(this.grabber) && this.animation().firstPerson() && this.info.style() != GrabStyle.TELEKINESIS;
        float bodyYaw = (followsView ? this.grabber.getViewYRot(partialTicks) : Mth.rotLerp(partialTicks, this.grabber.yBodyRotO, this.grabber.yBodyRot))
                + 180F + pose.rotation.y;
        float freedom = 1F - 0.7F * propulsion;
        float yaw = Mth.clamp(Mth.wrapDegrees(Mth.rotLerp(partialTicks, this.victim.yHeadRotO, this.victim.yHeadRot) - bodyYaw), -55F, 55F);
        float pitch = Mth.clamp(this.victim.getViewXRot(partialTicks), -45F, 45F);
        pose.victim.put(Bone.HEAD, new BonePose(new Vector3f(pitch * freedom - sway * 0.3F, yaw * freedom, 0F), new Vector3f(), 1F));
    }
}
