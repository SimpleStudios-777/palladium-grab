package com.palladiumgrab.ability;

import com.palladiumgrab.grab.ThrowSettings;
import net.minecraft.resources.ResourceLocation;
import net.threetag.palladium.power.ability.Ability;
import net.threetag.palladium.power.ability.AbilityInstance;
import net.threetag.palladium.util.property.FloatProperty;
import net.threetag.palladium.util.property.PalladiumProperty;
import net.threetag.palladium.util.property.ResourceLocationProperty;

/** Settings shared by every ability that sends someone flying. */
class ThrowProperties {

    static final PalladiumProperty<Float> WALL_DAMAGE = new FloatProperty("wall_damage").configurable("Damage for hitting a wall at full speed after being sent flying");
    static final PalladiumProperty<ResourceLocation> WALL_EFFECT = new ResourceLocationProperty("wall_effect").configurable("Effect file for hitting a wall");
    static final PalladiumProperty<ResourceLocation> THROWN_ANIMATION = new ResourceLocationProperty("thrown_animation").configurable("Animation file for how they look in the air");
    static final PalladiumProperty<ResourceLocation> TRAIL_EFFECT = new ResourceLocationProperty("trail_effect").configurable("Effect file played every tick while they fly fast");

    static void add(Ability ability, float wallDamage) {
        var defaults = new ThrowSettings();
        ability.withProperty(WALL_DAMAGE, wallDamage);
        ability.withProperty(WALL_EFFECT, defaults.wallEffect);
        ability.withProperty(THROWN_ANIMATION, defaults.animation);
        ability.withProperty(TRAIL_EFFECT, defaults.trailEffect);
    }

    static ThrowSettings read(AbilityInstance entry) {
        var settings = new ThrowSettings();
        settings.wallDamage = entry.getProperty(WALL_DAMAGE);
        settings.wallEffect = entry.getProperty(WALL_EFFECT);
        settings.animation = entry.getProperty(THROWN_ANIMATION);
        settings.trailEffect = entry.getProperty(TRAIL_EFFECT);
        return settings;
    }
}
