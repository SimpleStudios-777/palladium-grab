package com.palladiumgrab.client;

import com.palladiumgrab.client.GrabAnimation.Bone;
import com.palladiumgrab.client.GrabAnimation.Clip;
import com.palladiumgrab.client.GrabAnimation.Pose;
import com.palladiumgrab.grab.GrabMath;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.Nullable;

/** A one-off move, such as a punch or charging a throw. Played on top of the hold. */
public class ClientAction {

    private static final int STOP_TICKS = 4;

    private final ResourceLocation animation;
    private final String clip;
    final int impact;
    private final int started;
    /** Ticks until a push is fully charged, or 0. */
    final int charge;
    /** Speed towards the ground, or 0. */
    final float dive;
    int ticks;
    int stopTicks = -1;
    /** The move this one takes over from, so a throw starts from the pulled back pose. */
    @Nullable
    private ClientAction before;

    ClientAction(ResourceLocation animation, String clip, int impact, int elapsed, int charge, float dive, @Nullable ClientAction before) {
        this.animation = animation;
        this.clip = clip;
        this.impact = impact;
        this.ticks = this.started = elapsed;
        this.charge = charge;
        this.dive = dive;
        this.before = before;
        if (before != null) {
            before.before = null;
        }
    }

    @Nullable
    private Clip clip(boolean firstPerson) {
        var animation = GrabAnimations.get(this.animation);
        if (animation == null) {
            return null;
        }
        var clip = firstPerson && animation.firstPerson() ? animation.moves().get("first_person_" + this.clip) : null;
        return clip != null ? clip : animation.moves().get(this.clip);
    }

    float chargeLevel(float partialTicks) {
        return this.charge <= 0 ? 0F : Mth.clamp((this.ticks + partialTicks) / this.charge, 0F, 1F);
    }

    private boolean untilStopped() {
        return this.charge > 0 || this.dive > 0F;
    }

    /** Fits the part before the impact into the windup. */
    private float clipTime(Clip clip, float partialTicks) {
        float time = this.ticks + partialTicks;
        if (this.charge > 0) {
            return this.chargeLevel(partialTicks) * clip.length();
        } else if (this.impact > 0) {
            return time < this.impact ? time / this.impact * clip.impact() : clip.impact() + time - this.impact;
        }
        return time;
    }

    private float weight(Clip clip, float partialTicks) {
        float in = clip.fadeIn() <= 0F ? 1F : Mth.clamp((this.ticks - this.started + partialTicks) / clip.fadeIn(), 0F, 1F);
        float out = 1F;
        if (this.stopTicks >= 0) {
            out = 1F - (this.stopTicks + partialTicks) / STOP_TICKS;
        } else if (!this.untilStopped() && clip.fadeOut() > 0F) {
            out = (clip.length() - this.clipTime(clip, partialTicks)) / clip.fadeOut();
        }
        return smooth(in) * smooth(out);
    }

    private static float smooth(float t) {
        return GrabMath.smooth(t);
    }

    void overlay(Pose pose, float partialTicks, boolean withVictim, boolean firstPerson) {
        var clip = this.clip(firstPerson);
        if (clip == null) {
            return;
        }

        float in = clip.fadeIn() <= 0F ? 1F : Mth.clamp((this.ticks - this.started + partialTicks) / clip.fadeIn(), 0F, 1F);
        if (this.before != null && in < 1F) {
            this.before.overlayFrozen(pose, 1F - smooth(in), withVictim, firstPerson);
        }

        var move = clip.sample(this.clipTime(clip, partialTicks));
        // Arms shake once it is fully charged.
        if (this.charge > 0 && this.chargeLevel(partialTicks) >= 1F) {
            float shake = Mth.sin((this.ticks + partialTicks) * 2.6F) * clip.shake();
            for (Bone bone : new Bone[]{Bone.RIGHT_ARM, Bone.LEFT_ARM}) {
                move.turn(move.grabber, bone, shake, 0F, shake * 0.5F);
            }
        }
        pose.overlay(move, this.weight(clip, partialTicks), withVictim, clip.exact());
    }

    private void overlayFrozen(Pose pose, float weight, boolean withVictim, boolean firstPerson) {
        var clip = this.clip(firstPerson);
        if (clip != null) {
            pose.overlay(clip.sample(this.clipTime(clip, 0F)), weight * this.weight(clip, 0F), withVictim, clip.exact());
        }
    }

    /** @return true once it has played out */
    boolean tick() {
        this.ticks++;
        if (this.stopTicks >= 0) {
            return ++this.stopTicks >= STOP_TICKS;
        }
        var clip = this.clip(false);
        return clip == null || !this.untilStopped() && this.clipTime(clip, 0F) >= clip.length();
    }
}
