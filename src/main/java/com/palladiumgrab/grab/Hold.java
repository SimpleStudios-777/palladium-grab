package com.palladiumgrab.grab;

import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** What an entity knows about being held. The server and every client have their own copy. */
public class Hold {

    public final Player grabber;
    public final GrabStyle style;
    /** Whether the held player may hit things. */
    public final boolean canAttack;
    /** How far away a telekinesis victim floats. */
    public float distance;

    /** Telekinesis victims drift after the grabber's view instead of being glued to it. Measured from the grabber's eyes. */
    @Nullable
    Vec3 drift;
    int driftTick = -1;

    public Hold(Player grabber, GrabStyle style, float distance, boolean canAttack) {
        this.grabber = grabber;
        this.style = style;
        this.distance = distance;
        this.canAttack = canAttack;
    }
}
