package com.palladiumgrab.test;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.palladiumgrab.client.LabAccess;
import com.palladiumgrab.dummy.LagDummy;
import com.palladiumgrab.grab.GrabManager;
import com.palladiumgrab.grab.GrabSettings;
import com.palladiumgrab.grab.GrabStyle;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

/**
 * Stays open and waits for lab/request.json. Then it reloads the animations from the source folder, freezes each asked
 * for moment, and saves them all in one picture. Makes it quick to tune poses without restarting the game.
 */
class Lab extends GrabTest.Script {

    private static final Logger LOG = LoggerFactory.getLogger("Lab");
    private static final int CELL = 300;

    private final Path folder = Path.of("lab").toAbsolutePath();
    private final Path animations = Path.of("../../src/main/resources/assets/palladium_grab/palladium_grab/animations").toAbsolutePath().normalize();
    private JsonArray shots;
    private String name;
    private int columns;
    private int index;
    private int wait = 0;
    private int step = 0;
    private String state = "";
    private String grabbed = "";
    private NativeImage sheet;

    Lab() {
        this.at(20, () -> {
            GrabTest.command("time set noon");
            GrabTest.command("gamerule doDaylightCycle false");
            GrabTest.command("superpower set palladium_grab_test:hero @s");
            GrabTest.command("grabdummy spawn 0");
        });
    }

    @Override
    void worldTick(Minecraft minecraft) {
        if (this.tick < 60) {
            return;
        }
        try {
            if (this.shots == null) {
                this.poll();
            } else if (--this.wait <= 0) {
                this.advance(minecraft);
            }
        } catch (Exception e) {
            LOG.error("Lab failed", e);
            this.shots = null;
        }
    }

    private void poll() throws Exception {
        var request = this.folder.resolve("request.json");
        if (this.tick % 5 != 0 || !Files.exists(request)) {
            return;
        }
        var json = JsonParser.parseString(Files.readString(request)).getAsJsonObject();
        Files.delete(request);
        if (json.has("quit")) {
            this.finish();
            return;
        }
        LabAccess.loadAnimations(this.animations);
        this.name = json.get("name").getAsString();
        this.shots = json.getAsJsonArray("shots");
        this.columns = GsonHelper.getAsInt(json, "columns", 5);
        this.index = 0;
        this.step = 0;
        int rows = (this.shots.size() + this.columns - 1) / this.columns;
        this.sheet = new NativeImage(this.columns * CELL, rows * CELL, true);
        Minecraft.getInstance().options.hideGui = !GsonHelper.getAsBoolean(json, "hud", false);
    }

    private void advance(Minecraft minecraft) throws Exception {
        var shot = this.shots.get(this.index).getAsJsonObject();
        var player = GrabTest.player();

        switch (this.step) {
            case 0 -> {
                var wanted = GsonHelper.getAsString(shot, "state", "ground");
                this.wait = this.enter(wanted);
                this.step = 1;
            }
            case 1 -> {
                var animation = GsonHelper.getAsString(shot, "anim", "");
                if (!animation.equals(this.grabbed) || !animation.isEmpty() && !LabAccess.isHolding(player)) {
                    this.grabbed = animation;
                    this.grab(animation, GsonHelper.getAsString(shot, "style", "body"));
                    this.wait = 14;
                }
                this.step = 2;
            }
            case 2 -> {
                this.pose(shot);
                this.step = 3;
                this.wait = 1;
            }
            case 3 -> {
                this.capture(minecraft);
                this.step = 0;
                if (++this.index >= this.shots.size()) {
                    Files.createDirectories(this.folder);
                    this.sheet.writeToFile(this.folder.resolve(this.name + ".png"));
                    this.sheet.close();
                    this.shots = null;
                    LabAccess.action(player, null, null, 0, 0, 0, 0F);
                    Files.writeString(this.folder.resolve(this.name + ".done"), "done");
                    LOG.info("Lab sheet {} saved", this.name);
                }
            }
            default -> {
            }
        }
    }

