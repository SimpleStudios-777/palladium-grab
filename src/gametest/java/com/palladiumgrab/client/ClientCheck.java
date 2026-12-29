package com.palladiumgrab.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.minecraft.SharedConstants;
import net.minecraft.client.Camera;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Checks the client side without opening a game window: ./gradlew runClientCheck
 * <p>
 * Runs in place of the game. Makes sure all changes to Minecraft's own code still fit, and reads every animation and
 * effect file of the mod and of the packs in this project.
 */
public class ClientCheck implements PreLaunchEntrypoint {

    private static final Logger LOG = LoggerFactory.getLogger("ClientCheck");
    private int failures = 0;

    @Override
    public void onPreLaunch() {
        if (!System.getProperty("grabtest.role", "").equals("check")) {
            return;
        }
        try {
            this.run();
        } catch (Throwable t) {
            this.fail("unexpected error", t);
        }
        LOG.info("RESULT: {} failure(s)", this.failures);
        System.out.flush();
        // Leaves before Minecraft starts.
        Runtime.getRuntime().halt(this.failures == 0 ? 0 : 1);
    }

    private void run() throws Exception {
        // Loading a class applies the mixins to it, and fails if one doesn't fit.
        for (var target : List.<java.util.function.Supplier<Class<?>>>of(() -> Entity.class, () -> LivingEntity.class, () -> Player.class,
                () -> Camera.class, () -> KeyboardHandler.class, () -> ClientPacketListener.class, () -> LivingEntityRenderer.class, () -> ItemInHandRenderer.class)) {
            try {
                var type = target.get();
                long added = java.util.Arrays.stream(type.getDeclaredMethods()).filter(method -> method.getName().contains("palladiumGrab$")).count();
                this.check(added > 0, type.getSimpleName() + " has " + added + " additions");
            } catch (Throwable t) {
                this.fail("mixin", t);
            }
        }

        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();

        var mod = FabricLoader.getInstance().getModContainer("palladium_grab").orElseThrow();
        int classes = 0;
        List<Path> assets = new ArrayList<>();
        for (Path root : mod.getRootPaths()) {
            try (var files = Files.walk(root)) {
                for (Path file : files.toList()) {
                    var name = root.relativize(file).toString().replace('\\', '/');
                    if (name.endsWith(".class") && !name.contains("/mixin/")) {
                        try {
                            Class.forName(name.replace(".class", "").replace('/', '.'), false, ClientCheck.class.getClassLoader()).getDeclaredMethods();
                            classes++;
                        } catch (Throwable t) {
                            this.fail(name, t);
                        }
                    }
                }
            }
            assets.add(root.resolve("assets"));
        }
        this.check(classes > 40, "loaded " + classes + " classes");

        var packs = System.getProperty("grabtest.packs", "");
        for (String pack : packs.split(";")) {
            if (!pack.isEmpty()) {
                try (var folders = Files.list(Path.of(pack))) {
                    folders.map(folder -> folder.resolve("assets")).forEach(assets::add);
                }
            }
        }

        Set<String> animations = new HashSet<>(), effects = new HashSet<>();
        for (Path folder : assets) {
            this.readAll(folder, "animations", animations);
            this.readAll(folder, "effects", effects);
        }
        this.check(animations.containsAll(List.of("palladium_grab:two_hand", "palladium_grab:thrown", "palladium_grab:shove")), "animations: " + animations);
        this.check(effects.containsAll(List.of("palladium_grab:none", "palladium_grab:slam", "palladium_grab:trail")), "effects: " + effects);
    }

    private void readAll(Path assets, String folder, Set<String> found) throws Exception {
        if (!Files.isDirectory(assets)) {
            return;
        }
        try (var files = Files.walk(assets)) {
            for (Path file : files.toList()) {
                var name = assets.relativize(file).toString().replace('\\', '/');
                int split = name.indexOf("/palladium_grab/" + folder + "/");
                if (split < 0 || !name.endsWith(".json")) {
                    continue;
                }
                var id = name.substring(0, split) + ":" + name.substring(split + folder.length() + 17, name.length() - 5);
                try {
                    var json = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                    if (folder.equals("animations")) {
                        this.readAnimation(json);
                    } else {
                        this.readEffect(json);
                    }
                    found.add(id);
                } catch (Throwable t) {
                    this.fail(id, t);
                }
            }
        }
    }

    private void readAnimation(JsonObject json) {
        var animation = GrabAnimation.parse(json);
        for (float time = 0; time < 100; time += 0.7F) {
            checkPose(animation.sample(time, 0F, 0F, false));
            checkPose(animation.sample(time, 1F, 0.6F, false));
            checkPose(animation.sample(time, 1F, 1F, true));
            for (var move : animation.moves().values()) {
                checkPose(move.sample(time));
            }
        }
    }

    private static void checkPose(GrabAnimation.Pose pose) {
        if (!pose.position.isFinite() || pose.position.length() > 4F || !pose.rotation.isFinite()) {
            throw new IllegalStateException("The victim ends up at " + pose.position);
        }
    }

    private void readEffect(JsonObject json) {
        for (var sound : GrabEffect.parse(json).sounds()) {
            if (!BuiltInRegistries.SOUND_EVENT.containsKey(sound.sound())) {
                throw new IllegalStateException("There is no sound called " + sound.sound());
            }
        }
    }

    private void check(boolean passed, String name) {
        if (!passed) {
            this.failures++;
        }
        LOG.info("{} {}", passed ? "PASS" : "FAIL", name);
    }

    private void fail(String name, Throwable t) {
        this.failures++;
        LOG.error("FAIL {}", name, t);
    }
}
