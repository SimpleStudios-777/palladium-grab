package com.palladiumgrab.test;

import com.mojang.authlib.GameProfile;
import com.palladiumgrab.PalladiumGrab;
import com.palladiumgrab.dummy.LagDummy;
import com.palladiumgrab.grab.EffectInfo;
import com.palladiumgrab.grab.GrabInfo;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabManager;
import com.palladiumgrab.grab.GrabMoves;
import com.palladiumgrab.grab.GrabNetworking;
import com.palladiumgrab.grab.GrabSettings;
import com.palladiumgrab.grab.GrabStyle;
import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketSendListener;
import net.minecraft.network.TickablePacketListener;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.threetag.palladium.power.ability.AbilityUtil;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Tests every move and setting on a server, without opening a game window: ./gradlew runServerTests
 * <p>
 * The hero is a pretend player who presses Palladium's ability keys. The victim is the test player with 120 ping.
 */
public class ServerTests implements FabricGameTest {

    private static final ResourceLocation HERO = new ResourceLocation("palladium_grab_test", "hero");
    private static final ResourceLocation SETTINGS = new ResourceLocation("palladium_grab_gametest", "settings");

    /** Minecraft protects players for this many ticks after they join. */
    private static final int SPAWN_PROTECTION = 60;

    // ---- The test hero's moves ----

