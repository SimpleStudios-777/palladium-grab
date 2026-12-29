package com.palladiumgrab.grab;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.Nullable;

/** Added to every entity. Tells both the server and the clients who is holding whom. */
public interface GrabLinked {

    @Nullable
    Hold palladiumGrab$getHold();

    void palladiumGrab$setHold(@Nullable Hold hold);

    @Nullable
    static Hold hold(Entity entity) {
        return ((GrabLinked) entity).palladiumGrab$getHold();
    }

    static void setHold(Entity entity, @Nullable Hold hold) {
        ((GrabLinked) entity).palladiumGrab$setHold(hold);
    }

    @Nullable
    static Player heldBy(Entity entity) {
        var hold = hold(entity);
        return hold == null ? null : hold.grabber;
    }
}
