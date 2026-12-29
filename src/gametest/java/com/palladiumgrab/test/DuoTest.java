package com.palladiumgrab.test;

import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabManager;
import com.palladiumgrab.test.mixin.ConnectionAccessor;
import io.netty.channel.ChannelDuplexHandler;
import io.netty.channel.ChannelHandlerContext;
import io.netty.channel.ChannelPromise;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;

import java.net.InetSocketAddress;
import java.net.Socket;
import java.util.concurrent.TimeUnit;

/** Two real game windows. The host is the hero; the guest gets grabbed and has a connection delayed to about 120 ping. */
class DuoTest {

    private static final int PORT = 25599;
    private static final int ONE_WAY_DELAY = 60;

    static class Host extends GrabTest.Script {

        private int waiting = 0;
        private float health;

        Host() {
            this.at(5, () -> {
                GrabTest.server().setUsesAuthentication(false);
                this.check("world opened", GrabTest.server().publishServer(GameType.SURVIVAL, true, PORT));
            });
            this.at(10, this::waitForGuest);
            this.at(70, () -> {
                GrabTest.command("time set noon");
                GrabTest.command("superpower set palladium_grab_test:hero @s");
                GrabTest.command("tp @s 0 -60 0 0 0");
                GrabTest.command("tp Guest 0 -60 2.5 180 0");
            });
            this.at(110, () -> this.key("v", true));
            this.at(112, () -> this.key("v", false));
            this.at(125, () -> {
                this.check("guest grabbed", GrabManager.isGrabbing(GrabTest.hero()) && guest().getVehicle() == GrabTest.hero());
                this.view(CameraType.THIRD_PERSON_BACK, new float[]{90, 5, 4});
            });
            this.at(130, () -> this.shot("host_01_hold"));
            this.at(140, () -> this.key("space", true));
            this.at(142, () -> this.key("space", false));
            this.at(144, () -> this.key("space", true));
            this.at(170, () -> {
                this.key("space", false);
                this.key("w", true);
                this.key("left.control", true);
            });
            this.at(205, () -> this.shot("host_02_fly"));
            for (int i = 0; i < 30; i++) {
                this.at(206 + i, () -> GrabTest.player().setYRot(GrabTest.player().getYRot() + 6F));
            }
            this.at(240, () -> {
                this.shot("host_03_after_turn");
                this.check("guest still held", GrabManager.isGrabbing(GrabTest.hero()));
                this.key("w", false);
                this.key("left.control", false);
            });
            this.at(260, () -> this.key("v", true));
            this.at(262, () -> this.key("v", false));
            this.at(275, () -> this.check("guest let go", !GrabManager.isGrabbing(GrabTest.hero()) && !guest().isPassenger()));
            this.at(290, () -> this.check("guest still connected", guest() != null));

            // One hand: the guest gets punched, then mashes jump.
            this.at(295, this::faceEachOther);
            this.press(300, "x", 2);
            this.press(325, "v", 2);
            this.at(345, () -> {
                this.check("guest grabbed with one hand", GrabManager.isGrabbing(GrabTest.hero()));
                this.health = guest().getHealth();
            });
            this.press(350, "n", 2);
            this.at(362, () -> this.shot("host_04_punch"));
            this.at(372, () -> this.check(String.format("punch hurts the guest (health %.1f to %.1f)", this.health, guest().getHealth()), guest().getHealth() < this.health));
            this.at(560, () -> this.check("guest broke free by mashing jump", !GrabManager.isGrabbing(GrabTest.hero())));

            // Two hands again, and a full throw.
            this.at(565, this::faceEachOther);
            for (int i = 0; i < 3; i++) {
                this.press(570 + i * 6, "x", 2);
            }
            this.press(600, "v", 2);
            this.at(620, () -> this.check("guest grabbed again", GrabManager.isGrabbing(GrabTest.hero())));
            this.at(622, () -> this.key("b", true));
            this.at(656, () -> this.key("b", false));
            this.at(662, () -> this.shot("host_05_throw"));
            this.at(710, () -> {
                double far = guest().position().distanceTo(GrabTest.hero().position());
                this.check(String.format("guest was thrown (%.1f blocks)", far), far > 9);
                this.check("guest still connected after everything", !guest().hasDisconnected());
            });
            this.at(760, this::finish);
        }

        private void faceEachOther() {
            GrabTest.command("tp @s 0 -60 0 0 0");
            GrabTest.command("tp Guest 0 -60 2 180 0");
        }

