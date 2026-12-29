package com.palladiumgrab.grab;

import com.palladiumgrab.PalladiumGrab;
import net.minecraft.resources.ResourceLocation;

/** A hit on whoever is being held. */
public class AttackSettings {

    /** Animation clips, used one after the other. */
    public String[] clips = {"punch"};
    public float damage = 3F;
    /** Ticks before it lands, and ticks after that before the next move. */
    public int windup = 7, recovery = 5;
    /** Speed the victim is knocked away with. 0 keeps holding them. */
    public float launch = 0F;

    public ResourceLocation effect = PalladiumGrab.id("hit");
    public ResourceLocation swingEffect = PalladiumGrab.id("swing");
    public ThrowSettings thrown = new ThrowSettings();
}
