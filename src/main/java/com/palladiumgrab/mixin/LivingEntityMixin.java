package com.palladiumgrab.mixin;

import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabMath;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin {

    /** Lets go where they were held instead of on top of their head. */
    @Inject(method = "dismountVehicle", at = @At("HEAD"), cancellable = true)
    private void palladiumGrab$release(Entity vehicle, CallbackInfo ci) {
        var self = (LivingEntity) (Object) this;
        var hold = GrabLinked.hold(self);

        if (hold != null && hold.grabber == vehicle && !self.isRemoved()) {
            var pos = GrabMath.releasePosition(hold, self);
            self.dismountTo(pos.x, pos.y, pos.z);
            ci.cancel();
        }
    }
}
