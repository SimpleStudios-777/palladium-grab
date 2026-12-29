package com.palladiumgrab.grab;

import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.EntityTrackingEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ClientboundSetPassengersPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.threetag.palladium.entity.FlightHandler;
import net.threetag.palladium.entity.PalladiumAttributes;
import net.threetag.palladium.entity.PalladiumPlayerExtension;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Runs every grab on the server. The server decides who is held; clients only draw it. */
public class GrabManager {

    private static final Map<UUID, GrabSession> SESSIONS = new HashMap<>();
    private static final List<PendingMotion> PENDING_MOTION = new ArrayList<>();

    private static final UUID CARRY_SPEED = UUID.fromString("9b0a3f0e-55a1-4a53-8c6e-2f6b7c1d9e01");
    /** Who was let go recently, and the server tick from which they can be grabbed again. */
    private static final Map<UUID, Integer> SAFE_UNTIL = new HashMap<>();

    public static void init() {
        ServerTickEvents.END_SERVER_TICK.register(GrabManager::tick);
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            SESSIONS.clear();
            PENDING_MOTION.clear();
            SAFE_UNTIL.clear();
            GrabMoves.clear();
            ThrownEntities.clear();
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> releaseInvolving(handler.player));
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> releaseInvolving(entity));
        ServerLivingEntityEvents.ALLOW_DAMAGE.register(GrabManager::allowDamage);
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
            var hold = GrabLinked.hold(player);
            return hold != null && !hold.canAttack ? InteractionResult.FAIL : InteractionResult.PASS;
        });
        EntityTrackingEvents.START_TRACKING.register((tracked, player) -> {
            for (GrabSession session : SESSIONS.values()) {
                if (session.grabber == tracked || session.victim == tracked) {
                    GrabNetworking.sendStart(session, player);
                }
            }
        });
    }

    private static boolean allowDamage(LivingEntity entity, DamageSource source, float amount) {
        if (GrabLinked.hold(entity) != null && source.is(DamageTypes.IN_WALL)) {
            return false;
        }

        // Held mobs can't bite back, unless the grab allows it.
        if (source.getEntity() instanceof LivingEntity attacker) {
            var hold = GrabLinked.hold(attacker);
            if (hold != null && !hold.canAttack && source.getDirectEntity() == attacker) {
                return false;
            }
        }

        var session = SESSIONS.get(entity.getUUID());
        if (session != null && session.settings.dropDamage > 0F) {
            session.damageTaken += amount;
            if (session.damageTaken >= session.settings.dropDamage) {
                end(session);
            }
        }
        return true;
    }

    @Nullable
    static GrabSession session(Player player) {
        return SESSIONS.get(player.getUUID());
    }

    /** The animation of whatever grab this player is using. */
    @Nullable
    public static ResourceLocation getAnimation(Player player) {
        var session = session(player);
        return session == null ? null : session.settings.animation;
    }

    /** Brings someone who is being held closer to breaking free, as if they had pressed jump this many times. */
    public static void struggle(LivingEntity victim, float presses) {
        var session = sessionHolding(victim);
        if (session != null) {
            session.struggle.add(presses);
        }
    }

    /** How close this player's victim is to breaking free, 0 to 1. */
    public static float getEscapeProgress(Player grabber) {
        var session = session(grabber);
        return session == null ? 0F : session.struggle.progress();
    }

    @Nullable
    private static GrabSession sessionHolding(LivingEntity victim) {
        var hold = GrabLinked.hold(victim);
        var session = hold == null ? null : session(hold.grabber);
        return session != null && session.victim == victim ? session : null;
    }

    public static boolean isGrabbing(Player player) {
        return SESSIONS.containsKey(player.getUUID());
    }

    @Nullable
    public static LivingEntity getVictim(Player player) {
        var session = SESSIONS.get(player.getUUID());
        return session == null ? null : session.victim;
    }

    public static boolean tryGrab(ServerPlayer grabber, GrabSettings settings) {
        if (isGrabbing(grabber) || GrabLinked.heldBy(grabber) != null || grabber.isPassenger()) {
            return false;
        }

        var target = findTarget(grabber, settings.range, settings);
        return target != null && grab(grabber, target, settings);
    }

    public static boolean grab(ServerPlayer grabber, LivingEntity victim, GrabSettings settings) {
        if (!canGrab(grabber, victim, settings)) {
            return false;
        }

        victim.ejectPassengers();
        grabber.ejectPassengers();
        if (victim instanceof PalladiumPlayerExtension ext) {
            ext.palladium$getFlightHandler().setFlightType(FlightHandler.FlightType.NONE);
        }

        var session = new GrabSession(grabber, victim, settings);
        SESSIONS.put(grabber.getUUID(), session);
        GrabLinked.setHold(victim, session.hold);
        // The animation packet goes out first, so clients already know how to draw the pair once they are linked.
        GrabNetworking.sendStart(session);

        if (!victim.startRiding(grabber, true)) {
            end(session);
            return false;
        }

        // Minecraft never tells a player about their own passengers.
        grabber.connection.send(new ClientboundSetPassengersPacket(grabber));
        applyCarrySpeed(grabber, settings.carrySpeed);
        GrabNetworking.sendEffect(session, settings.effect, 0F);
        return true;
    }

    /** Swaps to another hold without letting go. */
    public static void switchHold(ServerPlayer grabber, GrabSettings settings) {
        var session = session(grabber);
        if (session == null || session.move != null || GrabMoves.isCharging(grabber) || !canHold(session.victim, settings)) {
            return;
        }

        float progress = session.struggle.progress();
        session.use(settings);
        session.struggle.rescale(progress);
        session.attacks = 0;
        GrabLinked.setHold(session.victim, session.hold);
        GrabNetworking.sendStart(session);
        applyCarrySpeed(grabber, settings.carrySpeed);
        GrabNetworking.sendEffect(session, settings.effect, 0F);
    }

    private static void applyCarrySpeed(ServerPlayer grabber, float speed) {
        for (Attribute attribute : List.of(Attributes.MOVEMENT_SPEED, PalladiumAttributes.FLIGHT_SPEED.get())) {
            var instance = grabber.getAttribute(attribute);
            if (instance != null) {
                instance.removeModifier(CARRY_SPEED);
                if (speed != 1F) {
                    instance.addTransientModifier(new AttributeModifier(CARRY_SPEED, "Carrying someone", speed - 1F, AttributeModifier.Operation.MULTIPLY_TOTAL));
                }
            }
        }
    }

    public static void release(Player grabber) {
        var session = SESSIONS.get(grabber.getUUID());
        if (session != null) {
            end(session);
        }
    }

    private static void releaseInvolving(LivingEntity entity) {
        for (GrabSession session : List.copyOf(SESSIONS.values())) {
            if (session.grabber == entity || session.victim == entity) {
                end(session);
            }
        }
    }

    /** The victim won. */
    static void breakFree(GrabSession session) {
        var grabber = session.grabber;
        var victim = session.victim;
        if (SESSIONS.get(grabber.getUUID()) != session) {
            return;
        }

        var apart = victim.position().subtract(grabber.position()).multiply(1, 0, 1);
        apart = apart.lengthSqr() < 0.01D ? Vec3.directionFromRotation(0F, grabber.yBodyRot) : apart.normalize();
        float push = session.settings.breakFreePush;
        GrabNetworking.sendEffect(session, session.settings.breakFreeEffect, 1F);
        SAFE_UNTIL.put(victim.getUUID(), grabber.server.getTickCount() + session.settings.regrabDelay);
        end(session, session.velocity.add(apart.scale(push * 0.6D)).add(0, push > 0F ? 0.25D : 0D, 0));
        if (push > 0F) {
            fling(grabber, apart.scale(-push * 0.6D).add(0, 0.15D, 0), 0);
        }
    }

    static void end(GrabSession session) {
        end(session, session.velocity);
    }

    static void end(GrabSession session, Vec3 velocity) {
        if (!SESSIONS.remove(session.grabber.getUUID(), session)) {
            return;
        }

        // Still marked as held here, which makes the dismount use the safe release position.
        if (session.victim.getVehicle() == session.grabber) {
            session.victim.stopRiding();
        }

        GrabLinked.setHold(session.victim, null);
        applyCarrySpeed(session.grabber, 1F);
        GrabNetworking.sendEnd(session);

        if (!session.grabber.hasDisconnected()) {
            session.grabber.connection.send(new ClientboundSetPassengersPacket(session.grabber));
        }

        if (session.victim.isAlive()) {
            session.victim.resetFallDistance();
            // Minecraft teleports a dismounted player on the next tick, which would erase their speed.
            fling(session.victim, velocity, 2);
        }
    }

    /** Players move themselves, so they have to be told about their new speed. */
    static void fling(LivingEntity entity, Vec3 velocity, int delay) {
        PENDING_MOTION.removeIf(motion -> motion.entity == entity);
        if (entity instanceof ServerPlayer) {
            PENDING_MOTION.add(new PendingMotion(entity, velocity, delay));
        } else {
            entity.setDeltaMovement(velocity);
            entity.hasImpulse = true;
            entity.hurtMarked = true;
        }
    }

    private static void tick(MinecraftServer server) {
        for (GrabSession session : List.copyOf(SESSIONS.values())) {
            tickSession(session);
        }

        GrabMoves.tick();
        ThrownEntities.tick();
        if (server.getTickCount() % 200 == 0) {
            SAFE_UNTIL.values().removeIf(until -> until < server.getTickCount());
        }

        Iterator<PendingMotion> iterator = PENDING_MOTION.iterator();
        while (iterator.hasNext()) {
            var motion = iterator.next();
            if (--motion.delay <= 0) {
                iterator.remove();
                if (motion.entity.isAlive() && !motion.entity.isPassenger()) {
                    motion.entity.setDeltaMovement(motion.velocity);
                    if (motion.entity instanceof ServerPlayer player) {
                        player.connection.send(new ClientboundSetEntityMotionPacket(player));
                    }
                }
            }
        }
    }

    private static void tickSession(GrabSession session) {
        var grabber = session.grabber;
        var victim = session.victim;
        session.ticks++;

        if (!grabber.isAlive() || !victim.isAlive() || grabber.isRemoved() || victim.isRemoved() || grabber.isSpectator()
                || grabber.level() != victim.level() || victim.getVehicle() != grabber
                || (session.settings.maxTime > 0 && session.ticks >= session.settings.maxTime)) {
            end(session);
            return;
        }

        GrabMath.faceForward(grabber);
        var moved = grabber.position().subtract(session.lastPosition);
        session.lastPosition = grabber.position();
        session.velocity = moved.lengthSqr() > 100D ? Vec3.ZERO : session.velocity.lerp(moved, 0.5D);

        if (session.settings.squeezeDamage > 0F && session.ticks % Math.max(1, session.settings.squeezeInterval) == 0) {
            GrabMoves.hurt(grabber, victim, session.settings.squeezeDamage);
        }
        // Every step can end the grab.
        if (session(grabber) == session && session.move != null && session.move.tick(session)) {
            session.move = null;
        }
        if (session(grabber) == session) {
            session.struggle.tick();
        }
    }

    private static boolean canTarget(ServerPlayer grabber, LivingEntity target) {
        return target != grabber && target.isAlive() && !target.isSpectator() && !(target instanceof ArmorStand)
                && target.level() == grabber.level() && GrabLinked.heldBy(target) == null
                && !(target instanceof Player player && !grabber.canHarmPlayer(player));
    }

    private static boolean canGrab(ServerPlayer grabber, LivingEntity target, GrabSettings settings) {
        return canTarget(grabber, target) && canHold(target, settings)
                && !(target instanceof Player player && isGrabbing(player))
                && SAFE_UNTIL.getOrDefault(target.getUUID(), 0) <= grabber.server.getTickCount();
    }

    private static boolean canHold(LivingEntity target, GrabSettings settings) {
        return (target instanceof Player ? settings.grabPlayers : settings.grabMobs)
                && target.getBbWidth() <= settings.maxSize && target.getBbHeight() <= settings.maxSize
                && (settings.maxHealth <= 0F || target.getMaxHealth() <= settings.maxHealth);
    }

    /**
     * Whoever the player is looking at. Without settings, anyone who can be pushed.
     * <p>
     * The aim assist is extra reach around the target, so aiming still works when they are a few ticks behind because of ping.
     */
    @Nullable
    static LivingEntity findTarget(ServerPlayer grabber, float range, @Nullable GrabSettings settings) {
        Predicate<LivingEntity> allowed = entity -> settings == null ? canTarget(grabber, entity) : canGrab(grabber, entity, settings);
        double aimAssist = (settings == null ? new GrabSettings() : settings).aimAssist;
        var eye = grabber.getEyePosition();
        var look = grabber.getLookAngle();
        var end = eye.add(look.scale(range));
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;

        for (LivingEntity target : grabber.level().getEntitiesOfClass(LivingEntity.class,
                grabber.getBoundingBox().inflate(range + 1D), allowed)) {
            var box = target.getBoundingBox();
            var center = box.getCenter();
            var toTarget = center.subtract(eye);
            boolean touching = grabber.getBoundingBox().inflate(0.5D).intersects(box) && toTarget.normalize().dot(look) > 0D;

            if (!touching && !box.inflate(aimAssist).contains(eye) && box.inflate(aimAssist).clip(eye, end).isEmpty()) {
                continue;
            }

            // No grabbing through walls.
            var wall = grabber.level().clip(new ClipContext(eye, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, grabber));
            if (wall.getType() != HitResult.Type.MISS && !box.contains(wall.getLocation())) {
                continue;
            }

            double score = toTarget.lengthSqr();
            if (score < bestScore) {
                bestScore = score;
                best = target;
            }
        }

        return best;
    }

    private static class PendingMotion {

        final LivingEntity entity;
        final Vec3 velocity;
        int delay;

        PendingMotion(LivingEntity entity, Vec3 velocity, int delay) {
            this.entity = entity;
            this.velocity = velocity;
            this.delay = delay;
        }
    }
}
