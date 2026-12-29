package com.palladiumgrab.client;

import com.palladiumgrab.client.GrabAnimation.Bone;
import com.palladiumgrab.client.GrabAnimation.BonePose;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.threetag.palladium.client.model.animation.PalladiumAnimation;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.Map;

/** Poses both players. Runs after Palladium's own animations, so holding someone wins over the flying arms. */
public class GrabPoseAnimation extends PalladiumAnimation {

    public GrabPoseAnimation() {
        super(1000);
    }

    @Override
    public void animate(Builder builder, AbstractClientPlayer player, HumanoidModel<?> model, FirstPersonContext context, float partialTicks) {
        if (context.firstPerson()) {
            return;
        }

        var pose = grabberPose(player, partialTicks);
        if (pose != null) {
            apply(builder, pose.grabber);
        }

        var held = ClientGrabs.byVictim(player);
        var thrown = ClientThrows.get(player);
        if (held != null) {
            var heldPose = held.pose(partialTicks);
            if (heldPose != null) {
                apply(builder, heldPose.victim);
                // The victim's own flying lean must not stack on top of the grabber's.
                builder.get(PlayerModelPart.BODY).setXRot(0F).setYRot(0F).setZRot(0F).setY(0F).setY2(0F).multiplier(held.poseWeight(partialTicks));
            }
        } else if (thrown != null) {
            apply(builder, thrown.pose(partialTicks));
        }
    }

    /** What the arms and body of someone holding, pushing or punching are doing. */
    @Nullable
    static GrabAnimation.Pose grabberPose(Entity player, float partialTicks) {
        var grab = ClientGrabs.byGrabber(player);
        if (grab != null) {
            return grab.pose(partialTicks);
        }

        var action = ClientActions.get(player);
        if (action == null) {
            return null;
        }
        var pose = new GrabAnimation.Pose();
        action.overlay(pose, partialTicks, false, GrabFrame.isFirstPerson(player));
        return pose;
    }

    private static void apply(Builder builder, Map<Bone, BonePose> bones) {
        bones.forEach((bone, pose) -> {
            var rotation = pose.rotation();
            var move = pose.move();
            var part = builder.get(part(bone)).multiplier(pose.weight());

            if (bone == Bone.BODY) {
                // Added to the lean Palladium gives a flying body.
                part.rotateXDegrees(-rotation.x).rotateYDegrees(-rotation.y).rotateZDegrees(rotation.z).moveX(move.x).moveY(move.y).moveZ(-move.z);
                return;
            }

            part.setXRotShortestDegrees(rotation.x).setYRotShortestDegrees(rotation.y).setZRotShortestDegrees(rotation.z);
            // Model parts have their right and up the other way around.
            if (move.x != 0F || move.y != 0F || move.z != 0F) {
                part.moveX(-move.x).moveY(-move.y).moveZ(-move.z);
            }
        });
    }

    private static PlayerModelPart part(Bone bone) {
        return switch (bone) {
            case BODY -> PlayerModelPart.BODY;
            case HEAD -> PlayerModelPart.HEAD;
            case CHEST -> PlayerModelPart.CHEST;
            case RIGHT_ARM -> PlayerModelPart.RIGHT_ARM;
            case LEFT_ARM -> PlayerModelPart.LEFT_ARM;
            case RIGHT_LEG -> PlayerModelPart.RIGHT_LEG;
            case LEFT_LEG -> PlayerModelPart.LEFT_LEG;
        };
    }

    /** Palladium only animates players, so zombies and other mobs with arms and legs are posed here. */
    public static void applyToMob(LivingEntity entity, HumanoidModel<?> model, float partialTicks) {
        var grab = ClientGrabs.byVictim(entity);
        var thrown = ClientThrows.get(entity);
        Map<Bone, BonePose> bones = null;

        if (grab != null) {
            var pose = grab.pose(partialTicks);
            bones = pose == null ? null : pose.victim;
        } else if (thrown != null) {
            bones = thrown.pose(partialTicks);
        }
        if (bones == null) {
            return;
        }

        bones.forEach((bone, pose) -> {
            var part = modelPart(model, bone);
            if (part != null) {
                turn(part, pose.rotation(), pose.weight());
            }
        });
        model.hat.copyFrom(model.head);
    }

    @Nullable
    static ModelPart modelPart(HumanoidModel<?> model, Bone bone) {
        return switch (bone) {
            case BODY -> null;
            case HEAD -> model.head;
            case CHEST -> model.body;
            case RIGHT_ARM -> model.rightArm;
            case LEFT_ARM -> model.leftArm;
            case RIGHT_LEG -> model.rightLeg;
            case LEFT_LEG -> model.leftLeg;
        };
    }

    static void turn(ModelPart part, Vector3f degrees, float weight) {
        part.xRot = Mth.rotLerp(weight, part.xRot * Mth.RAD_TO_DEG, degrees.x) * Mth.DEG_TO_RAD;
        part.yRot = Mth.rotLerp(weight, part.yRot * Mth.RAD_TO_DEG, degrees.y) * Mth.DEG_TO_RAD;
        part.zRot = Mth.rotLerp(weight, part.zRot * Mth.RAD_TO_DEG, degrees.z) * Mth.DEG_TO_RAD;
    }
}
