package com.palladiumgrab.test.mixin;

import com.palladiumgrab.test.GrabTest;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
public abstract class CameraMixin {

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Inject(method = "setup", at = @At("TAIL"))
    private void orbit(BlockGetter level, Entity entity, boolean detached, boolean mirrored, float partialTicks, CallbackInfo ci) {
        if (GrabTest.orbit == null || !detached) {
            return;
        }
        // yaw offset from the player, pitch, distance
        float yaw = Mth.rotLerp(partialTicks, entity.yRotO, entity.getYRot()) + GrabTest.orbit[0];
        float pitch = GrabTest.orbit[1];
        this.setRotation(yaw, pitch);
        var look = net.minecraft.world.phys.Vec3.directionFromRotation(pitch, yaw);
        this.setPosition(Mth.lerp(partialTicks, entity.xOld, entity.getX()) - look.x * GrabTest.orbit[2],
                Mth.lerp(partialTicks, entity.yOld, entity.getY()) + 1D - look.y * GrabTest.orbit[2],
                Mth.lerp(partialTicks, entity.zOld, entity.getZ()) - look.z * GrabTest.orbit[2]);
    }
}
