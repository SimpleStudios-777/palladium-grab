package com.palladiumgrab.grab;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.threetag.palladium.entity.FlightHandler;
import net.threetag.palladium.entity.PalladiumPlayerExtension;
import net.threetag.palladium.network.SyncFlightStateMessage;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** What a grabber can do with the person they are holding. */
public class GrabMoves {

    private static final Map<UUID, Charge> CHARGES = new HashMap<>();
    private static final int MAX_DIVE_TICKS = 120;

    static void clear() {
        CHARGES.clear();
    }

    static void tick() {
        CHARGES.values().removeIf(charge -> {
            charge.ticks++;
            boolean valid = charge.player.isAlive() && !charge.player.hasDisconnected() && !charge.player.isSpectator()
                    && GrabLinked.hold(charge.player) == null && GrabManager.session(charge.player) == charge.session;
            if (!valid && !charge.player.hasDisconnected()) {
                GrabNetworking.sendActionEnd(charge.player);
            }
            return !valid;
        });
    }

    // ---- Pushes and throws ----

    private static class Charge {

        final ServerPlayer player;
        final PushSettings settings;
        /** Null when pushing without holding anyone. */
        final GrabSession session;
        int ticks = 0;

        Charge(ServerPlayer player, PushSettings settings, GrabSession session) {
            this.player = player;
            this.settings = settings;
            this.session = session;
        }

        float level() {
            return Mth.clamp(this.ticks / (float) Math.max(1, this.settings.chargeTime), 0F, 1F);
        }
    }

    public static boolean isCharging(Player player) {
        return CHARGES.containsKey(player.getUUID());
    }

    /** How charged this player's push is, 0 to 1. Below 0 if they aren't charging one. */
    public static float getCharge(Player player) {
        var charge = CHARGES.get(player.getUUID());
        return charge == null ? -1F : charge.level();
    }

    public static void startCharge(ServerPlayer player, PushSettings settings) {
        var session = GrabManager.session(player);
        if (isCharging(player) || GrabLinked.hold(player) != null || (session == null ? !settings.withoutGrab : session.move != null)) {
            return;
        }
        CHARGES.put(player.getUUID(), new Charge(player, settings, session));
        GrabNetworking.sendAction(player, session != null ? session.settings.animation : settings.animation, settings.chargeClip, 0, 0, Math.max(1, settings.chargeTime), 0F);
    }

    public static void releaseCharge(ServerPlayer player) {
        var charge = CHARGES.remove(player.getUUID());
        if (charge == null || GrabManager.session(player) != charge.session) {
            return;
        }

        var settings = charge.settings;
        float strength = charge.level();
        float power = Mth.lerp(strength, settings.minPower, settings.maxPower);
        float damage = Mth.lerp(strength, settings.minDamage, settings.maxDamage);
        var target = charge.session != null ? charge.session.victim : GrabManager.findTarget(player, settings.range, null);
        var look = player.getLookAngle();
        GrabNetworking.sendAction(player, charge.session != null ? charge.session.settings.animation : settings.animation, settings.throwClip, 1, 1, 0, 0F);

        if (target == null) {
            swing(player, settings.missEffect, 1F);
            return;
        }

        // A flat push gets a little lift, so they fly instead of scraping along the floor.
        double lift = (0.1D + 0.12D * power) * Math.max(0D, 1D - Math.abs(look.y) * 2D);
        var velocity = look.scale(power).add(0, lift, 0);
        int color = charge.session != null ? charge.session.color() : EffectInfo.WHITE;
        launch(player, charge.session, target, velocity, power, settings.thrown);
        GrabNetworking.sendEffect(player.level(), new EffectInfo(settings.effect, target.getBoundingBox().getCenter(), look, strength, color));
        hurt(player, target, damage);
    }

