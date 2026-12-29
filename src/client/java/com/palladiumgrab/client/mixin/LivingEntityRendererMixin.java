package com.palladiumgrab.client.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.palladiumgrab.PalladiumGrab;
import com.palladiumgrab.client.ClientGrabs;
import com.palladiumgrab.client.ClientThrows;
import com.palladiumgrab.client.GrabEffects;
import com.palladiumgrab.client.GrabFrame;
import com.palladiumgrab.client.GrabPoseAnimation;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class LivingEntityRendererMixin<T extends LivingEntity, M extends EntityModel<T>> {

    @Unique
    private static final ResourceLocation palladiumGrab$ENERGY = PalladiumGrab.id("textures/entity/telekinesis.png");

    @Shadow
    protected M model;

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/LivingEntityRenderer;setupRotations(Lnet/minecraft/world/entity/LivingEntity;Lcom/mojang/blaze3d/vertex/PoseStack;FFF)V"))
    private void palladiumGrab$attach(LivingEntityRenderer<T, M> renderer, LivingEntity entity, PoseStack poseStack, float age, float bodyYaw, float partialTicks, Operation<Void> original) {
        var grab = ClientGrabs.byVictim(entity);
        var thrown = ClientThrows.get(entity);

        if (grab == null && thrown == null) {
            original.call(renderer, entity, poseStack, age, bodyYaw, partialTicks);
            return;
        }

        var before = new Matrix4f(poseStack.last().pose());
        var normalBefore = new Matrix3f(poseStack.last().normal());
        original.call(renderer, entity, poseStack, age, bodyYaw, partialTicks);
        GrabFrame.attach(entity, grab, thrown, poseStack, before, normalBefore, partialTicks);
    }

    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;setupAnim(Lnet/minecraft/world/entity/Entity;FFFFF)V", shift = At.Shift.AFTER))
    private void palladiumGrab$poseMob(T entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        if (!(entity instanceof Player) && this.model instanceof HumanoidModel<?> humanoid) {
            GrabPoseAnimation.applyToMob(entity, humanoid, partialTicks);
        }
    }

    /** The energy shell around someone held with telekinesis. */
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;IIFFFF)V", shift = At.Shift.AFTER))
    private void palladiumGrab$glow(T entity, float yaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffers, int light, CallbackInfo ci) {
        float glow = GrabEffects.glow(entity, partialTicks);
        if (glow > 0F) {
            int color = GrabEffects.glowColor(entity);
            float scroll = (entity.tickCount + partialTicks) * 0.012F % 1F;
            float brightness = 0.75F * glow;
            this.model.renderToBuffer(poseStack, buffers.getBuffer(RenderType.energySwirl(palladiumGrab$ENERGY, scroll, scroll)), 0xF000F0, OverlayTexture.NO_OVERLAY,
                    (color >> 16 & 255) / 255F * brightness, (color >> 8 & 255) / 255F * brightness, (color & 255) / 255F * brightness, 1F);
        }
    }
}
