package com.palladiumgrab.grab;

import com.palladiumgrab.PalladiumGrab;
import net.minecraft.resources.ResourceLocation;

/** Everything a pack maker can set on a grab. The defaults here are also the defaults in the power file. */
public class GrabSettings {

    public ResourceLocation animation = PalladiumGrab.id("two_hand");
    public GrabStyle style = GrabStyle.BODY;
    public ResourceLocation effect = PalladiumGrab.id("grab");

    // Who can be grabbed
    public float range = 4F;
    public float aimAssist = 0.35F;
    public boolean grabPlayers = true;
    public boolean grabMobs = true;
    public float maxSize = 3F;
    public float maxHealth = 0F;

    // While holding
    public int maxTime = 0;
    public float carrySpeed = 1F;
    public float dropDamage = 0F;
    public boolean victimCanAttack = false;
    public float squeezeDamage = 0F;
    public int squeezeInterval = 20;

    // Telekinesis
    public float distance = 4F;
    public float minDistance = 2F;
    public float maxDistance = 10F;
    public boolean glow = true;
    public int color = 0x6CF27A;

    // Breaking free
    public int escapePresses = 12;
    public boolean escapeByJumping = true;
    public float escapeDecay = 1F;
    public int mobEscapeTime = 0;
    public float breakFreePush = 0.6F;
    public int regrabDelay = 20;
    public ResourceLocation struggleEffect = PalladiumGrab.id("struggle");
    public ResourceLocation breakFreeEffect = PalladiumGrab.id("break_free");
}
