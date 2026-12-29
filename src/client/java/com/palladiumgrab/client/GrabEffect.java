package com.palladiumgrab.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.brigadier.StringReader;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Everything seen and heard at one moment, such as a punch landing. Read from an effect file.
 *
 * @param shake how much the camera of nearby players shakes
 */
public record GrabEffect(Range shake, List<Sound> sounds, List<Flash> flashes, List<Ring> rings, List<Particles> particles, List<Blocks> blocks) {

    /** One number, or two: for the weakest and the strongest version of the effect. */
    public record Range(float weak, float strong) {

        float at(float strength) {
            return Mth.lerp(strength, this.weak, this.strong);
        }

        static Range parse(JsonObject json, String name, float fallback) {
            var element = json.get(name);
            if (element == null) {
                return new Range(fallback, fallback);
            } else if (element instanceof JsonArray array) {
                if (array.size() != 2) {
                    throw new JsonParseException("'" + name + "' has to be one number, or two like [0.5, 1.0]");
                }
                return new Range(array.get(0).getAsFloat(), array.get(1).getAsFloat());
            }
            float value = GsonHelper.convertToFloat(element, name);
            return new Range(value, value);
        }
    }

    /**
     * Shared by everything that shows up somewhere.
     *
     * @param minStrength weaker effects leave this part out
     * @param up          blocks above the spot
     * @param forward     blocks further in the direction of the hit
     * @param facing      a fixed direction, or null to use the direction of the hit
     */
    public record Place(float minStrength, float up, float forward, @Nullable Vec3 facing) {

        Vec3 position(Vec3 pos, Vec3 direction) {
            return pos.add(0, this.up, 0).add(direction.scale(this.forward));
        }

        Vec3 facing(Vec3 direction) {
            return this.facing != null ? this.facing : direction;
        }

        static Place parse(JsonObject json) {
            Vec3 facing = null;
            if (json.has("facing")) {
                var array = GsonHelper.getAsJsonArray(json, "facing");
                if (array.size() != 3) {
                    throw new JsonParseException("'facing' needs 3 numbers, like [0, 1, 0] for up");
                }
                facing = new Vec3(array.get(0).getAsDouble(), array.get(1).getAsDouble(), array.get(2).getAsDouble());
            }
            return new Place(GsonHelper.getAsFloat(json, "min_strength", 0F), GsonHelper.getAsFloat(json, "up", 0F),
                    GsonHelper.getAsFloat(json, "forward", 0F), facing);
        }
    }

    /** @param rgb null to match the glow of the grab */
    public record Tint(@Nullable Integer rgb) {

        int color(int glow) {
            return this.rgb != null ? this.rgb : glow;
        }

        static Tint parse(JsonObject json) {
            var color = GsonHelper.getAsString(json, "color", "#ffffff");
            if (color.equals("glow")) {
                return new Tint(null);
            }
            try {
                return new Tint(Integer.parseInt(color.replaceFirst("^#", ""), 16) & 0xFFFFFF);
            } catch (NumberFormatException e) {
                throw new JsonParseException("Unknown color '" + color + "'. Use one like #ff8800, or glow");
            }
        }
    }

    /** @param variation how much higher or lower the pitch can be each time */
    public record Sound(ResourceLocation sound, Range volume, Range pitch, float variation, float minStrength) {

        static Sound parse(JsonObject json) {
            return new Sound(new ResourceLocation(GsonHelper.getAsString(json, "sound")), Range.parse(json, "volume", 1F), Range.parse(json, "pitch", 1F),
                    GsonHelper.getAsFloat(json, "pitch_variation", 0F), GsonHelper.getAsFloat(json, "min_strength", 0F));
        }
    }

    /** The star where a hit lands. */
    public record Flash(Place place, Range size, Tint color) {

        static Flash parse(JsonObject json) {
            return new Flash(Place.parse(json), Range.parse(json, "size", 1F), Tint.parse(json));
        }
    }

    /** A growing shockwave ring. */
    public record Ring(Place place, Range size, Tint color) {

        static Ring parse(JsonObject json) {
            return new Ring(Place.parse(json), Range.parse(json, "size", 1.5F), Tint.parse(json));
        }
    }

    public enum Shape {
        /** Shoots out in the direction of the hit. */
        SPRAY,
        /** Hangs around the spot. */
        CLOUD,
        /** Spreads out flat on all sides. */
        CIRCLE
    }

    /** @param particle null for dust in the color of this part */
    public record Particles(Place place, @Nullable ParticleOptions particle, Shape shape, Range count, Range speed, Range spread, Range size, Tint color) {

        static Particles parse(JsonObject json) {
            var name = GsonHelper.getAsString(json, "particle");
            ParticleOptions particle = null;
            if (!name.equals("dust") && !name.equals("minecraft:dust")) {
                try {
                    particle = ParticleArgument.readParticle(new StringReader(name), BuiltInRegistries.PARTICLE_TYPE.asLookup());
                } catch (CommandSyntaxException e) {
                    throw new JsonParseException("Particle '" + name + "': " + e.getMessage());
                }
            }
            Shape shape;
            try {
                shape = Shape.valueOf(GsonHelper.getAsString(json, "shape", "spray").toUpperCase(Locale.ROOT));
            } catch (IllegalArgumentException e) {
                throw new JsonParseException("Unknown shape. Use spray, cloud or circle");
            }
            return new Particles(Place.parse(json), particle, shape, Range.parse(json, "count", 10F), Range.parse(json, "speed", shape == Shape.CLOUD ? 0F : 0.3F),
                    Range.parse(json, "spread", shape == Shape.SPRAY ? 0F : 0.5F), Range.parse(json, "size", 1F), Tint.parse(json));
        }
    }

    /** Bits of the block at or below the spot. */
    public record Blocks(Place place, Range count, Range speed, Range spread) {

        static Blocks parse(JsonObject json) {
            return new Blocks(Place.parse(json), Range.parse(json, "count", 20F), Range.parse(json, "speed", 0.25F), Range.parse(json, "spread", 0.5F));
        }
    }

    public static GrabEffect parse(JsonObject json) {
        for (String key : json.keySet()) {
            if (!List.of("shake", "sounds", "flashes", "rings", "particles", "blocks").contains(key)) {
                throw new JsonParseException("Unknown part '" + key + "'. An effect can have shake, sounds, flashes, rings, particles and blocks");
            }
        }
        return new GrabEffect(Range.parse(json, "shake", 0F), list(json, "sounds", Sound::parse), list(json, "flashes", Flash::parse),
                list(json, "rings", Ring::parse), list(json, "particles", Particles::parse), list(json, "blocks", Blocks::parse));
    }

    private static <T> List<T> list(JsonObject json, String name, Function<JsonObject, T> parser) {
        List<T> parts = new ArrayList<>();
        for (JsonElement element : GsonHelper.getAsJsonArray(json, name, new JsonArray())) {
            try {
                parts.add(parser.apply(GsonHelper.convertToJsonObject(element, name)));
            } catch (RuntimeException e) {
                throw new JsonParseException("in '" + name + "': " + e.getMessage(), e);
            }
        }
        return parts;
    }
}
