package com.palladiumgrab.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.palladiumgrab.grab.GrabMath;
import net.minecraft.util.GsonHelper;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * One animation for two players. Every clip has a track for the grabber and a track for the victim, so both always play
 * on the same clock.
 *
 * @param grab            the reach, played once at the start
 * @param hold            loops while standing
 * @param hover           loops in the air with room below. Same as hold if left out
 * @param fly             loops during fast flight. Same as hover if left out
 * @param firstPersonHold what the grabber sees in first person. Uses the normal clips if left out
 * @param firstPersonFly  the same, for fast flight
 * @param firstPerson     whether the pair follows the grabber's view in first person. If not, they stay where they really are
 * @param look            limbs of the grabber that point where they look
 * @param sway            how much the victim's body swings along with the movement. 1 is normal, 0 is stiff
 * @param moves           one-off clips such as charge, throw, punch and slam. These are played on top of the others. One called
 *                        first_person_punch replaces punch for the person doing it, while they are in first person
 */
public record GrabAnimation(Clip grab, Clip hold, Clip hover, Clip fly, Clip firstPersonHold, Clip firstPersonFly,
                            boolean firstPerson, Set<Bone> look, float sway, Map<String, Clip> moves) {

    public enum Bone {
        /** The whole body, for leaning into a punch. Only for the grabber. */
        BODY, HEAD, CHEST, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG
    }

    /** @param rotation in degrees
     *  @param move     right, up, forward, in pixels
     *  @param weight   how much this overrides whatever the limb was doing */
    public record BonePose(Vector3f rotation, Vector3f move, float weight) {

        BonePose withWeight(float weight) {
            return new BonePose(this.rotation, this.move, weight);
        }
    }

    /** The pose of both players at one moment. */
    public static class Pose {

        public final Map<Bone, BonePose> grabber = new EnumMap<>(Bone.class);
        public final Map<Bone, BonePose> victim = new EnumMap<>(Bone.class);
        /** Where the victim is in front of the grabber, in blocks: right, up, forward. */
        public final Vector3f position = new Vector3f();
        public final Vector3f rotation = new Vector3f();

        static Pose blend(Pose a, Pose b, float t) {
            if (t <= 0F) {
                return a;
            } else if (t >= 1F) {
                return b;
            }

            var pose = new Pose();
            blend(pose.grabber, a.grabber, b.grabber, t);
            blend(pose.victim, a.victim, b.victim, t);
            a.position.lerp(b.position, t, pose.position);
            a.rotation.lerp(b.rotation, t, pose.rotation);
            return pose;
        }

        private static void blend(Map<Bone, BonePose> out, Map<Bone, BonePose> a, Map<Bone, BonePose> b, float t) {
            for (Bone bone : Bone.values()) {
                var from = a.get(bone);
                var to = b.get(bone);
                if (from != null && to != null) {
                    out.put(bone, new BonePose(new Vector3f(from.rotation).lerp(to.rotation, t), new Vector3f(from.move).lerp(to.move, t),
                            from.weight + (to.weight - from.weight) * t));
                } else if (from != null) {
                    out.put(bone, from.withWeight(from.weight * (1F - t)));
                } else if (to != null) {
                    out.put(bone, to.withWeight(to.weight * t));
                }
            }
        }

        /**
         * Plays a move on top. Its limbs take over.
         *
         * @param exact whether the move says exactly where the victim is, or how far to shift them from where they already are
         */
        void overlay(Pose move, float weight, boolean withVictim, boolean exact) {
            overlay(this.grabber, move.grabber, weight);
            if (withVictim) {
                overlay(this.victim, move.victim, weight);
                if (exact) {
                    this.position.lerp(move.position, weight);
                    this.rotation.lerp(move.rotation, weight);
                    return;
                }
                this.position.add(new Vector3f(move.position).mul(weight));
                this.rotation.add(new Vector3f(move.rotation).mul(weight));
            }
        }

        private static void overlay(Map<Bone, BonePose> base, Map<Bone, BonePose> over, float weight) {
            over.forEach((bone, pose) -> {
                var below = base.get(bone);
                if (below == null) {
                    base.put(bone, pose.withWeight(weight));
                } else {
                    base.put(bone, new BonePose(new Vector3f(below.rotation).lerp(pose.rotation, weight),
                            new Vector3f(below.move).lerp(pose.move, weight), below.weight + (1F - below.weight) * weight));
                }
            });
        }

        void fade(float weight) {
            this.grabber.replaceAll((bone, pose) -> pose.withWeight(pose.weight * weight));
            this.victim.replaceAll((bone, pose) -> pose.withWeight(pose.weight * weight));
        }

        void turn(Map<Bone, BonePose> side, Bone bone, float x, float y, float z) {
            var pose = side.get(bone);
            if (pose != null) {
                side.put(bone, new BonePose(new Vector3f(pose.rotation).add(x, y, z), pose.move, pose.weight));
            }
        }
    }

    /**
     * @param impact  for moves: the tick at which it lands. The part before it is stretched to fit the ability's windup
     * @param fadeIn  for moves: ticks to take over from the hold
     * @param fadeOut for moves: ticks to hand back to the hold
     * @param shake   for charge: how much the arms shake once it is fully charged, in degrees
     * @param exact   for moves: whether the victim's position is exact, or a shift from where the hold has them
     */
    public record Clip(float length, boolean loop, float impact, float fadeIn, float fadeOut, float shake, boolean exact,
                       Map<Bone, Track> grabber, Map<Bone, Track> victim, Channel position, Channel rotation) {

        static final Clip EMPTY = new Clip(1F, true, 0F, 0F, 0F, 0F, false, Map.of(), Map.of(), Channel.ZERO, Channel.ZERO);

        private record Track(Channel rotation, Channel move) {
        }

        public Pose sample(float ticks) {
            float time = this.loop ? ticks % this.length : Math.min(Math.max(ticks, 0F), this.length);
            var pose = new Pose();
            this.grabber.forEach((bone, track) -> pose.grabber.put(bone, new BonePose(track.rotation.sample(time, this.loop), track.move.sample(time, this.loop), 1F)));
            this.victim.forEach((bone, track) -> pose.victim.put(bone, new BonePose(track.rotation.sample(time, this.loop), track.move.sample(time, this.loop), 1F)));
            pose.position.set(this.position.sample(time, this.loop));
            pose.rotation.set(this.rotation.sample(time, this.loop));
            return pose;
        }

        static Clip parse(JsonObject json, boolean loop) {
            float length = GsonHelper.getAsFloat(json, "length");
            if (length <= 0F) {
                throw new JsonParseException("'length' must be above 0");
            }
            var victim = GsonHelper.getAsJsonObject(json, "victim", new JsonObject());
            return new Clip(length, GsonHelper.getAsBoolean(json, "loop", loop), GsonHelper.getAsFloat(json, "impact", 0F),
                    GsonHelper.getAsFloat(json, "fade_in", 2F), GsonHelper.getAsFloat(json, "fade_out", 4F),
                    GsonHelper.getAsFloat(json, "shake", 2F), GsonHelper.getAsBoolean(json, "exact", false),
                    bones(GsonHelper.getAsJsonObject(json, "grabber", new JsonObject())), bones(victim),
                    Channel.parse(victim.get("position")), Channel.parse(victim.get("rotation")));
        }

        private static Map<Bone, Track> bones(JsonObject json) {
            Map<Bone, Track> bones = new EnumMap<>(Bone.class);
            for (Bone bone : Bone.values()) {
                var element = json.get(bone.name().toLowerCase(Locale.ROOT));
                if (element == null) {
                    continue;
                }
                // Either just the rotation, or an object with both.
                if (element instanceof JsonObject object && (object.has("rotation") || object.has("move"))) {
                    bones.put(bone, new Track(Channel.parse(object.get("rotation")), Channel.parse(object.get("move"))));
                } else {
                    bones.put(bone, new Track(Channel.parse(element), Channel.ZERO));
                }
            }
            return bones;
        }
    }

    /**
     * Either a fixed value [x, y, z], or keyframes {"0": [x, y, z], "20": [x, y, z]} with times in ticks.
     * <p>
     * Limbs flow through the keyframes without stopping at each one. For something sharper, a keyframe can say how to
     * get there: [x, y, z, "in"] speeds up, "out" slows down, "linear" does neither.
     */
    public record Channel(List<Key> keys) {

        static final Channel ZERO = new Channel(List.of(new Key(0F, new Vector3f(), null)));

        private record Key(float time, Vector3f value, @Nullable String ease) {
        }

        Vector3f sample(float time, boolean loop) {
            int next = 0;
            while (next < this.keys.size() && this.keys.get(next).time < time) {
                next++;
            }
            if (next == 0) {
                return new Vector3f(this.keys.get(0).value);
            } else if (next == this.keys.size()) {
                return new Vector3f(this.keys.get(next - 1).value);
            }

            var from = this.keys.get(next - 1);
            var to = this.keys.get(next);
            float span = to.time - from.time;
            float t = (time - from.time) / span;

            if (to.ease != null) {
                return new Vector3f(from.value).lerp(to.value, ease(to.ease, t));
            }

            var out = new Vector3f();
            float t2 = t * t, t3 = t2 * t;
            for (int axis = 0; axis < 3; axis++) {
                float a = from.value.get(axis), b = to.value.get(axis);
                float slopeA = this.slope(next - 1, axis, loop) * span, slopeB = this.slope(next, axis, loop) * span;
                out.setComponent(axis, (2F * t3 - 3F * t2 + 1F) * a + (t3 - 2F * t2 + t) * slopeA + (3F * t2 - 2F * t3) * b + (t3 - t2) * slopeB);
            }
            return out;
        }

        /** The speed at a keyframe. 0 where the value turns around, so it never overshoots. */
        private float slope(int index, int axis, boolean loop) {
            int last = this.keys.size() - 1;
            var key = this.keys.get(index);
            Key before, after;
            float beforeTime, afterTime;

            if (index > 0 && index < last) {
                before = this.keys.get(index - 1);
                after = this.keys.get(index + 1);
                beforeTime = key.time - before.time;
                afterTime = after.time - key.time;
            } else if (loop && last > 1) {
                before = this.keys.get(last - 1);
                after = this.keys.get(1);
                beforeTime = this.keys.get(last).time - before.time;
                afterTime = after.time - this.keys.get(0).time;
            } else {
                return 0F;
            }

            float rise = key.value.get(axis) - before.value.get(axis);
            float fall = after.value.get(axis) - key.value.get(axis);
            return rise * fall <= 0F ? 0F : (rise + fall) / (beforeTime + afterTime);
        }

        private static float ease(String name, float t) {
            return switch (name) {
                case "linear" -> t;
                case "in" -> t * t * t;
                case "out" -> 1F - (1F - t) * (1F - t) * (1F - t);
                case "smooth" -> GrabMath.smooth(t);
                default -> throw new IllegalStateException(name);
            };
        }

        static Channel parse(@Nullable JsonElement json) {
            if (json == null) {
                return ZERO;
            }
            List<Key> keys = new ArrayList<>();
            if (json.isJsonArray()) {
                keys.add(key(0F, json.getAsJsonArray()));
            } else {
                for (var entry : json.getAsJsonObject().entrySet()) {
                    keys.add(key(Float.parseFloat(entry.getKey()), entry.getValue().getAsJsonArray()));
                }
                if (keys.isEmpty()) {
                    throw new JsonParseException("Keyframes can't be empty");
                }
                keys.sort(Comparator.comparingDouble(Key::time));
            }
            return new Channel(keys);
        }

        private static Key key(float time, JsonArray array) {
            if (array.size() != 3 && array.size() != 4) {
                throw new JsonParseException("Expected 3 numbers, found " + array.size());
            }
            String ease = array.size() == 4 ? array.get(3).getAsString() : null;
            if (ease != null && !Set.of("linear", "in", "out", "smooth").contains(ease)) {
                throw new JsonParseException("Unknown easing '" + ease + "'. Use linear, in, out or smooth");
            }
            return new Key(time, new Vector3f(array.get(0).getAsFloat(), array.get(1).getAsFloat(), array.get(2).getAsFloat()), ease);
        }
    }

    public static GrabAnimation parse(JsonObject json) {
        var hold = clip(json, "hold", Clip.EMPTY);
        var hover = clip(json, "hover", hold);
        var fly = clip(json, "fly", hover);

        Set<Bone> look = EnumSet.noneOf(Bone.class);
        for (JsonElement element : GsonHelper.getAsJsonArray(json, "look", new JsonArray())) {
            look.add(Bone.valueOf(element.getAsString().toUpperCase(Locale.ROOT)));
        }

        Map<String, Clip> moves = new HashMap<>();
        for (var entry : GsonHelper.getAsJsonObject(json, "moves", new JsonObject()).entrySet()) {
            try {
                moves.put(entry.getKey(), Clip.parse(entry.getValue().getAsJsonObject(), false));
            } catch (RuntimeException e) {
                throw new JsonParseException("in move '" + entry.getKey() + "': " + e.getMessage(), e);
            }
        }

        return new GrabAnimation(json.has("grab") ? Clip.parse(GsonHelper.getAsJsonObject(json, "grab"), false) : hold, hold, hover, fly,
                clip(json, "first_person_hold", hold), clip(json, "first_person_fly", fly),
                GsonHelper.getAsBoolean(json, "first_person", true), look, GsonHelper.getAsFloat(json, "sway", 1F), moves);
    }

    private static Clip clip(JsonObject json, String name, Clip fallback) {
        try {
            return json.has(name) ? Clip.parse(GsonHelper.getAsJsonObject(json, name), true) : fallback;
        } catch (RuntimeException e) {
            throw new JsonParseException("in '" + name + "': " + e.getMessage(), e);
        }
    }

    /**
     * @param ticks      time since the grab started
     * @param air        0 on the ground, 1 with room to hang below the grabber
     * @param propulsion 0 while hovering, 1 in full speed flight
     */
    public Pose sample(float ticks, float air, float propulsion, boolean inFirstPerson) {
        if (inFirstPerson && this.firstPerson) {
            return Pose.blend(this.firstPersonHold.sample(ticks), this.firstPersonFly.sample(ticks), propulsion);
        }

        var held = this.hold.sample(ticks);
        if (this.hover != this.hold) {
            held = Pose.blend(held, this.hover.sample(ticks), air);
        }
        held = Pose.blend(held, this.fly.sample(ticks), propulsion);

        if (this.grab == this.hold) {
            return held;
        }
        float blendTime = this.grab.length * 0.5F;
        float toHold = GrabMath.smooth((ticks - (this.grab.length - blendTime)) / blendTime);
        return toHold >= 1F ? held : Pose.blend(this.grab.sample(ticks), held, toHold);
    }
}