    private void pose(JsonObject shot) {
        var player = GrabTest.player();
        player.setXRot(GsonHelper.getAsFloat(shot, "pitch", 0F));
        LabAccess.freeze(player, GsonHelper.getAsInt(shot, "t", 60));
        var move = shot.has("move") ? shot.get("move").getAsString() : null;
        LabAccess.action(player, "palladium_grab:" + (this.grabbed.isEmpty() ? "shove" : this.grabbed), move, GsonHelper.getAsInt(shot, "impact", 0),
                GsonHelper.getAsInt(shot, "at", 0), GsonHelper.getAsInt(shot, "charge", 0), GsonHelper.getAsFloat(shot, "dive", 0F));
        if (GsonHelper.getAsBoolean(shot, "fp", false)) {
            this.view(CameraType.FIRST_PERSON, null);
        } else {
            var angle = shot.has("view") ? shot.getAsJsonArray("view") : null;
            this.view(CameraType.THIRD_PERSON_BACK, angle == null ? new float[]{90, 5, 3.6F}
                    : new float[]{angle.get(0).getAsFloat(), angle.get(1).getAsFloat(), angle.get(2).getAsFloat()});
        }
    }

    private int enter(String wanted) {
        if (wanted.equals(this.state)) {
            return 0;
        }
        boolean flying = !this.state.isEmpty() && !this.state.equals("ground");
        this.state = wanted;
        this.key("w", false);
        this.key("left.control", false);

        if (wanted.equals("ground")) {
            GrabTest.server().execute(() -> {
                var hero = GrabTest.hero();
                ((net.threetag.palladium.entity.PalladiumPlayerExtension) hero).palladium$getFlightHandler().setFlightType(net.threetag.palladium.entity.FlightHandler.FlightType.NONE);
                new net.threetag.palladium.network.SyncFlightStateMessage(hero.getId(), false).sendToTrackingAndSelf(hero);
                hero.connection.teleport(hero.getX(), -60D, hero.getZ(), 0F, 0F);
            });
            return 15;
        }

        int time = 0;
        if (!flying) {
            // Double tap jump, then climb.
            this.later(1, () -> this.key("space", true));
            this.later(3, () -> this.key("space", false));
            this.later(5, () -> this.key("space", true));
            this.later(45, () -> this.key("space", false));
            time = 55;
        }
        if (wanted.equals("fly")) {
            this.later(time + 1, () -> {
                GrabTest.player().setXRot(0F);
                this.key("w", true);
                this.key("left.control", true);
            });
            time += 32;
        }
        return time;
    }

    private void later(int ticks, Runnable step) {
        this.at(this.tick + ticks, step);
    }

    private void grab(String animation, String style) {
        GrabTest.server().execute(() -> {
            var hero = GrabTest.hero();
            GrabManager.release(hero);
            if (!animation.isEmpty()) {
                var settings = new GrabSettings();
                settings.animation = new ResourceLocation("palladium_grab", animation);
                settings.style = GrabStyle.valueOf(style.toUpperCase(Locale.ROOT));
                settings.escapePresses = 0;
                settings.distance = 2.6F;
                GrabManager.grab(hero, LagDummy.get().player(), settings);
            }
        });
    }

    private void capture(Minecraft minecraft) {
        try (var image = Screenshot.takeScreenshot(minecraft.getMainRenderTarget())) {
            int size = Math.min(image.getWidth(), image.getHeight());
            int left = (image.getWidth() - size) / 2, top = (image.getHeight() - size) / 2;
            int column = this.index % this.columns, row = this.index / this.columns;
            image.resizeSubRectTo(left, top, size, size, this.cell);
            this.cell.copyRect(this.sheet, 0, 0, column * CELL, row * CELL, CELL - 2, CELL - 2, false, false);
        }
    }

    private final NativeImage cell = new NativeImage(CELL, CELL, true);
}
