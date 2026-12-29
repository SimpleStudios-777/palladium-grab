package com.palladiumgrab.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.palladiumgrab.grab.GrabStyle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.threetag.palladium.client.model.animation.PalladiumAnimationRegistry;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Works out where a held entity is drawn.
 * <p>
 * The victim is attached to the grabber's body as it is drawn, including the way Palladium leans it during flight. That
 * lean only exists while drawing, which is why grabs that follow the player's position look disconnected.
 */
public class GrabFrame {

    private static final float PLAYER_HEIGHT = 1.8F;

    public static Vec3 lerpedPosition(Entity entity, float partialTicks) {
        return new Vec3(Mth.lerp(partialTicks, entity.xOld, entity.getX()),
                Mth.lerp(partialTicks, entity.yOld, entity.getY()),
                Mth.lerp(partialTicks, entity.zOld, entity.getZ()));
    }

    public static boolean isFirstPerson(Entity entity) {
        var minecraft = Minecraft.getInstance();
        return entity == minecraft.getCameraEntity() && minecraft.options.getCameraType().isFirstPerson();
    }

    /**
     * Stands in for the grabber's body in first person, where it isn't drawn. Follows the view, and sits lower and further
     * out than the real body to keep the middle of the screen clear.
     */
    public static PoseStack viewFrame(LivingEntity grabber, float partialTicks) {
        var poseStack = new PoseStack();
        var eye = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().subtract(lerpedPosition(grabber, partialTicks));
        poseStack.translate(eye.x, eye.y, eye.z);
        poseStack.mulPose(Axis.YP.rotationDegrees(180F - grabber.getViewYRot(partialTicks)));
        poseStack.mulPose(Axis.XP.rotationDegrees(-grabber.getViewXRot(partialTicks) * 0.85F));
        poseStack.translate(0F, -1.84F, -0.45F);
        return poseStack;
    }

    /** The grabber's body as it is drawn, starting from their feet: +X is their right, +Y is up along the body, -Z is forward. */
    private static PoseStack bodyFrame(LivingEntity grabber, float partialTicks) {
        var poseStack = new PoseStack();
        if (grabber.isCrouching()) {
            poseStack.translate(0F, -0.125F, 0F);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(180F - Mth.rotLerp(partialTicks, grabber.yBodyRotO, grabber.yBodyRot)));

        if (grabber instanceof AbstractClientPlayer player
                && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
            PalladiumAnimationRegistry.getBodyAnimation(player, renderer.getModel(), partialTicks).apply(poseStack);
        }
        return poseStack;
    }

    /** Where the victim's feet are drawn in the world, and which way their body is turned. */
    private record Held(Vec3 position, Quaternionf rotation) {
    }

