package com.createcrafttacz.config;

import com.createcrafttacz.cost.Craftable;
import com.createcrafttacz.cost.MaterialNames;
import com.createcrafttacz.tacz.InGameNames;

import java.nio.file.Path;
import java.util.List;

/**
 * The two ways to change the recipes: materials.toml replaces a material in all of them, and the files in the folder
 * allrecipes change single ones.
 */
public final class RecipeConfig {
    private RecipeConfig() {
    }

    /**
     * Reads the files, brings them up to date, and returns the recipes the way the player wants them.
     *
     * @param names       to find what the player has written
     * @param inGameNames for the notes that make the files easier to read
     */
    public static List<Craftable> apply(Path folder, List<Craftable> originals, MaterialNames names,
                                        InGameNames inGameNames, ConfigProblems problems) {
        List<Craftable> craftables = MaterialsConfig.update(folder, originals, names, inGameNames, problems).stream()
                .map(Craftable::fitIntoBasin).toList();
        return AllRecipesConfig.update(folder, craftables, names, inGameNames, problems);
    }
}
