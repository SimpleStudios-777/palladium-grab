package com.palladiumgrab.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.palladiumgrab.client.GrabAnimation.Bone;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;

/** Draws your real arms holding the victim in first person, in place of Minecraft's floating hand. */
public class FirstPersonGrab {

    public static boolean isActive() {
        var player = Minecraft.getInstance().player;
        if (player == null || !GrabFrame.isFirstPerson(player)) {
            return false;
        }
        var grab = ClientGrabs.byGrabber(player);
        if (grab == null) {
            return ClientActions.get(player) != null;
        }
        var animation = grab.animation();
        return animation != null && animation.firstPerson();
    }

    static void render(WorldRenderContext context) {
        if (!isActive()) {
            return;
        }

        var minecraft = Minecraft.getInstance();
        var player = minecraft.player;
        float partialTicks = context.tickDelta();
        var pose = GrabPoseAnimation.grabberPose(player, partialTicks);
        if (pose == null || player.isInvisible() || !(minecraft.getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer)) {
            return;
        }

        var model = renderer.getModel();
        PoseStack poseStack = context.matrixStack();
        poseStack.pushPose();
        var origin = GrabFrame.lerpedPosition(player, partialTicks).subtract(context.camera().getPosition());
        poseStack.translate(origin.x, origin.y, origin.z);
        var body = GrabFrame.viewFrame(player, partialTicks).last();
        poseStack.last().pose().mul(body.pose());
        poseStack.last().normal().mul(body.normal());
        poseStack.scale(-1F, -1F, 1F);
        poseStack.scale(0.9375F, 0.9375F, 0.9375F);
        poseStack.translate(0F, -1.501F, 0F);

        var buffers = minecraft.renderBuffers().bufferSource();
        var type = RenderType.entityTranslucent(player.getSkinTextureLocation());
        var consumer = buffers.getBuffer(type);
        int light = minecraft.getEntityRenderDispatcher().getPackedLightCoords(player, partialTicks);

        for (boolean right : new boolean[]{true, false}) {
            ModelPart arm = right ? model.rightArm : model.leftArm;
            ModelPart sleeve = right ? model.rightSleeve : model.leftSleeve;
            var armPose = pose.grabber.get(right ? Bone.RIGHT_ARM : Bone.LEFT_ARM);
            if (armPose == null || armPose.weight() < 0.05F) {
                continue;
            }
            arm.resetPose();
            GrabPoseAnimation.turn(arm, armPose.rotation(), armPose.weight());
            arm.x -= armPose.move().x * armPose.weight();
            arm.y -= armPose.move().y * armPose.weight();
            arm.z -= armPose.move().z * armPose.weight();
            sleeve.copyFrom(arm);
            arm.visible = sleeve.visible = true;
            arm.render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY);
            sleeve.render(poseStack, consumer, light, OverlayTexture.NO_OVERLAY);
        }

        buffers.endBatch(type);
        poseStack.popPose();
    }
}
