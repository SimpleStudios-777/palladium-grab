package com.palladiumgrab.grab;

import com.palladiumgrab.PalladiumGrab;
import net.minecraft.resources.ResourceLocation;

/** A throw or shove that gets stronger the longer the key is held. */
public class PushSettings {

    /** Used for the arms when nobody is held. */
    public ResourceLocation animation = PalladiumGrab.id("shove");
    public String chargeClip = "charge";
    public String throwClip = "throw";

    /** Ticks until it is fully charged. */
    public int chargeTime = 30;
    /** Speed after a quick tap and fully charged, in blocks per tick. */
    public float minPower = 0.5F, maxPower = 2.4F;
    public float minDamage = 0F, maxDamage = 3F;
    /** Whether someone nearby can be pushed without grabbing them first, and from how far. */
    public boolean withoutGrab = true;
    public float range = 4F;

    public ResourceLocation effect = PalladiumGrab.id("push");
    public ResourceLocation missEffect = PalladiumGrab.id("swing");
    public ThrowSettings thrown = new ThrowSettings();
}
