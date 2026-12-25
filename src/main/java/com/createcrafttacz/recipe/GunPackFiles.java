package com.createcrafttacz.recipe;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.tacz.InGameNames;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import net.minecraft.resources.FileToIdConverter;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimplePreparableReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.io.Reader;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Reads the recipe files of gun packs that were made for Minecraft 1.20.1. They keep their recipes in
 * {@code data/<pack>/recipes}, but Minecraft 1.21.1 only looks in {@code data/<pack>/recipe}, so on 1.21.1 those guns,
 * attachments and ammo have no recipe at all.
 */
final class GunPackFiles extends SimplePreparableReloadListener<GunPackFiles.Content> {
    private static final FileToIdConverter OLD_FOLDER = FileToIdConverter.json("recipes");
    private static final FileToIdConverter CURRENT_FOLDER = FileToIdConverter.json("recipe");

    /**
     * @param oldRecipes what is in the old recipe files
     * @param names      the names of the gun packs and the things in them
     */
    record Content(Map<ResourceLocation, JsonObject> oldRecipes, InGameNames names) {
    }

    @Nullable
    private Content content;

    /** Only there after the data packs have loaded. */
    Content content() {
        return Objects.requireNonNull(content);
    }

    @Override
    protected Content prepare(ResourceManager resources, ProfilerFiller profiler) {
        return new Content(oldRecipes(resources), new InGameNames(resources));
    }

    @Override
    protected void apply(Content content, ResourceManager resources, ProfilerFiller profiler) {
        this.content = content;
    }

    private static Map<ResourceLocation, JsonObject> oldRecipes(ResourceManager resources) {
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
}
