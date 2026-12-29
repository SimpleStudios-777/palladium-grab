package com.palladiumgrab.client;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;

/** Lets the animation lab freeze a grab at an exact moment. */
public class LabAccess {

    public static void loadAnimations(Path folder) throws Exception {
        Map<ResourceLocation, JsonElement> files = new HashMap<>();
        try (var list = Files.list(folder)) {
            for (Path file : list.toList()) {
                files.put(new ResourceLocation("palladium_grab", file.getFileName().toString().replace(".json", "")), JsonParser.parseString(Files.readString(file)));
            }
        }
        GrabAnimations.FILES.apply(files, null, null);
    }

    public static void freeze(Entity grabber, int ticks) {
        var grab = ClientGrabs.byGrabber(grabber);
        if (grab != null) {
            grab.ticks = ticks;
        }
    }

    public static void action(Entity player, String animation, String clip, int impact, int at, int charge, float dive) {
        ClientActions.clear();
        if (clip != null) {
            ClientActions.start(player.getId(), new ResourceLocation(animation), clip, impact, 0, charge, dive);
            ClientActions.get(player).ticks = at;
        }
    }

    public static void effect(String effect, net.minecraft.world.phys.Vec3 pos, net.minecraft.world.phys.Vec3 direction, float strength, int color) {
        GrabEffects.play(new com.palladiumgrab.grab.EffectInfo(new ResourceLocation("palladium_grab", effect), pos, direction, strength, color));
    }

    public static boolean isThrown(Entity entity) {
        return ClientThrows.get(entity) != null;
    }

    public static boolean isHolding(Entity player) {
        var grab = ClientGrabs.byGrabber(player);
        return grab != null && !grab.isReleasing();
    }

    public static boolean isActing(Entity player) {
        return ClientActions.get(player) != null;
    }

    public static Minecraft minecraft() {
        return Minecraft.getInstance();
    }
}
