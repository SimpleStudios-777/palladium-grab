package com.palladiumgrab.client.mixin;

import com.palladiumgrab.client.GrabEffects;
import com.palladiumgrab.client.GrabFrame;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    private float xRot;
    @Shadow
    private float yRot;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Inject(method = "setup", at = @At("TAIL"))
    private void palladiumGrab$heldView(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTicks, CallbackInfo ci) {
        var eye = detached ? null : GrabFrame.heldEyePosition(entity, partialTicks);
        if (eye != null) {
            this.setPosition(eye);
        }

        float yaw = GrabEffects.shake(partialTicks, false);
        float pitch = GrabEffects.shake(partialTicks, true);
        if (yaw != 0F || pitch != 0F) {
            this.setRotation(this.yRot + yaw, this.xRot + pitch);
        }
    }
}
