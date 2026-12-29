package com.palladiumgrab.grab;

import com.palladiumgrab.mixin.LivingEntityAccessor;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;

/** The held side of a grab: how close they are to breaking free. */
class Struggle {

    private final GrabSession session;
    private float done = 0F;
    private boolean wasJumping = false;

    Struggle(GrabSession session) {
        this.session = session;
    }

    /** 0 at first, 1 when they break free. */
    float progress() {
        int needed = this.session.settings.escapePresses;
        return needed <= 0 ? 0F : Mth.clamp(this.done / needed, 0F, 1F);
    }

    void tick() {
        var settings = this.session.settings;
        var victim = this.session.victim;

        if (!(victim instanceof ServerPlayer) && settings.mobEscapeTime > 0 && this.session.ticks >= settings.mobEscapeTime) {
            GrabManager.breakFree(this.session);
            return;
        }

        boolean jumping = victim instanceof ServerPlayer && ((LivingEntityAccessor) victim).palladiumGrab$isJumping();
        if (settings.escapeByJumping && jumping && !this.wasJumping) {
            this.add(1F);
        } else if (this.session.ticks % 20 == 0) {
            this.done = Math.max(0F, this.done - settings.escapeDecay);
        }
        this.wasJumping = jumping;
    }

    void add(float presses) {
        if (this.session.settings.escapePresses <= 0) {
            return;
        }
        this.done += presses;
        GrabNetworking.sendStruggle(this.session);
        GrabNetworking.sendEffect(this.session, this.session.settings.struggleEffect, this.progress());
        if (this.progress() >= 1F) {
            GrabManager.breakFree(this.session);
        }
    }

    /** Switching to another hold keeps them just as close to breaking free. */
    void rescale(float progress) {
        this.done = progress * this.session.settings.escapePresses;
    }
}
