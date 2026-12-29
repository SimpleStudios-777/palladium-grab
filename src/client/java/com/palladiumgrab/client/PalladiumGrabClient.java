package com.palladiumgrab.client;

import com.palladiumgrab.PalladiumGrab;
import com.palladiumgrab.grab.EffectInfo;
import com.palladiumgrab.grab.GrabInfo;
import com.palladiumgrab.grab.GrabNetworking;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.threetag.palladium.event.PalladiumClientEvents;

import java.util.function.Function;

public class PalladiumGrabClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(GrabAnimations.FILES);
        ResourceManagerHelper.get(PackType.CLIENT_RESOURCES).registerReloadListener(GrabEffects.FILES);
        PalladiumClientEvents.REGISTER_ANIMATIONS.register(registry -> registry.accept(PalladiumGrab.id("grab"), new GrabPoseAnimation()));
        ParticleFactoryRegistry.getInstance().register(PalladiumGrab.IMPACT, ImpactParticle.Provider::new);
        ParticleFactoryRegistry.getInstance().register(PalladiumGrab.SHOCKWAVE, ShockwaveParticle.Provider::new);

        receive(GrabNetworking.START, buf -> {
            int grabber = buf.readVarInt(), victim = buf.readVarInt();
            var info = GrabInfo.read(buf);
            return () -> ClientGrabs.start(grabber, victim, info);
        });
        receive(GrabNetworking.END, buf -> {
            int grabber = buf.readVarInt(), victim = buf.readVarInt();
            return () -> ClientGrabs.end(grabber, victim);
        });
        receive(GrabNetworking.ACTION, buf -> {
            int player = buf.readVarInt();
            var animation = buf.readResourceLocation();
            var clip = buf.readUtf();
            int impact = buf.readVarInt(), elapsed = buf.readVarInt(), charge = buf.readVarInt();
            float dive = buf.readFloat();
            return () -> ClientActions.start(player, animation, clip, impact, elapsed, charge, dive);
        });
        receive(GrabNetworking.ACTION_END, buf -> {
            int player = buf.readVarInt();
            return () -> ClientActions.stop(player);
        });
        receive(GrabNetworking.STRUGGLE, buf -> {
            int grabber = buf.readVarInt(), victim = buf.readVarInt();
            return () -> ClientGrabs.struggle(grabber, victim);
        });
        receive(GrabNetworking.DISTANCE, buf -> {
            int grabber = buf.readVarInt(), victim = buf.readVarInt();
            float distance = buf.readFloat();
            return () -> ClientGrabs.distance(grabber, victim, distance);
        });
        receive(GrabNetworking.THROWN, buf -> {
            int victim = buf.readVarInt();
            var animation = buf.readResourceLocation();
            var trail = buf.readResourceLocation();
            return () -> ClientThrows.add(victim, animation, trail);
        });
        receive(GrabNetworking.EFFECT, buf -> {
            var effect = EffectInfo.read(buf);
            return () -> GrabEffects.play(effect);
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(PalladiumGrabClient::clear));
        ClientTickEvents.END_CLIENT_TICK.register(PalladiumGrabClient::tick);
        WorldRenderEvents.AFTER_ENTITIES.register(FirstPersonGrab::render);
    }

    /** Reads on the network thread, then runs on the game's own thread. */
    private static void receive(ResourceLocation id, Function<FriendlyByteBuf, Runnable> reader) {
        ClientPlayNetworking.registerGlobalReceiver(id, (client, handler, buf, sender) -> client.execute(reader.apply(buf)));
    }

    private static void tick(Minecraft minecraft) {
        if (minecraft.level == null) {
            clear();
        } else if (!minecraft.isPaused()) {
            ClientGrabs.tick();
            ClientThrows.tick();
            ClientActions.tick(minecraft);
            GrabEffects.tick(minecraft);
        }
    }

    private static void clear() {
        ClientGrabs.clear();
        ClientThrows.clear();
        ClientActions.clear();
        GrabEffects.clear();
    }
}