    /** Lets go of someone at speed. Also works on people who weren't held. */
    private static void launch(ServerPlayer player, GrabSession session, LivingEntity target, Vec3 velocity, float power, ThrowSettings settings) {
        if (session != null) {
            GrabManager.end(session, velocity.add(session.velocity.scale(0.6D)));
        } else {
            GrabManager.fling(target, velocity, 0);
        }
        ThrownEntities.add(target, player, power, settings);
    }

    // ---- Punches, kicks and slams ----

    abstract static class Move {
        int ticks = 0;

        /** @return true when the move is over */
        abstract boolean tick(GrabSession session);
    }

    static class Attack extends Move {

        final AttackSettings settings;

        Attack(AttackSettings settings) {
            this.settings = settings;
        }

        @Override
        boolean tick(GrabSession session) {
            this.ticks++;
            int impact = Math.max(1, this.settings.windup);
            if (this.ticks == impact) {
                this.land(session);
            }
            return this.ticks >= impact + this.settings.recovery;
        }

        private void land(GrabSession session) {
            var grabber = session.grabber;
            var victim = session.victim;
            var box = victim.getBoundingBox();
            var direction = box.getCenter().subtract(grabber.getBoundingBox().getCenter()).normalize();
            // Hands hit the near side of their chest. Telekinesis hits all of them.
            var pos = session.hold.style == GrabStyle.TELEKINESIS ? box.getCenter()
                    : box.getCenter().add(0, victim.getBbHeight() * 0.25D, 0).subtract(direction.scale(victim.getBbWidth() * 0.5D));
            float strength = Mth.clamp(this.settings.damage / 10F + this.settings.launch * 0.3F, 0.35F, 1F);

            GrabNetworking.sendEffect(grabber.level(), new EffectInfo(this.settings.effect, pos, direction, strength, session.color()));
            hurt(grabber, victim, this.settings.damage);

            if (this.settings.launch > 0F && GrabManager.session(grabber) == session) {
                float power = this.settings.launch;
                launch(grabber, session, victim, grabber.getLookAngle().scale(power).add(0, 0.25D + 0.1D * power, 0), power, this.settings.thrown);
            }
        }
    }

    public static void attack(ServerPlayer player, AttackSettings settings) {
        var session = GrabManager.session(player);
        if (session == null || session.move != null || isCharging(player) || settings.clips.length == 0) {
            return;
        }

        session.move = new Attack(settings);
        var clip = settings.clips[session.attacks++ % settings.clips.length];
        GrabNetworking.sendAction(player, session.settings.animation, clip, Math.max(1, settings.windup), 0, 0, 0F);
        swing(player, settings.swingEffect, 0F);
    }

    private static class Slam extends Move {

        final SlamSettings settings;
        final boolean dive;
        final double startY;

        Slam(SlamSettings settings, boolean dive, double startY) {
            this.settings = settings;
            this.dive = dive;
            this.startY = startY;
        }

        @Override
        boolean tick(GrabSession session) {
            this.ticks++;
            var grabber = session.grabber;
            grabber.resetFallDistance();

            if (this.dive) {
                boolean landed = this.ticks > 2 && (grabber.onGround() || GrabMath.heightAboveGround(grabber, 1D) < 0.6D);
                if (landed) {
                    GrabNetworking.sendAction(grabber, session.settings.animation, this.settings.clip, 1, 1, 0, 0F);
                    this.land(session, (float) Math.max(0D, this.startY - grabber.getY()));
                } else if (this.ticks > MAX_DIVE_TICKS || grabber.isInWater()) {
                    GrabNetworking.sendActionEnd(grabber);
                } else {
                    return false;
                }
                return true;
            }

            if (this.ticks >= this.settings.windup) {
                this.land(session, 0F);
                return true;
            }
            return false;
        }

