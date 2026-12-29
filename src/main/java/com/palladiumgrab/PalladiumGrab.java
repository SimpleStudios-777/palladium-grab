package com.palladiumgrab;

import com.palladiumgrab.ability.GrabAbilities;
import com.palladiumgrab.dummy.GrabDummyCommand;
import com.palladiumgrab.dummy.LagDummy;
import com.palladiumgrab.grab.GrabManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.particle.v1.FabricParticleTypes;
import net.minecraft.core.Registry;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class PalladiumGrab implements ModInitializer {

    public static final String MOD_ID = "palladium_grab";
    public static final Logger LOGGER = LoggerFactory.getLogger("Palladium Grab");

    public static final SimpleParticleType IMPACT = FabricParticleTypes.simple(true);
    public static final SimpleParticleType SHOCKWAVE = FabricParticleTypes.simple(true);

    public static ResourceLocation id(String path) {
        return new ResourceLocation(MOD_ID, path);
    }

    @Override
    public void onInitialize() {
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("impact"), IMPACT);
        Registry.register(BuiltInRegistries.PARTICLE_TYPE, id("shockwave"), SHOCKWAVE);
        GrabAbilities.register();
        GrabManager.init();
        LagDummy.init();
        GrabDummyCommand.init();
    }
}
