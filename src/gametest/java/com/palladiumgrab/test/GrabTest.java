package com.palladiumgrab.test;

import com.mojang.blaze3d.platform.InputConstants;
import com.palladiumgrab.dummy.LagDummy;
import com.palladiumgrab.grab.GrabLinked;
import com.palladiumgrab.grab.GrabManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.TreeMap;

/** Plays through a grab by itself with real key presses, checks the result and saves screenshots. */
public class GrabTest implements ClientModInitializer {

    private static final Logger LOG = LoggerFactory.getLogger("GrabTest");
    public static float[] orbit = null;

    @Override
    public void onInitializeClient() {
        var script = switch (System.getProperty("grabtest.role", "solo")) {
            case "host" -> new DuoTest.Host();
            case "guest" -> new DuoTest.Guest();
            case "lab" -> new Lab();
            case "moves1" -> new MovesTest(true);
            case "moves2" -> new MovesTest(false);
            case "escape" -> new EscapeTest();
            default -> new Solo();
        };
        ClientTickEvents.END_CLIENT_TICK.register(script::tick);
    }

    private static class Solo extends Script {

        private double worstGap = 0;
        private boolean measuring = false;

        Solo() {
            this.at(20, () -> {
                command("time set noon");
                command("superpower set palladium_grab_test:hero @s");
                command("grabdummy spawn 120");
                this.view(CameraType.FIRST_PERSON, null);
            });
            this.at(60, () -> this.shot("01_before"));
            this.at(62, () -> this.key("v", true));
            this.at(64, () -> this.key("v", false));
            this.at(67, () -> this.view(CameraType.THIRD_PERSON_BACK, new float[]{90, 5, 4}));
            this.at(69, () -> this.shot("02_reaching"));
            this.at(85, () -> {
                this.check("grab started", held());
                this.check("client knows who is held", clientHeld());
                this.shot("03_hold_side");
            });
            this.at(90, () -> this.view(CameraType.THIRD_PERSON_BACK, new float[]{135, 10, 4}));
            this.at(95, () -> this.shot("04_hold_front"));
            this.at(97, () -> this.view(CameraType.FIRST_PERSON, null));
            this.at(102, () -> this.shot("05_hold_first_person"));
            // Take off with a double tap of jump, climb, then sprint into fast flight.
            this.at(105, () -> this.key("space", true));
            this.at(107, () -> this.key("space", false));
            this.at(109, () -> this.key("space", true));
            this.at(135, () -> {
                this.key("space", false);
                this.view(CameraType.THIRD_PERSON_BACK, new float[]{90, 5, 4});
            });
            this.at(145, () -> this.shot("06_hover_side"));
            this.at(146, () -> {
                this.measuring = true;
                this.key("w", true);
                this.key("left.control", true);
            });
            this.at(175, () -> this.shot("07_fly_side"));
            this.at(177, () -> this.view(CameraType.THIRD_PERSON_BACK, new float[]{140, 15, 5}));
            this.at(181, () -> this.shot("08_fly_front"));
            this.at(183, () -> this.view(CameraType.THIRD_PERSON_BACK, new float[]{0, 20, 5}));
            this.at(187, () -> this.shot("09_fly_behind"));
            this.at(189, () -> this.view(CameraType.FIRST_PERSON, null));
            this.at(193, () -> this.shot("10_fly_first_person"));
            this.at(195, () -> this.view(CameraType.THIRD_PERSON_BACK, new float[]{90, 5, 4}));
            for (int i = 0; i < 20; i++) {
                this.at(196 + i, () -> player().setYRot(player().getYRot() + 9F));
            }
            this.at(212, () -> this.shot("11_hard_turn"));
            this.at(222, () -> player().setXRot(-45F));
            this.at(236, () -> this.shot("12_climb"));
            this.at(238, () -> player().setXRot(40F));
            this.at(246, () -> this.shot("13_dive"));
            this.at(247, () -> player().setXRot(0F));
            this.at(255, () -> {
                this.check("still held after flying", held() && clientHeld());
                this.check("server hitbox stayed with grabber (worst gap " + String.format("%.2f", this.worstGap) + " blocks)", this.worstGap < 2.0);
                this.measuring = false;
                this.key("w", false);
                this.key("left.control", false);
            });
            this.at(275, () -> this.key("v", true));
            this.at(277, () -> this.key("v", false));
            this.at(279, () -> this.shot("14_let_go"));
            this.at(290, () -> {
                this.check("let go", !held() && !clientHeld() && !dummy().isPassenger());
                LOG.info("ping shown for dummy: {}", dummy().latency);
            });
            // Breaking free.
            this.at(300, () -> {
                command("grabdummy spawn 120");
                command("execute at @s run tp LagDummy ~ ~ ~1.5");
            });
            this.at(301, () -> server().execute(() -> {
                var hero = hero();
                GrabManager.grab(hero, dummy(), new com.palladiumgrab.grab.GrabSettings());
                LagDummy.get().struggling = true;
            }));
            this.at(311, () -> this.check("second grab works", held()));
            this.at(420, () -> this.check("mashing jump breaks free", !held()));
            // A normal mob.
            this.at(425, () -> {
                command("grabdummy remove");
                command("execute at @s run summon minecraft:zombie ^ ^ ^2 {NoAI:1b,ArmorItems:[{},{},{},{id:\"stone_button\",Count:1b}]}");
            });
            this.at(430, () -> server().execute(() -> {
                var hero = hero();
                var zombie = hero.level().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, hero.getBoundingBox().inflate(8)).get(0);
                this.check("zombie can be grabbed", GrabManager.grab(hero, zombie, new com.palladiumgrab.grab.GrabSettings()));
            }));
            this.at(446, () -> this.shot("15_zombie"));
            this.at(452, this::finish);
        }

