package com.palladiumgrab.client;

import com.palladiumgrab.PalladiumGrab;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

/** The animation files. */
public class GrabAnimations {

    static final JsonFiles<GrabAnimation> FILES = new JsonFiles<>("animations", GrabAnimation::parse);
    private static final ResourceLocation FALLBACK = PalladiumGrab.id("two_hand");

    @Nullable
    public static GrabAnimation get(ResourceLocation id) {
        var animation = FILES.get(id);
        return animation != null ? animation : FILES.get(FALLBACK);
    }
}