    @GameTest(template = EMPTY_STRUCTURE, batch = "a", timeoutTicks = 500)
    public void grabAndLetGo(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.tap(20, "two_hand_grab");
        scene.at(40, () -> {
            check(scene.holds() && scene.dummy().getVehicle() == scene.hero, "held");
            scene.played("palladium_grab:grab");
            check(scene.hero.distanceTo(scene.dummy()) < 2F, "hitbox stays close");
            var info = scene.started.get(0);
            check(info.animation().equals(PalladiumGrab.id("two_hand")) && info.style() == GrabStyle.BODY, "clients are told which animation to play");
        });
        // Switching to another hold without letting go
        scene.tap(42, "one_hand_grab");
        scene.at(50, () -> check(scene.holds() && PalladiumGrab.id("one_hand").equals(GrabManager.getAnimation(scene.hero)), "switched holds"));
        scene.tap(60, "one_hand_grab");
        scene.at(80, () -> check(!scene.holds() && !scene.dummy().isPassenger() && !scene.dummy().hasDisconnected(), "let go"));
        scene.succeed(85);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "b", timeoutTicks = 500)
    public void chargedThrow(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.tap(20, "two_hand_grab");
        scene.hold(40, 34, "two_hand_throw");
        scene.at(60, () -> check(GrabMoves.getCharge(scene.hero) > 0.5F && GrabMoves.getCharge(scene.hero) < 1F, "charging"));
        scene.at(80, () -> {
            check(!scene.holds(), "throw lets go");
            check(scene.thrown == 1, "clients play the thrown animation");
            scene.played("palladium_grab:push");
        });
        scene.at(120, () -> check(scene.fromStart() > 10D, "thrown far, was " + scene.fromStart()));
        scene.succeed(121);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "c", timeoutTicks = 500)
    public void tappedThrow(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.tap(20, "two_hand_grab");
        scene.tap(40, "two_hand_throw");
        scene.at(80, () -> check(!scene.holds() && scene.fromStart() > 0.8D && scene.fromStart() < 9D, "a tap only shoves, was " + scene.fromStart()));
        // Without holding anyone
        scene.at(81, () -> scene.reset(2));
        scene.hold(105, 34, "two_hand_throw");
        scene.at(170, () -> check(scene.fromStart() > 6D, "shove works without a grab, was " + scene.fromStart()));
        scene.succeed(171);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "d", timeoutTicks = 500)
    public void wall(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.at(5, () -> scene.wall(true));
        scene.tap(20, "two_hand_grab");
        scene.hold(40, 34, "two_hand_throw");
        scene.at(110, () -> {
            scene.wall(false);
            scene.played("palladium_grab:wall");
            check(scene.dummy().getHealth() < 15F, "wall hurts, health is " + scene.dummy().getHealth());
        });
        scene.succeed(111);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "e", timeoutTicks = 500)
    public void slam(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.tap(20, "two_hand_grab");
        scene.tap(40, "two_hand_slam");
        scene.at(70, () -> {
            check(!scene.holds() && scene.dummy().getHealth() < 15F, "slam hurts and lets go, health is " + scene.dummy().getHealth());
            scene.played("palladium_grab:swing");
            scene.played("palladium_grab:slam");
        });
        scene.succeed(71);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "f", timeoutTicks = 500)
    public void dive(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.tap(20, "two_hand_grab");
        scene.at(40, () -> scene.moveHero(scene.start.add(0, 12, 0)));
        scene.tap(45, "two_hand_slam");
        scene.at(50, () -> {
            check(scene.holds(), "still held during the dive");
            scene.played("palladium_grab:dive");
            check(!scene.effects.contains("palladium_grab:slam"), "not landed yet");
            scene.moveHero(scene.start);
        });
        scene.at(60, () -> {
            scene.played("palladium_grab:slam");
            check(!scene.holds() && scene.dummy().getHealth() < 11F, "a dive hurts more, health is " + scene.dummy().getHealth());
        });
        scene.succeed(61);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "g", timeoutTicks = 500)
    public void punches(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.tap(20, "one_hand_grab");
        scene.hold(40, 40, "one_hand_punch");
        scene.at(90, () -> {
            check(scene.holds() && scene.dummy().getHealth() <= 14F, "holding the key punches several times, health is " + scene.dummy().getHealth());
            scene.played("palladium_grab:hit");
            check(scene.actions.contains("punch") && scene.actions.contains("hook"), "the combo uses both clips");
            scene.dummy().setHealth(20F);
        });
        scene.tap(95, "one_hand_uppercut");
        scene.at(150, () -> {
            scene.played("palladium_grab:heavy");
            check(!scene.holds() && scene.dummy().getHealth() <= 14F && scene.fromStart() > 3D, "uppercut launches, was " + scene.fromStart());
        });
        scene.succeed(151);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "h", timeoutTicks = 500)
    public void telekinesis(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 7);
        scene.tap(20, "telekinesis_grab");
        scene.at(45, () -> {
            scene.played("palladium_grab:telekinesis_grab");
            check(scene.holds() && scene.floating() > 3D && scene.floating() < 5D, "held from afar, was " + scene.floating());
        });
        scene.hold(46, 16, "telekinesis_farther");
        scene.at(75, () -> check(scene.floating() > 6D, "farther, was " + scene.floating()));
        scene.hold(76, 40, "telekinesis_closer");
        scene.at(130, () -> check(scene.floating() < 3D, "closer, was " + scene.floating()));
        scene.tap(131, "telekinesis_crush");
        scene.at(160, () -> {
            check(scene.holds() && scene.dummy().getHealth() <= 16F, "crush hurts and keeps holding");
            scene.played("palladium_grab:crush");
        });
        scene.hold(161, 32, "telekinesis_fling");
        scene.at(240, () -> check(!scene.holds() && scene.hero.distanceTo(scene.dummy()) > 12F, "fling"));
        scene.succeed(241);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "i", timeoutTicks = 500)
    public void feet(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.tap(20, "foot_grab");
        scene.at(40, () -> check(scene.holds() && scene.started.get(0).style() == GrabStyle.FEET, "foot grab"));
        scene.tap(41, "foot_kick");
        scene.at(90, () -> check(!scene.holds() && scene.dummy().getHealth() <= 15F && scene.fromStart() > 5D, "kick, was " + scene.fromStart()));
        scene.at(91, () -> scene.reset(2));
        scene.tap(115, "foot_grab");
        scene.tap(135, "foot_stomp");
        scene.at(165, () -> check(!scene.holds() && scene.dummy().getHealth() <= 13F, "stomp"));
        scene.succeed(166);
    }

    // ---- Breaking free ----

    @GameTest(template = EMPTY_STRUCTURE, batch = "j", timeoutTicks = 500)
    public void mashing(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.at(5, () -> LagDummy.get().struggling = true);
        scene.tap(20, "two_hand_grab");
        scene.at(160, () -> {
            check(!scene.holds(), "mashing jump breaks free");
            scene.played("palladium_grab:struggle");
            scene.played("palladium_grab:break_free");
            scene.reset(2);
        });
        scene.grab(190, settings -> settings.escapePresses = 0, true);
        scene.at(191, () -> LagDummy.get().struggling = true);
        scene.at(280, () -> check(scene.holds(), "0 presses means no escape"));
        scene.succeed(281);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "k", timeoutTicks = 500)
    public void customEscape(GameTestHelper helper) {
        var scene = new Scene(helper, SETTINGS, 2);
        scene.at(5, () -> {
            scene.givePower(scene.dummy(), SETTINGS);
            LagDummy.get().struggling = true;
        });
        scene.tap(20, "grab");
        scene.at(80, () -> {
            check(scene.holds() && GrabManager.getEscapeProgress(scene.hero) == 0F, "jumping doesn't count");
            check(enabled(scene.dummy(), "held") && !enabled(scene.hero, "held"), "being_held");
            check(!scene.effects.contains("palladium_grab:grab"), "effects can be turned off");
        });
        for (int i = 0; i < 3; i++) {
            scene.tap(81 + i * 6, scene::dummy, "struggle");
        }
        scene.at(100, () -> {
            check(scene.holds() && GrabManager.getEscapeProgress(scene.hero) == 0.75F, "three of four presses");
            check(enabled(scene.hero, "almost_free"), "min_escape");
            scene.played("palladium_grab_gametest:struggle");
        });
        scene.tap(101, scene::dummy, "struggle");
        scene.at(110, () -> check(!scene.holds(), "the struggle ability breaks free"));
        scene.succeed(111);
    }

    @GameTest(template = EMPTY_STRUCTURE, batch = "l", timeoutTicks = 500)
    public void customPush(GameTestHelper helper) {
        var scene = new Scene(helper, SETTINGS, 2);
        scene.tap(20, "grab");
        scene.hold(40, 24, "push");
        scene.at(46, () -> check(!enabled(scene.hero, "half_charged"), "charging too early"));
        scene.at(56, () -> check(enabled(scene.hero, "half_charged"), "charging"));
        scene.at(80, () -> {
            check(!enabled(scene.hero, "half_charged") && !scene.holds(), "released");
            scene.played("palladium_grab_gametest:push");
            check(scene.thrownAnimation != null && scene.thrownAnimation.toString().equals("palladium_grab_gametest:thrown"), "own thrown animation");
        });
        scene.succeed(81);
    }

    // ---- Limits ----

    @GameTest(template = EMPTY_STRUCTURE, batch = "m", timeoutTicks = 500)
    public void limits(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.grab(20, settings -> settings.grabPlayers = false, false);
        scene.grab(21, settings -> settings.maxHealth = 10F, false);
        scene.grab(22, settings -> settings.maxSize = 1F, false);
        scene.grab(23, settings -> settings.maxTime = 30, true);
        scene.at(40, () -> check(scene.holds(), "max_time isn't over yet"));
        scene.at(60, () -> {
            check(!scene.holds(), "max_time");
            scene.reset(2);
        });
        scene.grab(90, settings -> {
            settings.squeezeDamage = 1F;
            settings.squeezeInterval = 10;
            settings.dropDamage = 4F;
        }, true);
        scene.at(135, () -> {
            check(scene.dummy().getHealth() <= 17F, "squeeze_damage, health is " + scene.dummy().getHealth());
            scene.hero.hurt(scene.hero.damageSources().generic(), 5F);
        });
        scene.at(137, () -> check(!scene.holds(), "drop_damage"));

        scene.at(160, () -> {
            LagDummy.remove();
            var zombie = scene.zombie = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(0, 1, 0));
            zombie.moveTo(scene.start.x, scene.start.y, scene.start.z + 1.5D, 180F, 0F);
            check(!GrabManager.grab(scene.hero, zombie, edit(settings -> settings.grabMobs = false)), "grab_mobs");
            check(GrabManager.grab(scene.hero, zombie, edit(settings -> settings.mobEscapeTime = 40)), "mobs can be grabbed");
        });
        scene.at(190, () -> check(GrabLinked.hold(scene.zombie) != null, "mob is held"));
        scene.at(210, () -> check(GrabLinked.hold(scene.zombie) == null, "mob_escape_time"));
        scene.succeed(211);
    }

    /** The pack people copy to get started. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "o", timeoutTicks = 500)
    public void templatePack(GameTestHelper helper) {
        var scene = new Scene(helper, new ResourceLocation("my_grab_pack", "my_hero"), 2);
        scene.tap(20, "grab");
        scene.at(40, () -> check(scene.holds() && scene.started.get(0).animation().toString().equals("my_grab_pack:overhead"), "own animation"));
        scene.hold(41, 34, "throw");
        scene.at(110, () -> {
            check(!scene.holds() && scene.fromStart() > 10D, "throw, was " + scene.fromStart());
            scene.played("my_grab_pack:fire_throw");
        });
        scene.succeed(111);
    }

    /** The examples from the wiki. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "p", timeoutTicks = 500)
    public void wikiExamples(GameTestHelper helper) {
        var scene = new Scene(helper, new ResourceLocation("palladium_grab_gametest", "wiki"), 2);
        scene.at(5, () -> scene.givePower(scene.dummy(), scene.power));
        scene.tap(20, "grab");
        scene.at(40, () -> check(scene.holds(), "grab"));
        scene.hold(41, 45, "throw");
        scene.at(60, () -> check(!AbilityUtil.isEnabled(scene.hero, scene.power, "charged_sound"), "not charged yet"));
        scene.at(85, () -> check(AbilityUtil.isEnabled(scene.hero, scene.power, "charged_sound"), "charged"));
        scene.at(90, () -> {
            check(!scene.holds(), "throw");
            check(!AbilityUtil.getInstance(scene.hero, scene.power, "punch").isUnlocked(), "punch is locked without a victim");
        });
        scene.at(120, () -> scene.reset(2));
        scene.tap(150, "grab");
        scene.tap(170, scene::dummy, "wriggle_out");
        scene.at(172, () -> check(GrabManager.getEscapeProgress(scene.hero) > 0.5F, "wriggle_out helps"));
        scene.succeed(180);
    }

    /** The test player can be the one who grabs. */
    @GameTest(template = EMPTY_STRUCTURE, batch = "n", timeoutTicks = 500)
    public void heldByTestPlayer(GameTestHelper helper) {
        var scene = new Scene(helper, HERO, 2);
        scene.at(20, () -> scene.command("grabdummy grabme"));
        scene.at(120, () -> {
            check(GrabLinked.heldBy(scene.hero) == scene.dummy(), "holds the player");
            check(scene.hero.getHealth() < 20F, "punches");
            scene.command("grabdummy release");
        });
        scene.at(130, () -> {
            check(GrabLinked.hold(scene.hero) == null, "lets go");
            scene.command("grabdummy grabme palladium_grab:foot feet");
        });
        scene.at(150, () -> check(PalladiumGrab.id("foot").equals(GrabManager.getAnimation(scene.dummy())), "any animation can be tried"));
        scene.succeed(151);
    }

    // ---- Helpers ----

    private static void check(boolean passed, String name) {
        if (!passed) {
            throw new GameTestAssertException(name);
        }
    }

    private static boolean enabled(LivingEntity entity, String ability) {
        return AbilityUtil.isEnabled(entity, SETTINGS, ability);
    }

    private static GrabSettings edit(Consumer<GrabSettings> edit) {
        var settings = new GrabSettings();
        edit.accept(settings);
        return settings;
    }

    private static class Scene {

        final GameTestHelper helper;
        final ServerPlayer hero;
        final ResourceLocation power;
        final Vec3 start;
        private Vec3 victimStart;

        // Everything the hero's own game was told
        final List<String> effects = new ArrayList<>();
        final List<String> actions = new ArrayList<>();
        final List<GrabInfo> started = new ArrayList<>();
        int thrown = 0;
        @Nullable
        ResourceLocation thrownAnimation;
        @Nullable
        LivingEntity zombie;

        Scene(GameTestHelper helper, ResourceLocation power, double distance) {
            this.helper = helper;
            this.power = power;
            var level = helper.getLevel();
            var ground = helper.absolutePos(new BlockPos(4, 1, 1));
            while (level.isEmptyBlock(ground.below())) {
                ground = ground.below();
            }
            this.start = Vec3.atBottomCenterOf(ground);
            // Health is easier to follow without healing.
            level.getGameRules().getRule(GameRules.RULE_NATURAL_REGENERATION).set(false, level.getServer());
            // Nobody can be grabbed on a server without PvP.
            level.getServer().setPvpAllowed(true);
            this.hero = new ServerPlayer(level.getServer(), level, new GameProfile(UUIDUtil.createOfflinePlayerUUID("Hero"), "Hero"));
            level.getServer().getPlayerList().placeNewPlayer(new HeroConnection(this::receive), this.hero);
            this.hero.setGameMode(GameType.SURVIVAL);
            this.moveHero(this.start);
            LagDummy.spawn(level, this.start.add(0, 0, distance), 180F, 120);
            this.victimStart = this.start.add(0, 0, distance);
            this.givePower(this.hero, power);
            helper.onEachTick(() -> ((TickablePacketListener) this.hero.connection).tick());
        }

        ServerPlayer dummy() {
            return LagDummy.get().player();
        }

        void at(int tick, Runnable step) {
            this.helper.runAtTickTime(SPAWN_PROTECTION + tick, step);
        }

        void tap(int tick, String ability) {
            this.hold(tick, 2, ability);
        }

        void tap(int tick, java.util.function.Supplier<ServerPlayer> player, String ability) {
            this.at(tick, () -> press(player.get(), this.power, ability, true));
            this.at(tick + 2, () -> press(player.get(), this.power, ability, false));
        }

        void hold(int tick, int ticks, String ability) {
            this.at(tick, () -> press(this.hero, this.power, ability, true));
            this.at(tick + ticks, () -> press(this.hero, this.power, ability, false));
        }

        /** Does what Palladium does when it hears about a key press from a player's game. */
        private static void press(ServerPlayer player, ResourceLocation power, String ability, boolean down) {
            var instance = AbilityUtil.getInstance(player, power, ability);
            check(instance != null, "there is no ability called " + ability + " in " + power);
            if (instance.isUnlocked()) {
                instance.keyPressed(player, down);
            }
        }

        void grab(int tick, Consumer<GrabSettings> edit, boolean works) {
            this.at(tick, () -> check(GrabManager.grab(this.hero, this.dummy(), edit(edit)) == works, "grab at tick " + tick));
        }

        boolean holds() {
            return GrabManager.getVictim(this.hero) == this.dummy();
        }

        double fromStart() {
            return this.dummy().position().distanceTo(this.victimStart);
        }

        double floating() {
            return this.dummy().getBoundingBox().getCenter().distanceTo(this.hero.getEyePosition());
        }

        void moveHero(Vec3 pos) {
            this.hero.connection.teleport(pos.x, pos.y, pos.z, 0F, 0F);
            // Minecraft waits for the player's game to agree before it counts.
            this.hero.absMoveTo(pos.x, pos.y, pos.z, 0F, 0F);
            this.hero.connection.resetPosition();
        }

        void reset(double distance) {
            GrabManager.release(this.hero);
            this.moveHero(this.start);
            this.victimStart = this.start.add(0, 0, distance);
            LagDummy.get().struggling = false;
            this.dummy().setHealth(20F);
            this.dummy().connection.teleport(this.victimStart.x, this.victimStart.y, this.victimStart.z, 180F, 0F);
        }

        void wall(boolean up) {
            var base = BlockPos.containing(this.start).offset(0, 0, 9);
            for (var pos : BlockPos.betweenClosed(base.offset(-3, 0, 0), base.offset(3, 5, 0))) {
                this.helper.getLevel().setBlockAndUpdate(pos, (up ? Blocks.STONE : Blocks.AIR).defaultBlockState());
            }
        }

        void givePower(ServerPlayer player, ResourceLocation power) {
            var server = player.server;
            server.getCommands().performPrefixedCommand(player.createCommandSourceStack().withPermission(4), "superpower set " + power + " @s");
        }

        void command(String command) {
            this.hero.server.getCommands().performPrefixedCommand(this.hero.createCommandSourceStack().withPermission(4), command);
        }

        void played(String effect) {
            check(this.effects.contains(effect), "effect " + effect + " wasn't played, only " + this.effects);
        }

        void succeed(int tick) {
            this.at(tick, () -> {
                check(LagDummy.get() == null || !this.dummy().hasDisconnected(), "test player was disconnected");
                LagDummy.remove();
                this.hero.server.getPlayerList().remove(this.hero);
                this.helper.succeed();
            });
        }

        /** Reads messages the same way the client does. */
        private void receive(Packet<?> packet) {
            if (!(packet instanceof ClientboundCustomPayloadPacket payload) || !payload.getIdentifier().getNamespace().equals("palladium_grab")) {
                return;
            }
            var id = payload.getIdentifier();
            var buf = payload.getData();
            if (id.equals(GrabNetworking.EFFECT)) {
                this.effects.add(EffectInfo.read(buf).effect().toString());
            } else if (id.equals(GrabNetworking.START)) {
                buf.readVarInt();
                buf.readVarInt();
                this.started.add(GrabInfo.read(buf));
            } else if (id.equals(GrabNetworking.THROWN)) {
                buf.readVarInt();
                this.thrown++;
                this.thrownAnimation = buf.readResourceLocation();
                buf.readResourceLocation();
            } else if (id.equals(GrabNetworking.ACTION)) {
                buf.readVarInt();
                buf.readResourceLocation();
                this.actions.add(buf.readUtf());
                return;
            } else {
                return;
            }
            if (buf.isReadable()) {
                throw new IllegalStateException(id + " has " + buf.readableBytes() + " bytes too many");
            }
        }
    }

    /** Goes nowhere. */
    private static class HeroConnection extends Connection {

        private final Consumer<Packet<?>> receiver;

        HeroConnection(Consumer<Packet<?>> receiver) {
            super(PacketFlow.SERVERBOUND);
            this.receiver = receiver;
        }

        @Override
        public void send(Packet<?> packet) {
            this.send(packet, null);
        }

        @Override
        public void send(Packet<?> packet, @Nullable PacketSendListener listener) {
            this.receiver.accept(packet);
            if (listener != null) {
                listener.onSuccess();
            }
        }

        @Override
        public boolean isConnected() {
            return true;
        }

        @Override
        public boolean isMemoryConnection() {
            return true;
        }

        @Override
        public void setReadOnly() {
        }
    }
}
