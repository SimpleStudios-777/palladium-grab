package com.palladiumgrab.grab;

import com.palladiumgrab.PalladiumGrab;
import net.minecraft.resources.ResourceLocation;

/** What happens to someone after they were thrown or knocked away. */
public class ThrowSettings {

    /** Damage for hitting a wall at full speed. */
    public float wallDamage = 6F;
    public ResourceLocation wallEffect = PalladiumGrab.id("wall");
    /** How they look in the air. */
    public ResourceLocation animation = PalladiumGrab.id("thrown");
    /** Played every tick while they fly fast. */
    public ResourceLocation trailEffect = PalladiumGrab.id("trail");
}
