package com.palladiumgrab.client;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.palladiumgrab.PalladiumGrab;
import net.fabricmc.fabric.api.resource.IdentifiableResourceReloadListener;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

/** Loads every file in assets/&lt;namespace&gt;/palladium_grab/&lt;folder&gt;, from the mod, addon packs and resource packs. */
class JsonFiles<T> extends SimpleJsonResourceReloadListener implements IdentifiableResourceReloadListener {

    private final String folder;
    private final Function<JsonObject, T> parser;
    private final Set<ResourceLocation> reported = new HashSet<>();
    private Map<ResourceLocation, T> files = Map.of();

    JsonFiles(String folder, Function<JsonObject, T> parser) {
        super(new Gson(), "palladium_grab/" + folder);
        this.folder = folder;
        this.parser = parser;
    }

    @Override
    public ResourceLocation getFabricId() {
        return PalladiumGrab.id(this.folder);
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<ResourceLocation, T> loaded = new HashMap<>();
        files.forEach((id, json) -> {
            try {
                loaded.put(id, this.parser.apply(GsonHelper.convertToJsonObject(json, "file")));
            } catch (Exception e) {
                PalladiumGrab.LOGGER.error("Couldn't load {} from {}: {}", id, this.folder, e.getMessage());
            }
        });
        this.files = loaded;
        this.reported.clear();
        PalladiumGrab.LOGGER.info("Loaded {} grab {}", loaded.size(), this.folder);
    }

    /** Null if there is no such file. That is only written to the log once, since it's usually a typo in a power. */
    @Nullable
    T get(ResourceLocation id) {
        var file = this.files.get(id);
        if (file == null && this.reported.add(id)) {
            PalladiumGrab.LOGGER.warn("There is no {} in {}. It should be at assets/{}/palladium_grab/{}/{}.json", id, this.folder, id.getNamespace(), this.folder, id.getPath());
        }
        return file;
    }
}
