package com.createcrafttacz.recipe;

import com.createcrafttacz.CreateCraftTacz;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

import java.io.IOException;
import java.io.Reader;
import java.util.Map;
import java.util.TreeMap;

/**
 * Reads the recipe files of gun packs that were made for Minecraft 1.20.1. They keep their recipes in
 * {@code data/<pack>/recipes}, but Minecraft 1.21.1 only looks in {@code data/<pack>/recipe}, so on 1.21.1 those guns,
 * attachments and ammo have no recipe at all.
 */
final class GunPackRecipeFiles extends SimplePreparableReloadListener<Map<ResourceLocation, JsonObject>> {
    private static final FileToIdConverter OLD_FOLDER = FileToIdConverter.json("recipes");
    private static final FileToIdConverter CURRENT_FOLDER = FileToIdConverter.json("recipe");

    private Map<ResourceLocation, JsonObject> files = Map.of();

    Map<ResourceLocation, JsonObject> files() {
        return files;
    }

    @Override
    protected Map<ResourceLocation, JsonObject> prepare(ResourceManager resources, ProfilerFiller profiler) {
        Map<ResourceLocation, JsonObject> found = new TreeMap<>();
        OLD_FOLDER.listMatchingResources(resources).forEach((file, resource) -> {
            ResourceLocation id = OLD_FOLDER.fileToId(file);
            if (resources.getResource(CURRENT_FOLDER.idToFile(id)).isPresent()) {
                return; // This pack also has a 1.21.1 version of the recipe, and the game has loaded that one
            }
            try (Reader reader = resource.openAsReader()) {
                if (JsonParser.parseReader(reader) instanceof JsonObject json) {
                    found.put(id, json);
                }
            } catch (IOException | JsonParseException e) {
                CreateCraftTacz.LOGGER.warn("Skipping unreadable gun pack recipe {}: {}", file, e.getMessage());
            }
        });
        return found;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonObject> found, ResourceManager resources, ProfilerFiller profiler) {
        files = found;
    }
}
