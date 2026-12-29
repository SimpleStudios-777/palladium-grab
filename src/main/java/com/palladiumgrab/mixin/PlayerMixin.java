package com.palladiumgrab.mixin;

import com.palladiumgrab.grab.GrabLinked;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Player.class)
public abstract class PlayerMixin {

    /** Sneaking gets you off a horse, not out of a grab. */
    @Inject(method = "wantsToStopRiding", at = @At("HEAD"), cancellable = true)
    private void palladiumGrab$noSneakEscape(CallbackInfoReturnable<Boolean> cir) {
        if (GrabLinked.heldBy((Player) (Object) this) != null) {
            cir.setReturnValue(false);
        }
    }
}
