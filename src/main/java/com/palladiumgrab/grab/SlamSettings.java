package com.palladiumgrab.grab;

import com.palladiumgrab.PalladiumGrab;
import net.minecraft.resources.ResourceLocation;

/** Slamming the held victim into the ground, or diving down with them. */
public class SlamSettings {

    public String clip = "slam";
    public String diveClip = "dive";

    public float damage = 6F;
    /** Extra damage for every block fallen, and the most a long dive can do. */
    public float damagePerBlock = 0.4F, maxDamage = 16F;
    /** Damage to others standing next to the impact, and how far it reaches. */
    public float splashDamage = 3F, radius = 3F;

    /** Higher than this above the ground, a slam becomes a dive. */
    public float diveHeight = 2.2F;
    /** In blocks per tick. */
    public float diveSpeed = 1.8F;
    /** Ticks before it lands when started on the ground. */
    public int windup = 11;
    /** Whether the victim stays grabbed afterwards. */
    public boolean keepHolding = false;

    public ResourceLocation effect = PalladiumGrab.id("slam");
    public ResourceLocation swingEffect = PalladiumGrab.id("swing");
    public ResourceLocation diveEffect = PalladiumGrab.id("dive");
}
