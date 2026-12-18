package com.createcrafttacz.recipe;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.tacz.TaczCatalog;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.foundation.recipe.RecipeFinder;
import com.simibubi.create.foundation.recipe.trie.RecipeTrieFinder;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import com.tacz.guns.init.ModRecipe;
import net.minecraft.core.HolderLookup;
import net.minecraft.resources.RegistryOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.TagsUpdatedEvent;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Gives every TaCZ item a Create recipe each time the data packs load. The ingredients come from, in this order:
 * <ol>
 * <li>the gunsmith table recipes TaCZ has loaded,</li>
 * <li>recipe files of 1.20.1 gun packs, which Minecraft 1.21.1 ignores,</li>
 * <li>a standard cost for the type of weapon, if the gun pack has no recipe for an item.</li>
 * </ol>
 */
@EventBusSubscriber(modid = CreateCraftTacz.MOD_ID)
public final class RecipeGenerator {
    /** @param old whether this comes from a 1.20.1 file instead of a recipe the game has loaded */
    private record Source(ResourceLocation id, List<SizedIngredient> ingredients, ItemStack result, boolean old) {
    }

    @Nullable
    private static RecipeManager recipeManager;
    @Nullable
    private static GunPackRecipeFiles oldFiles;

    private RecipeGenerator() {
    }

    @SubscribeEvent
    public static void onDataPacksLoad(AddReloadListenerEvent event) {
        recipeManager = event.getServerResources().getRecipeManager();
        oldFiles = new GunPackRecipeFiles();
        event.addListener(oldFiles);
    }

    /** Tags and gun packs are complete at this point. TaCZ finishes its own recipes in the same event, before us. */
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void onDataPacksLoaded(TagsUpdatedEvent event) {
        if (event.getUpdateCause() == TagsUpdatedEvent.UpdateCause.SERVER_DATA_LOAD && recipeManager != null) {
            addRecipes(recipeManager, oldFiles.files(), event.getRegistryAccess());
            recipeManager = null;
            oldFiles = null;
        }
    }

    private static void addRecipes(RecipeManager manager, Map<ResourceLocation, JsonObject> oldFiles,
                                   HolderLookup.Provider registries) {
        Map<TaczEntry, List<Source>> sources = Stream
                .concat(loadedSources(manager), oldSources(oldFiles, registries))
                .filter(source -> TaczEntry.of(source.result) != null)
                .collect(Collectors.groupingBy(source -> TaczEntry.of(source.result), HashMap::new, Collectors.toList()));
        FallbackRecipes fallbacks = new FallbackRecipes();
        Set<ResourceLocation> taken = manager.getRecipeIds().collect(Collectors.toSet());
        List<RecipeHolder<?>> recipes = new ArrayList<>(manager.getRecipes());
        List<TaczEntry> withoutRecipe = new ArrayList<>();

        for (TaczEntry entry : TaczCatalog.entries()) {
            List<Source> usable = sources.getOrDefault(entry, List.of()).stream()
                    .filter(source -> isUsable(source, entry))
                    .sorted(bestFirst(entry))
                    .toList();
            if (usable.isEmpty()) {
                FallbackRecipes.Cost cost = fallbacks.costOf(entry);
                ItemStack result = entry.createStack(registries).copyWithCount(cost.resultCount());
                usable = List.of(new Source(entry.id(), cost.ingredients(), result, false));
                withoutRecipe.add(entry);
            }
            if (entry.kind() == TaczKind.AMMO) {
                recipes.addAll(ammoRecipes(entry, usable, taken, registries));
            } else if (!taken.contains(GunsmithAssemblyRecipe.idFor(entry))) {
                Source best = usable.getFirst();
                recipes.add(new RecipeHolder<>(GunsmithAssemblyRecipe.idFor(entry),
                        new GunsmithAssemblyRecipe(best.ingredients, best.result)));
            }
        }

        CreateCraftTacz.LOGGER.info("Added {} Create recipes for TaCZ items, {} of them with a standard cost because the "
                + "gun pack has no recipe", recipes.size() - taken.size(), withoutRecipe.size());
        CreateCraftTacz.LOGGER.debug("Items with a standard cost: {}", withoutRecipe);
        manager.replaceRecipes(recipes);
        // Create remembers which recipes a mixer can do, and may have looked already
        RecipeFinder.LISTENER.onResourceManagerReload(null);
        RecipeTrieFinder.LISTENER.onResourceManagerReload(null);
    }

