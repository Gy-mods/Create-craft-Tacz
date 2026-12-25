package com.createcrafttacz.recipe;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.config.ConfigProblems;
import com.createcrafttacz.config.RecipeConfig;
import com.createcrafttacz.cost.Cost;
import com.createcrafttacz.cost.Craftable;
import com.createcrafttacz.cost.MaterialNames;
import com.createcrafttacz.cost.Part;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.foundation.recipe.RecipeFinder;
import com.simibubi.create.foundation.recipe.trie.RecipeTrieFinder;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.jetbrains.annotations.Nullable;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Gives every TaCZ item a Create recipe each time the data packs load. */
@EventBusSubscriber(modid = CreateCraftTacz.MOD_ID)
public final class RecipeGenerator {
    @Nullable
    private static RecipeManager recipeManager;
    @Nullable
    private static GunPackFiles gunPacks;

    private RecipeGenerator() {
    }

    @SubscribeEvent
    public static void onDataPacksLoad(AddReloadListenerEvent event) {
        recipeManager = event.getServerResources().getRecipeManager();
        gunPacks = new GunPackFiles();
        event.addListener(gunPacks);
    }

    /** Tags and gun packs are complete at this point. TaCZ finishes its own recipes in the same event, before us. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDataPacksLoaded(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && recipeManager != null) {
            Path configFolder = FMLPaths.CONFIGDIR.get().resolve(CreateCraftTacz.MOD_ID);
            addRecipes(recipeManager, gunPacks.content(), event.getRegistryAccess(), configFolder);
            recipeManager = null;
            gunPacks = null;
        }
    }

    /** A data pack recipe saved under this id replaces the generated one. */
    public static ResourceLocation idFor(TaczEntry entry) {
        return entry.kind().isMixed() ? AmmoMixingRecipe.idFor(entry) : GunsmithAssemblyRecipe.idFor(entry);
    }

    private static void addRecipes(RecipeManager manager, GunPackFiles.Content gunPacks, HolderLookup.Provider registries,
                                   Path configFolder) {
        MaterialNames names = new MaterialNames(registries);
        List<Craftable> craftables = new OriginalRecipes(manager, gunPacks.oldRecipes(), registries, names).all();
        if (craftables.isEmpty()) {
            return;
        }
        ConfigProblems problems = new ConfigProblems();
        craftables = RecipeConfig.apply(configFolder, craftables, names, gunPacks.names(), problems);
        problems.announce();

        Map<ResourceLocation, RecipeHolder<?>> recipes = new LinkedHashMap<>();
        manager.getRecipes().forEach(recipe -> recipes.put(recipe.id(), recipe));
        int others = recipes.size();
        for (Craftable craftable : craftables) {
            if (craftable.origin() != Craftable.Origin.DATA_PACK) {
                ResourceLocation id = idFor(craftable.entry());
                recipes.remove(id); // The player has changed the recipe of a data pack
                for (int i = 0; i < craftable.recipes().size(); i++) {
                    ResourceLocation numbered = i == 0 ? id : id.withSuffix("/" + (i + 1));
                    recipes.putIfAbsent(numbered, new RecipeHolder<>(numbered, createRecipe(numbered, craftable, craftable.recipes().get(i))));
                }
            }
        }
        manager.replaceRecipes(recipes.values());
        // Create remembers which recipes a mixer can do, and may have looked already
        RecipeFinder.LISTENER.onResourceManagerReload(null);
        RecipeTrieFinder.LISTENER.onResourceManagerReload(null);

        CreateCraftTacz.LOGGER.info("Added {} Create recipes for TaCZ items. {} items have a standard cost because the gun pack "
                + "has no recipe, and {} have a recipe from the config", recipes.size() - others,
                count(craftables, Craftable.Origin.STANDARD_COST), count(craftables, Craftable.Origin.CONFIG));
    }

    private static long count(List<Craftable> craftables, Craftable.Origin origin) {
        return craftables.stream().filter(craftable -> craftable.origin() == origin).count();
    }

    private static Recipe<?> createRecipe(ResourceLocation id, Craftable craftable, Cost cost) {
        List<SizedIngredient> ingredients = cost.parts().stream().map(Part::sizedIngredient).toList();
        ItemStack result = craftable.result().copyWithCount(cost.makes());
        return craftable.entry().kind().isMixed() ? AmmoMixingRecipe.create(id, ingredients, result)
                : new GunsmithAssemblyRecipe(ingredients, result);
    }
}