        private void waitForGuest() {
            if (guest() == null && ++this.waiting < 1800) {
                this.tick--;
            } else {
                this.check("guest joined", guest() != null);
            }
        }

        private static ServerPlayer guest() {
            return GrabTest.server().getPlayerList().getPlayerByName("Guest");
        }
    }

    static class Guest extends GrabTest.Script {

        private int retry = 0;
        private boolean lagged = false;
        private boolean over = false;
        private int heldTicks = 0;
        private int freeTicks = 0;
        private double worstJump = 0;
        private double worstGap = 0;
        private net.minecraft.world.phys.Vec3 lastOffset;
        private boolean measured = false;
        private int grabs = 0;

        @Override
        boolean startsWorld() {
            return false;
        }

        @Override
        void menuTick(Minecraft minecraft) {
            if (this.lagged && !this.over) {
                this.over = true;
                this.check("stayed connected until the end", false);
                this.finish();
            }
            if (this.over || !(minecraft.screen instanceof TitleScreen) || minecraft.getOverlay() != null || ++this.retry % 20 != 0) {
                return;
            }
            try (var socket = new Socket()) {
                socket.connect(new InetSocketAddress("localhost", PORT), 200);
            } catch (Exception e) {
                return;
            }
            var address = "localhost:" + PORT;
            ConnectScreen.startConnecting(minecraft.screen, minecraft, ServerAddress.parseString(address), new ServerData("Test", address, true), false);
        }

        @Override
        void worldTick(Minecraft minecraft) {
            if (!this.lagged) {
                this.lagged = true;
                ((ConnectionAccessor) minecraft.getConnection().getConnection()).grabTest$getChannel()
                        .pipeline().addBefore("packet_handler", "grab_test_lag", new Lag());
            }

            var player = GrabTest.player();
            var grabber = GrabLinked.heldBy(player);
            if (this.measured) {
                this.mash(grabber != null);
                return;
            }
            if (grabber != null && player.getVehicle() == grabber) {
                this.heldTicks++;
                var offset = player.position().subtract(grabber.position());
                this.worstGap = Math.max(this.worstGap, player.getBoundingBox().getCenter().distanceTo(grabber.getBoundingBox().getCenter()));
                if (this.lastOffset != null && this.heldTicks > 10) {
                    this.worstJump = Math.max(this.worstJump, offset.distanceTo(this.lastOffset));
                }
                this.lastOffset = offset;

                switch (this.heldTicks) {
                    case 15 -> this.shot("guest_01_held_first_person");
                    case 18 -> this.key("left.shift", true);
                    case 24 -> this.key("left.shift", false);
                    case 28 -> this.view(CameraType.THIRD_PERSON_BACK, new float[]{90, 5, 4});
                    case 80 -> this.shot("guest_02_fly_third_person");
                    case 82 -> this.view(CameraType.FIRST_PERSON, null);
                    case 86 -> this.shot("guest_03_fly_first_person");
                    default -> {
                    }
                }
            } else if (this.heldTicks > 0 && ++this.freeTicks == 20) {
                this.check("held the whole time, sneaking didn't escape (" + this.heldTicks + " ticks)", this.heldTicks > 100);
                this.check(String.format("stayed with the hero on the laggy side (worst gap %.2f blocks)", this.worstGap), this.worstGap < 2D);
                this.check(String.format("no stutter against the hero (biggest step %.2f blocks per tick)", this.worstJump), this.worstJump < 0.6D);
                this.measured = true;
                this.freeTicks = 0;
            }
        }

        /** Only the second grab: the third one ends with a throw. */
        private void mash(boolean held) {
            if (this.grabs < 2) {
                this.key("space", held && this.tick % 6 < 3);
            }
            if (held && this.freeTicks > 0) {
                this.grabs++;
            }
            this.freeTicks = held ? 0 : this.freeTicks + 1;
            // Leaves once it has been thrown, after the host has checked where it landed.
            if (this.grabs == 2 && this.freeTicks == 70) {
                this.finish();
            }
        }
    }

    private static class Lag extends ChannelDuplexHandler {

        @Override
        public void channelRead(ChannelHandlerContext context, Object message) {
            context.executor().schedule(() -> context.fireChannelRead(message), ONE_WAY_DELAY, TimeUnit.MILLISECONDS);
        }

        @Override
        public void write(ChannelHandlerContext context, Object message, ChannelPromise promise) {
            context.executor().schedule(() -> context.writeAndFlush(message, promise), ONE_WAY_DELAY, TimeUnit.MILLISECONDS);
        }
    }
}