        private void land(GrabSession session, float fallen) {
            var grabber = session.grabber;
            var victim = session.victim;
            var level = grabber.level();
            float damage = Math.min(Math.max(this.settings.damage, this.settings.maxDamage), this.settings.damage + this.settings.damagePerBlock * fallen);
            float strength = Mth.clamp(0.55F + fallen / 25F, 0F, 1F);
            var forward = Vec3.directionFromRotation(0F, grabber.yBodyRot);
            var ground = grabber.position().add(forward.scale(session.hold.style == GrabStyle.FEET ? 0.3D : 0.9D));

            GrabNetworking.sendEffect(level, new EffectInfo(this.settings.effect, ground.add(0, 0.05D, 0), forward, strength, session.color()));

            float radius = this.settings.radius;
            if (radius > 0F && this.settings.splashDamage > 0F) {
                for (LivingEntity near : level.getEntitiesOfClass(LivingEntity.class, grabber.getBoundingBox().inflate(radius, 1.5D, radius))) {
                    double distance = near.position().subtract(ground).horizontalDistance();
                    if (near != grabber && near != victim && distance <= radius && !near.isPassengerOfSameVehicle(grabber)
                            && near.hurt(level.damageSources().playerAttack(grabber), this.settings.splashDamage * (float) (1D - 0.5D * distance / radius))) {
                        var away = near.position().subtract(ground).multiply(1, 0, 1).normalize();
                        GrabManager.fling(near, away.scale(0.5D * strength).add(0, 0.35D, 0), 0);
                    }
                }
            }

            hurt(grabber, victim, damage);
            if (!this.settings.keepHolding && GrabManager.session(grabber) == session) {
                GrabManager.end(session, forward.scale(0.15D).add(0, 0.38D, 0));
            }
        }
    }

    public static void slam(ServerPlayer player, SlamSettings settings) {
        var session = GrabManager.session(player);
        // Someone floating a few blocks away can't be slammed by hand.
        if (session == null || session.move != null || isCharging(player) || session.hold.style == GrabStyle.TELEKINESIS) {
            return;
        }

        boolean dive = GrabMath.heightAboveGround(player, settings.diveHeight + 1D) > settings.diveHeight;
        session.move = new Slam(settings, dive, player.getY());
        if (dive) {
            // Palladium's flight would keep pushing back up.
            if (player instanceof PalladiumPlayerExtension ext) {
                ext.palladium$getFlightHandler().setFlightType(FlightHandler.FlightType.NONE);
                new SyncFlightStateMessage(player.getId(), false).sendToTrackingAndSelf(player);
            }
            GrabNetworking.sendAction(player, session.settings.animation, settings.diveClip, 0, 0, 0, settings.diveSpeed);
            swing(player, settings.diveEffect, 1F);
        } else {
            GrabNetworking.sendAction(player, session.settings.animation, settings.clip, settings.windup, 0, 0, 0F);
            swing(player, settings.swingEffect, 0.7F);
        }
    }

    // ---- Telekinesis ----

    /** Moves a floating victim closer or farther. */
    public static void changeDistance(ServerPlayer player, float amount) {
        var session = GrabManager.session(player);
        if (session == null || session.hold.style != GrabStyle.TELEKINESIS) {
            return;
        }
        float distance = Mth.clamp(session.hold.distance + amount, session.settings.minDistance, session.settings.maxDistance);
        if (distance != session.hold.distance) {
            session.hold.distance = distance;
            GrabNetworking.sendDistance(session);
        }
    }

    // ---- Shared ----

    static void hurt(ServerPlayer grabber, LivingEntity victim, float damage) {
        if (damage > 0F && victim.isAlive()) {
            // Without this Minecraft ignores every second hit of a combo.
            victim.invulnerableTime = 0;
            victim.hurt(grabber.damageSources().playerAttack(grabber), damage);
        }
    }

    /** An effect around the player's own hands, before anything is hit. */
    private static void swing(ServerPlayer player, ResourceLocation effect, float strength) {
        var look = player.getLookAngle();
        GrabNetworking.sendEffect(player.level(), new EffectInfo(effect, player.getBoundingBox().getCenter().add(look.scale(0.6D)), look, strength, EffectInfo.WHITE));
    }
}
