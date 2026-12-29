package com.palladiumgrab.grab;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** One active grab on the server. */
class GrabSession {

    final ServerPlayer grabber;
    final LivingEntity victim;
    GrabSettings settings;
    Hold hold;
    final Struggle struggle = new Struggle(this);
    /** The punch or slam that is happening right now. */
    @Nullable
    GrabMoves.Move move;
    int attacks = 0;
    int ticks = 0;
    float damageTaken = 0F;
    Vec3 lastPosition;
    Vec3 velocity = Vec3.ZERO;

    GrabSession(ServerPlayer grabber, LivingEntity victim, GrabSettings settings) {
        this.grabber = grabber;
        this.victim = victim;
        this.lastPosition = grabber.position();
        this.use(settings);
    }

    void use(GrabSettings settings) {
        this.settings = settings;
        this.hold = new Hold(this.grabber, settings.style, settings.distance, settings.victimCanAttack);
    }

    GrabInfo info() {
        return new GrabInfo(this.settings.animation, this.ticks, this.hold.style, this.hold.distance, this.hold.canAttack, this.settings.glow, this.settings.color);
    }

    /** The color for effects that want to match the grab. */
    int color() {
        return this.hold.style == GrabStyle.TELEKINESIS ? this.settings.color : EffectInfo.WHITE;
    }
}
