package com.palladiumgrab.client;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.threetag.palladium.entity.FlightHandler;
import net.threetag.palladium.entity.PalladiumPlayerExtension;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.Map;

/** The move every player is doing right now, by entity id. */
public class ClientActions {

    private static final Map<Integer, ClientAction> ACTIONS = new HashMap<>();

    static void start(int player, ResourceLocation animation, String clip, int impact, int elapsed, int charge, float dive) {
        ACTIONS.put(player, new ClientAction(animation, clip, impact, elapsed, charge, dive, ACTIONS.get(player)));
    }

    static void stop(int player) {
        var action = ACTIONS.get(player);
        if (action != null && action.stopTicks < 0) {
            action.stopTicks = 0;
        }
    }

    static void clear() {
        ACTIONS.clear();
    }

    @Nullable
    public static ClientAction get(Entity player) {
        return ACTIONS.get(player.getId());
    }

    static void tick(Minecraft minecraft) {
        ACTIONS.entrySet().removeIf(entry -> {
            var action = entry.getValue();
            boolean over = action.tick();
            var player = minecraft.level.getEntity(entry.getKey());
            var grab = player == null ? null : ClientGrabs.byGrabber(player);

            if (grab != null && !over && action.impact > 0 && action.ticks == action.impact) {
                grab.jolt(-6F, 0F);
            }
            if (player == minecraft.player && action.dive > 0F && action.stopTicks < 0 && !player.onGround()) {
                if (player instanceof PalladiumPlayerExtension ext && ext.palladium$getFlightHandler().getFlightType().isNotNull()) {
                    ext.palladium$getFlightHandler().setFlightType(FlightHandler.FlightType.NONE);
                }
                var movement = player.getDeltaMovement();
                player.setDeltaMovement(movement.x * 0.6D, -action.dive, movement.z * 0.6D);
            }
            return over;
        });
    }
}