    @Nullable
    private static Held held(ClientGrab grab, float partialTicks) {
        var grabber = grab.grabber;
        var victim = grab.victim;
        var animation = grab.animation();
        var pose = grab.pose(partialTicks);
        if (grabber == null || victim == null || animation == null || pose == null) {
            return null;
        }

        var grabberPos = lerpedPosition(grabber, partialTicks);
        // Crouching players shrink, but that shouldn't move them around in the hold.
        float height = victim instanceof Player ? PLAYER_HEIGHT : victim.getBbHeight();
        PoseStack body;

        if (grab.info.style() == GrabStyle.TELEKINESIS) {
            // Floats on its own, always facing the grabber.
            var floating = lerpedPosition(victim, partialTicks).subtract(grabberPos);
            body = new PoseStack();
            body.translate(floating.x, floating.y, floating.z);
            body.mulPose(Axis.YP.rotationDegrees((float) Math.toDegrees(Math.atan2(-floating.x, -floating.z))));
            body.translate(pose.position.x, pose.position.y, -pose.position.z);
        } else {
            body = animation.firstPerson() && isFirstPerson(grabber) ? viewFrame(grabber, partialTicks) : bodyFrame(grabber, partialTicks);
            float lift, width = Math.max(0F, (victim.getBbWidth() - 0.6F) / 2F);
            if (grab.info.style() == GrabStyle.FEET) {
                // Held by the shoulders in the air, lying flat on the ground.
                lift = (PLAYER_HEIGHT - height) * Mth.lerp(grab.air(partialTicks), 0.5F, 0.83F);
            } else {
                // Bigger mobs are held further out, and every mob is held around the chest.
                lift = (PLAYER_HEIGHT - height) * 0.7F;
            }
            body.translate(pose.position.x, pose.position.y + lift, -pose.position.z - width);
        }

        body.translate(0F, height / 2F, 0F);
        body.mulPose(Axis.YP.rotationDegrees(180F + pose.rotation.y));
        body.mulPose(Axis.XP.rotationDegrees(-pose.rotation.x));
        body.mulPose(Axis.ZP.rotationDegrees(pose.rotation.z));
        body.translate(0F, -height / 2F, 0F);

        var matrix = body.last().pose();
        var local = matrix.getTranslation(new Vector3f());
        var position = grabberPos.add(local.x, local.y, local.z);
        var rotation = matrix.getNormalizedRotation(new Quaternionf());

        float pull = grab.pullIn(partialTicks);
        if (pull < 1F) {
            position = grabberPos.add(grab.startOffset).lerp(position, pull);
            rotation = new Quaternionf(grab.startRotation).slerp(rotation, pull);
        }
        return new Held(position, rotation);
    }

    /**
     * Where a held player looks out from. Their hitbox stands upright while their body leans with the hero, so without
     * this the camera would end up inside the hero during flight.
     */
    @Nullable
    public static Vec3 heldEyePosition(Entity victim, float partialTicks) {
        var grab = ClientGrabs.byVictim(victim);
        var held = grab == null || grab.isReleasing() ? null : held(grab, partialTicks);
        if (held == null) {
            return null;
        }
        var eye = held.rotation.transform(new Vector3f(0F, victim.getEyeHeight(), 0F));
        return held.position.add(eye.x, eye.y, eye.z);
    }

    /**
     * Replaces the victim's own rotation while they are held or thrown, and eases in and out of it.
     *
     * @param poseStack already turned the normal way by Minecraft
     * @param before    the matrix from before that turn
     */
    public static void attach(LivingEntity victim, @Nullable ClientGrab grab, @Nullable ClientThrows.Thrown thrown, PoseStack poseStack,
                              Matrix4f before, Matrix3f normalBefore, float partialTicks) {
        var own = new Matrix4f(before).invert().mul(poseStack.last().pose());
        var position = new Vector3f();
        var rotation = own.getNormalizedRotation(new Quaternionf());
        boolean held = false;

        if (grab != null && !grab.isReleasing()) {
            var hold = held(grab, partialTicks);
            if (hold != null) {
                position = hold.position.subtract(lerpedPosition(victim, partialTicks)).toVector3f();
                rotation = hold.rotation;
                grab.lastDrawnPosition = hold.position;
                grab.lastDrawnRotation = new Quaternionf(rotation);
                held = true;
            }
        }

        if (!held) {
            if (thrown != null) {
                // Turns around the middle of their body.
                var tilt = thrown.tilt(partialTicks);
                float middle = victim.getBbHeight() / 2F;
                position = new Vector3f(0F, middle, 0F).sub(tilt.transform(new Vector3f(0F, middle, 0F)));
                rotation = tilt.mul(rotation, new Quaternionf());
            }
            if (grab != null && grab.lastDrawnPosition != null) {
                if (grab.releaseOffset == null) {
                    grab.releaseOffset = grab.lastDrawnPosition.subtract(lerpedPosition(victim, partialTicks));
                }
                float left = grab.poseWeight(partialTicks);
                position.lerp(grab.releaseOffset.toVector3f(), left);
                rotation.slerp(grab.lastDrawnRotation, left);
            } else if (thrown == null) {
                return;
            }
        }

        poseStack.last().pose().set(before).translate(position).rotate(rotation);
        poseStack.last().normal().set(normalBefore).rotate(rotation);
    }
}
