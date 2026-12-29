package com.palladiumgrab.client;

import com.mojang.math.Axis;
import com.palladiumgrab.grab.GrabInfo;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.Hold;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.threetag.palladium.entity.FlightHandler;
import net.threetag.palladium.entity.PalladiumPlayerExtension;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

public class ClientGrabs {

    private static final List<ClientGrab> GRABS = new ArrayList<>();

    static void start(int grabberId, int victimId, GrabInfo info) {
        for (ClientGrab grab : GRABS) {
            if (!grab.isReleasing() && grab.grabberId == grabberId && grab.victimId == victimId) {
                if (!grab.info.animation().equals(info.animation())) {
                    grab.switchTo(info);
                    link(grab);
                }
                return;
            }
        }

        GRABS.removeIf(grab -> grab.grabberId == grabberId || grab.victimId == victimId);
        var grab = new ClientGrab(grabberId, victimId, info);
        GRABS.add(grab);
        resolve(grab);
    }

    private static void link(ClientGrab grab) {
        if (grab.victim != null) {
            GrabLinked.setHold(grab.victim, grab.grabber == null ? null
                    : new Hold(grab.grabber, grab.info.style(), grab.info.distance(), grab.info.canAttack()));
        }
    }

    static void struggle(int grabberId, int victimId) {
        for (ClientGrab grab : GRABS) {
            if (grab.grabberId == grabberId && grab.victimId == victimId) {
                grab.jolt(-3F, grab.ticks % 2 == 0 ? 7F : -7F);
            }
        }
    }

    static void distance(int grabberId, int victimId, float distance) {
        for (ClientGrab grab : GRABS) {
            if (grab.grabberId == grabberId && grab.victimId == victimId && grab.victim != null) {
                var hold = GrabLinked.hold(grab.victim);
                if (hold != null) {
                    hold.distance = distance;
                }
            }
        }
    }

    static void end(int grabberId, int victimId) {
        for (ClientGrab grab : GRABS) {
            if (grab.grabberId == grabberId && grab.victimId == victimId && !grab.isReleasing()) {
                grab.releaseTicks = 0;
                if (grab.victim != null) {
                    GrabLinked.setHold(grab.victim, null);
                }
            }
        }
    }

    static void clear() {
        GRABS.clear();
    }

    /** The entities can show up after the packet does, for example when flying into view of an ongoing grab. */
    private static void resolve(ClientGrab grab) {
        var level = Minecraft.getInstance().level;
        if (level == null) {
            return;
        }

        boolean known = grab.grabber != null && grab.victim != null;
        if (grab.grabber == null || grab.grabber.isRemoved()) {
            grab.grabber = level.getEntity(grab.grabberId) instanceof Player player ? player : null;
        }
        if (grab.victim == null || grab.victim.isRemoved()) {
            grab.victim = level.getEntity(grab.victimId) instanceof LivingEntity living ? living : null;
        }

        if (!known && grab.grabber != null && grab.victim != null) {
            grab.startOffset = grab.victim.position().subtract(grab.grabber.position());
            grab.startRotation = Axis.YP.rotationDegrees(180F - grab.victim.yBodyRot);
        }
        if (grab.victim != null && !grab.isReleasing() && GrabLinked.heldBy(grab.victim) != grab.grabber) {
            link(grab);
        }
    }

    static List<ClientGrab> all() {
        return GRABS;
    }

    static void tick() {
        GRABS.removeIf(grab -> grab.isReleasing() && ++grab.releaseTicks > ClientGrab.RELEASE_TICKS);

        for (ClientGrab grab : GRABS) {
            resolve(grab);
            grab.tick();

            if (!grab.isReleasing() && grab.victim instanceof PalladiumPlayerExtension ext
                    && ext.palladium$getFlightHandler().getFlightType().isNotNull()) {
                ext.palladium$getFlightHandler().setFlightType(FlightHandler.FlightType.NONE);
            }
        }
    }

    @Nullable
    public static ClientGrab byVictim(Entity entity) {
        for (ClientGrab grab : GRABS) {
            if (grab.victim == entity && grab.grabber != null) {
                return grab;
            }
        }
        return null;
    }

    @Nullable
    public static ClientGrab byGrabber(Entity entity) {
        for (ClientGrab grab : GRABS) {
            if (grab.grabber == entity && grab.victim != null) {
                return grab;
            }
        }
        return null;
    }
}