    /** Ammo can have several recipes, for example one with gunpowder and a cheaper one with a pack's special powder. */
    private static List<RecipeHolder<?>> ammoRecipes(TaczEntry ammo, List<Source> sources, Set<ResourceLocation> taken,
                                                     HolderLookup.Provider registries) {
        ResourceLocation id = AmmoMixingRecipe.idFor(ammo);
        if (taken.contains(id)) {
            return List.of();
        }
        ItemStack result = ammo.createStack(registries);
        Set<List<SizedIngredient>> seen = new HashSet<>();
        List<RecipeHolder<?>> recipes = new ArrayList<>();
        for (Source source : sources) {
            BasinBatch batch = BasinBatch.fit(source.ingredients, source.result.getCount(), result.getMaxStackSize());
            if (seen.add(batch.ingredients())) {
                ResourceLocation recipeId = recipes.isEmpty() ? id : id.withSuffix("_" + (recipes.size() + 1));
                recipes.add(new RecipeHolder<>(recipeId, AmmoMixingRecipe.create(recipeId, batch.ingredients(),
                        result.copyWithCount(batch.resultCount()))));
            }
        }
        return recipes;
    }

    private static Stream<Source> loadedSources(RecipeManager manager) {
        return manager.getAllRecipesFor(ModRecipe.GUN_SMITH_TABLE_CRAFTING.get()).stream()
                .map(holder -> source(holder.id(), holder.value(), false));
    }

    private static Stream<Source> oldSources(Map<ResourceLocation, JsonObject> files, HolderLookup.Provider registries) {
        RegistryOps<JsonElement> ops = registries.createSerializationContext(JsonOps.INSTANCE);
        return files.entrySet().stream().mapMulti((file, sources) -> {
            try {
                JsonObject converted = OldRecipeConverter.toGunsmithRecipe(file.getValue());
                if (converted != null) {
                    GunSmithTableRecipe recipe = GunSmithTableRecipe.CODEC.codec().parse(ops, converted)
                            .getOrThrow(JsonParseException::new);
                    recipe.init(registries);
                    sources.accept(source(file.getKey(), recipe, true));
                }
            } catch (RuntimeException e) {
                // Whatever is wrong with a gun pack, it must not keep the world from loading
                CreateCraftTacz.LOGGER.warn("Cannot use gun pack recipe {}: {}", file.getKey(), e.getMessage());
            }
        });
    }

    private static Source source(ResourceLocation id, GunSmithTableRecipe recipe, boolean old) {
        List<SizedIngredient> ingredients = new ArrayList<>();
        for (GunSmithTableIngredient input : recipe.getInputs()) {
            ingredients.add(new SizedIngredient(input.getIngredient(), Math.max(1, input.getCount())));
        }
        return new Source(id, ingredients, recipe.getOutput(), old);
    }

    /**
     * Leaves out recipes that cost nothing, recipes with an ingredient that does not exist in this game, and the ones
     * that only repaint an item, which need the finished item itself.
     */
    private static boolean isUsable(Source source, TaczEntry entry) {
        return !source.ingredients.isEmpty() && source.ingredients.stream().allMatch(ingredient ->
                !ingredient.ingredient().hasNoItems()
                        && Stream.of(ingredient.ingredient().getItems()).noneMatch(item -> entry.equals(TaczEntry.of(item))));
    }

    /**
     * Prefers recipes the game has loaded, so that a data pack can replace those of an old gun pack. After that the
     * recipes of the item's own gun pack, and there the file that is named like the item.
     */
    private static Comparator<Source> bestFirst(TaczEntry entry) {
        return Comparator
                .comparing(Source::old)
                .thenComparing(source -> !source.id.getNamespace().equals(entry.id().getNamespace()))
                .thenComparing(source -> !("/" + source.id.getPath()).endsWith("/" + entry.id().getPath()))
                .thenComparing(Source::id);
    }
}
