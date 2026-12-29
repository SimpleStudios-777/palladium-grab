package com.palladiumgrab.grab;

import com.palladiumgrab.PalladiumGrab;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class GrabNetworking {

    // To clients
    public static final ResourceLocation START = PalladiumGrab.id("grab_start");
    public static final ResourceLocation END = PalladiumGrab.id("grab_end");
    public static final ResourceLocation ACTION = PalladiumGrab.id("action");
    public static final ResourceLocation ACTION_END = PalladiumGrab.id("action_end");
    public static final ResourceLocation STRUGGLE = PalladiumGrab.id("struggle");
    public static final ResourceLocation DISTANCE = PalladiumGrab.id("distance");
    public static final ResourceLocation THROWN = PalladiumGrab.id("thrown");
    public static final ResourceLocation EFFECT = PalladiumGrab.id("effect");
    static void sendStart(GrabSession session) {
        send(watchers(session), START, startPacket(session));
    }

    static void sendStart(GrabSession session, ServerPlayer receiver) {
        ServerPlayNetworking.send(receiver, START, startPacket(session));
    }

    private static FriendlyByteBuf startPacket(GrabSession session) {
        var buf = pair(session);
        session.info().write(buf);
        return buf;
    }

    static void sendEnd(GrabSession session) {
        send(watchers(session), END, pair(session));
    }

    /**
     * Plays a one-off move.
     *
     * @param impact  ticks until the moment it lands
     * @param elapsed ticks that already count as played
     * @param charge  ticks until a push is fully charged, or 0 for a normal move
     * @param dive    speed towards the ground, or 0
     */
    static void sendAction(ServerPlayer player, ResourceLocation animation, String clip, int impact, int elapsed, int charge, float dive) {
        var buf = PacketByteBufs.create();
        buf.writeVarInt(player.getId());
        buf.writeResourceLocation(animation);
        buf.writeUtf(clip);
        buf.writeVarInt(impact);
        buf.writeVarInt(elapsed);
        buf.writeVarInt(charge);
        buf.writeFloat(dive);
        send(around(player), ACTION, buf);
    }

    static void sendActionEnd(ServerPlayer player) {
        var buf = PacketByteBufs.create();
        buf.writeVarInt(player.getId());
        send(around(player), ACTION_END, buf);
    }

    static void sendStruggle(GrabSession session) {
        send(watchers(session), STRUGGLE, pair(session));
    }

    static void sendDistance(GrabSession session) {
        var buf = pair(session);
        buf.writeFloat(session.hold.distance);
        send(watchers(session), DISTANCE, buf);
    }

    static void sendThrown(Entity victim, ThrowSettings settings) {
        var buf = PacketByteBufs.create();
        buf.writeVarInt(victim.getId());
        buf.writeResourceLocation(settings.animation);
        buf.writeResourceLocation(settings.trailEffect);
        send(around(victim), THROWN, buf);
    }

    static void sendEffect(Level level, EffectInfo effect) {
        if (level instanceof ServerLevel serverLevel) {
            var buf = PacketByteBufs.create();
            effect.write(buf);
            send(PlayerLookup.around(serverLevel, effect.pos(), 64D), EFFECT, buf);
        }
    }

    /** Plays an effect in the middle of the victim, facing away from the grabber. */
    static void sendEffect(GrabSession session, ResourceLocation effect, float strength) {
        var center = session.victim.getBoundingBox().getCenter();
        var away = center.subtract(session.grabber.getBoundingBox().getCenter()).normalize();
        sendEffect(session.grabber.level(), new EffectInfo(effect, center, away, strength, session.color()));
    }

    private static FriendlyByteBuf pair(GrabSession session) {
        var buf = PacketByteBufs.create();
        buf.writeVarInt(session.grabber.getId());
        buf.writeVarInt(session.victim.getId());
        return buf;
    }

    private static void send(Collection<ServerPlayer> players, ResourceLocation id, FriendlyByteBuf buf) {
        for (ServerPlayer player : players) {
            ServerPlayNetworking.send(player, id, PacketByteBufs.copy(buf));
        }
    }

    private static Set<ServerPlayer> around(Entity entity) {
        Set<ServerPlayer> players = new HashSet<>(PlayerLookup.tracking(entity));
        if (entity instanceof ServerPlayer player) {
            players.add(player);
        }
        return players;
    }

    private static Collection<ServerPlayer> watchers(GrabSession session) {
        Set<ServerPlayer> players = around(session.grabber);
        players.addAll(around(session.victim));
        players.removeIf(player -> player.hasDisconnected() && List.of(session.grabber, session.victim).contains(player));
        return players;
    }
}