        @Override
        void worldTick(Minecraft minecraft) {
            if (this.measuring && LagDummy.get() != null) {
                this.worstGap = Math.max(this.worstGap, hero().getBoundingBox().getCenter().distanceTo(dummy().getBoundingBox().getCenter()));
            }
        }
    }

    abstract static class Script {

        private final TreeMap<Integer, Runnable> steps = new TreeMap<>();
        protected int tick = -1;
        private boolean creating = false;
        private int failures = 0;

        boolean startsWorld() {
            return true;
        }

        void menuTick(Minecraft minecraft) {
        }

        void worldTick(Minecraft minecraft) {
        }

        void finish() {
            LOG.info("RESULT: {} failure(s)", this.failures);
            Minecraft.getInstance().stop();
        }

        final void tick(Minecraft minecraft) {
            minecraft.mouseHandler.releaseMouse();
            minecraft.gui.getChat().clearMessages(false);

            if (minecraft.level == null || minecraft.player == null) {
                this.menuTick(minecraft);
                if (this.startsWorld() && !this.creating && minecraft.screen instanceof TitleScreen && minecraft.getOverlay() == null) {
                    this.creating = true;
                    minecraft.options.pauseOnLostFocus = false;
                    minecraft.options.getSoundSourceOptionInstance(SoundSource.MASTER).set(0D);
                    minecraft.options.renderDistance().set(6);
                    minecraft.createWorldOpenFlows().createFreshLevel("grabtest_" + System.currentTimeMillis(),
                            new LevelSettings("Grab Test", GameType.SURVIVAL, false, Difficulty.EASY, true, new GameRules(), WorldDataConfiguration.DEFAULT),
                            new WorldOptions(1L, false, false),
                    access -> access.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                }
                return;
            }

            if (minecraft.screen != null) {
                minecraft.setScreen(null);
            }

            this.tick++;
            var step = this.steps.get(this.tick);
            if (step != null) {
                try {
                    step.run();
                } catch (Throwable t) {
                    this.failures++;
                    LOG.error("FAIL step {}", this.tick, t);
                }
            }

            this.worldTick(minecraft);
        }

        /** Several things can be planned for the same tick. */
        void at(int tick, Runnable step) {
            this.steps.merge(tick, step, (first, second) -> () -> {
                first.run();
                second.run();
            });
        }

        void press(int tick, String name, int ticks) {
            this.at(tick, () -> this.key(name, true));
            this.at(tick + ticks, () -> this.key(name, false));
        }

        void note(String text) {
            LOG.info("NOTE {}", text);
        }

        void view(CameraType type, float[] angle) {
            Minecraft.getInstance().options.setCameraType(type);
            orbit = angle;
        }

        void key(String name, boolean down) {
            // The same way a real key press comes in. Palladium listens to it for switching pages.
            var minecraft = Minecraft.getInstance();
            minecraft.keyboardHandler.keyPress(minecraft.getWindow().getWindow(), InputConstants.getKey("key.keyboard." + name).getValue(), 0, down ? 1 : 0, 0);
        }

        void shot(String name) {
            var minecraft = Minecraft.getInstance();
            Screenshot.grab(minecraft.gameDirectory, name + ".png", minecraft.getMainRenderTarget(), message -> {
            });
        }

        void check(String name, boolean passed) {
            if (!passed) {
                this.failures++;
            }
            LOG.info("{} {}", passed ? "PASS" : "FAIL", name);
        }
    }

    static net.minecraft.client.player.LocalPlayer player() {
        return Minecraft.getInstance().player;
    }

    static MinecraftServer server() {
        return Minecraft.getInstance().getSingleplayerServer();
    }

    static ServerPlayer hero() {
        return server().getPlayerList().getPlayer(player().getUUID());
    }

    static ServerPlayer dummy() {
        return LagDummy.get().player();
    }

    static boolean held() {
        return GrabManager.isGrabbing(hero()) && dummy().getVehicle() == hero();
    }

    static boolean clientHeld() {
        var entity = Minecraft.getInstance().level.getPlayerByUUID(dummy().getUUID());
        return entity != null && GrabLinked.heldBy(entity) == player() && entity.getVehicle() == player();
    }

    static void command(String command) {
        var server = server();
        server.execute(() -> server.getCommands().performPrefixedCommand(hero().createCommandSourceStack().withPermission(4), command));
    }
}
