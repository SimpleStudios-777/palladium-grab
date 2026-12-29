package com.palladiumgrab.grab;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Watches everyone who was just thrown and hurts them when they fly into a wall. */
class ThrownEntities {

    private static final int MAX_TICKS = 50;
    private static final double MIN_SPEED = 0.45D;
    private static final List<Thrown> THROWN = new ArrayList<>();

    static void add(LivingEntity victim, ServerPlayer thrower, float speed, ThrowSettings settings) {
        THROWN.removeIf(thrown -> thrown.victim == victim);
        THROWN.add(new Thrown(victim, thrower, speed, settings));
        GrabNetworking.sendThrown(victim, settings);
    }

    static void clear() {
        THROWN.clear();
    }

    static void tick() {
        THROWN.removeIf(Thrown::tick);
    }

    private static class Thrown {

        final LivingEntity victim;
        final ServerPlayer thrower;
        final float speed;
        final ThrowSettings settings;
        Vec3 position;
        Vec3 movement = Vec3.ZERO;
        int ticks = 0;

        Thrown(LivingEntity victim, ServerPlayer thrower, float speed, ThrowSettings settings) {
            this.victim = victim;
            this.thrower = thrower;
            this.speed = speed;
            this.settings = settings;
            this.position = victim.position();
        }

        /** @return true once there is nothing left to watch */
        boolean tick() {
            if (++this.ticks > MAX_TICKS || !this.victim.isAlive() || this.victim.isRemoved() || GrabLinked.hold(this.victim) != null) {
                return true;
            }

            var moved = this.victim.position().subtract(this.position);
            this.position = this.victim.position();
            var before = this.movement.multiply(1, 0, 1);
            double speed = before.length();

            // Players move themselves, so their speed is measured from where they end up. A laggy one can stand still for
            // a tick, which is why there also has to be a wall in the way.
            if (speed > MIN_SPEED && moved.horizontalDistance() < speed * 0.5D) {
                var ahead = this.victim.getBoundingBox().move(before.normalize().scale(0.35D)).deflate(0D, 0.2D, 0D);
                if (!this.victim.level().noCollision(this.victim, ahead)) {
                    this.hitWall(before.normalize(), (float) Math.min(1D, speed / Math.max(0.5D, this.speed)));
                    return true;
                }
                if (moved.horizontalDistance() < 0.01D) {
                    return false;
                }
            }

            this.movement = moved;
            return this.ticks > 6 && this.victim.onGround() && moved.length() < 0.2D;
        }

        private void hitWall(Vec3 direction, float strength) {
            var pos = this.victim.getBoundingBox().getCenter().add(direction.scale(this.victim.getBbWidth() / 2D));
            GrabNetworking.sendEffect(this.victim.level(), new EffectInfo(this.settings.wallEffect, pos, direction, strength, EffectInfo.WHITE));
            if (this.settings.wallDamage > 0F) {
                this.victim.invulnerableTime = 0;
                this.victim.hurt(this.victim.damageSources().playerAttack(this.thrower), this.settings.wallDamage * strength);
            }
        }
    }
}
