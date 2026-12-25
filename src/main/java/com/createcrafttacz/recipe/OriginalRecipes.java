package com.createcrafttacz.recipe;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.cost.Cost;
import com.createcrafttacz.cost.Craftable;
import com.createcrafttacz.cost.MaterialNames;
import com.createcrafttacz.tacz.TaczCatalog;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.serialization.JsonOps;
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
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Finds out what every gun, attachment and ammo costs before the config files change it. The costs come from, in this
 * order:
 * <ol>
 * <li>a data pack that has its own recipe for our machines,</li>
 * <li>the gunsmith table recipes TaCZ has loaded,</li>
 * <li>recipe files of 1.20.1 gun packs, which Minecraft 1.21.1 ignores,</li>
 * <li>a standard cost for the type of weapon, if the gun pack has no recipe for an item.</li>
 * </ol>
 */
final class OriginalRecipes {
    /** @param old whether this comes from a 1.20.1 file instead of a recipe the game has loaded */
    private record Source(ResourceLocation id, List<SizedIngredient> ingredients, ItemStack result, boolean old) {
    }

    private final RecipeManager manager;
    private final HolderLookup.Provider registries;
    private final MaterialNames names;
    private final Map<TaczEntry, List<Source>> sources;
    private final FallbackRecipes fallbacks;

    OriginalRecipes(RecipeManager manager, Map<ResourceLocation, JsonObject> oldFiles, HolderLookup.Provider registries,
                    MaterialNames names) {
        this.manager = manager;
        this.registries = registries;
        this.names = names;
        this.fallbacks = new FallbackRecipes(names);
        this.sources = Stream.concat(loadedSources(), oldSources(oldFiles))
                .filter(source -> TaczEntry.of(source.result) != null)
                .collect(Collectors.groupingBy(source -> TaczEntry.of(source.result), HashMap::new, Collectors.toList()));
    }

    List<Craftable> all() {
        return TaczCatalog.entries().stream().map(this::find).toList();
    }

    private Craftable find(TaczEntry entry) {
        Recipe<?> dataPackRecipe = manager.byKey(RecipeGenerator.idFor(entry)).map(RecipeHolder::value).orElse(null);
        if (dataPackRecipe != null) {
            ItemStack result = dataPackRecipe.getResultItem(registries);
            List<Cost> cost = switch (dataPackRecipe) {
                case GunsmithAssemblyRecipe assembly -> List.of(names.cost(assembly.ingredients(), result.getCount()));
                case AmmoMixingRecipe mixing -> List.of(names.cost(mixing.getIngredients().stream()
                        .map(ingredient -> new SizedIngredient(ingredient, 1)).toList(), result.getCount()));
                default -> List.of(); // Some other machine, we have no idea what it needs
            };
            return new Craftable(entry, result, cost, Craftable.Origin.DATA_PACK);
        }
        List<Source> usable = sources.getOrDefault(entry, List.of()).stream()
                .filter(source -> isUsable(source, entry)).sorted(bestFirst(entry)).toList();
        if (usable.isEmpty()) {
            return new Craftable(entry, entry.createStack(registries), List.of(fallbacks.costOf(entry)), Craftable.Origin.STANDARD_COST);
        }
        // A recipe can add attachments or ammo to a gun, but it does not know how high the other items stack
        ItemStack result = entry.kind() == TaczKind.GUN || entry.kind() == TaczKind.ATTACHMENT
                ? usable.getFirst().result : entry.createStack(registries);
        return new Craftable(entry, result, usable.stream().limit(entry.kind().isMixed() ? Long.MAX_VALUE : 1)
                .map(source -> names.cost(source.ingredients, source.result.getCount())).toList(), Craftable.Origin.GUN_PACK);
    }

    private Stream<Source> loadedSources() {
        return manager.getAllRecipesFor(ModRecipe.GUN_SMITH_TABLE_CRAFTING.get()).stream()
                .map(holder -> source(holder.id(), holder.value(), false));
    }

    private Stream<Source> oldSources(Map<ResourceLocation, JsonObject> files) {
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
