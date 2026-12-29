package com.palladiumgrab.mixin;

import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabMath;
import com.palladiumgrab.grab.Hold;
import net.minecraft.world.entity.Entity;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Entity.class)
public abstract class EntityMixin implements GrabLinked {

    @Unique
    private Hold palladiumGrab$hold;

    @Override
    public @Nullable Hold palladiumGrab$getHold() {
        return this.palladiumGrab$hold;
    }

    @Override
    public void palladiumGrab$setHold(@Nullable Hold hold) {
        this.palladiumGrab$hold = hold;
    }

    @Inject(method = "positionRider(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity$MoveFunction;)V", at = @At("HEAD"), cancellable = true)
    private void palladiumGrab$holdPosition(Entity passenger, Entity.MoveFunction move, CallbackInfo ci) {
        var hold = GrabLinked.hold(passenger);
        if (hold != null && hold.grabber == (Object) this) {
            GrabMath.drift(hold, passenger);
            var pos = GrabMath.holdPosition(hold, passenger);
            move.accept(passenger, pos.x, pos.y, pos.z);
            ci.cancel();
        }
    }
}
