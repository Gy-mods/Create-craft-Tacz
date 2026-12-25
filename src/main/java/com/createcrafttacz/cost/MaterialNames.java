package com.createcrafttacz.cost;

import com.createcrafttacz.tacz.TaczCatalog;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.google.gson.JsonPrimitive;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.IntersectionIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.apache.commons.lang3.StringUtils;

import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Gives the ingredients of recipes short names for the config files, and finds the ingredient that a name stands for:
 * <ul>
 * <li>{@code iron_ingot} or {@code create:brass_ingot} for an item. Tags with a single vanilla item in them, like
 * {@code c:ingots/iron}, are called like that item.</li>
 * <li>{@code #minecraft:logs} for any other tag</li>
 * <li>{@code ammo/tacz:9mm} for something from TaCZ or a gun pack</li>
 * </ul>
 */
public final class MaterialNames {
    private static final int LARGEST_TYPO = 3;

    private final HolderLookup.Provider registries;
    /** Everything the recipes use */
    private final Map<String, Material> known = new HashMap<>();

    public MaterialNames(HolderLookup.Provider registries) {
        this.registries = registries;
    }

    // ------------------------------------------------------------------------------------------------- ingredient to name

    public Cost cost(List<SizedIngredient> ingredients, int makes) {
        return Cost.of(ingredients.stream()
                .map(ingredient -> new Part(ingredient.count(), materials(ingredient.ingredient()))).toList(), makes);
    }

    /** That is one material, except for ingredients like "iron or gold". */
    private List<Material> materials(Ingredient ingredient) {
        Stream<Ingredient> choices = Stream.of(ingredient);
        if (ingredient.getCustomIngredient() instanceof CompoundIngredient compound) {
            choices = compound.children().stream();
        } else if (!ingredient.isCustom() && ingredient.getValues().length > 1) {
            choices = Arrays.stream(ingredient.getValues()).map(value -> Ingredient.fromValues(Stream.of(value)));
        } else {
            Material material = new Material(nameOf(ingredient), ingredient);
            known.merge(material.name(), material, MaterialNames::moreItems);
            return List.of(material);
        }
        return choices.filter(choice -> !choice.hasNoItems()).flatMap(choice -> materials(choice).stream()).distinct().toList();
    }

    /** When recipes ask for the same material as an item and as a tag, the config files mean the tag. */
    private static Material moreItems(Material first, Material second) {
        return second.ingredient().getItems().length > first.ingredient().getItems().length ? second : first;
    }

    private String nameOf(Ingredient ingredient) {
        ItemStack[] items = ingredient.getItems();
        TaczEntry entry = TaczEntry.of(items[0]);
        if (entry != null && Arrays.stream(items).allMatch(item -> entry.equals(TaczEntry.of(item)))) {
            return entry.toString();
        }
        if (ingredient.isSimple()) {
            List<String> vanilla = Arrays.stream(items).map(item -> shortId(item.getItem())).filter(id -> !id.contains(":")).toList();
            if (vanilla.size() == 1) {
                return vanilla.getFirst();
            }
            if (!ingredient.isCustom()) {
                return ingredient.getValues()[0] instanceof Ingredient.TagValue tag
                        ? "#" + tag.tag().location() : shortId(items[0].getItem());
            }
            if (ingredient.getCustomIngredient() instanceof IntersectionIngredient all) {
                return all.children().stream().map(this::nameOf).collect(Collectors.joining("&"));
            }
        }
        // Something unusual, for example an item with certain data. The number keeps different ones apart.
        String json = Ingredient.CODEC.encodeStart(registries.createSerializationContext(JsonOps.INSTANCE), ingredient)
                .result().map(Object::toString).orElse("");
        return shortId(items[0].getItem()) + "~" + Integer.toHexString(json.hashCode());
    }

    /** {@code iron_ingot} for vanilla items, {@code create:brass_ingot} for the others. */
    static String shortId(Item item) {
        return withoutMinecraft(BuiltInRegistries.ITEM.getKey(item).toString());
    }

    private static String withoutMinecraft(String name) {
        return name.startsWith("minecraft:") ? name.substring("minecraft:".length()) : name;
    }

    // ------------------------------------------------------------------------------------------------- name to ingredient

    /** People write minecraft:iron_ingot or Iron_Ingot for iron_ingot. */
    public static String normalize(String written) {
        return withoutMinecraft(written.toLowerCase(Locale.ROOT));
    }

    /** Looks up what somebody wrote in a config file. If there is no such thing, the error explains that to the player. */
    public DataResult<Material> find(String written) {
        String name = normalize(written);
        Material material = known.get(name);
        if (material != null) {
            return DataResult.success(material);
        }
        if (name.startsWith("#")) {
            ResourceLocation id = ResourceLocation.tryParse(name.substring(1));
            Ingredient tag = id == null ? Ingredient.EMPTY : Ingredient.of(TagKey.create(Registries.ITEM, id));
            if (tag.hasNoItems()) {
                return DataResult.error(() -> "There is no item with the tag " + name + ".");
            }
            String tagName = nameOf(tag); // #c:ingots/iron is iron_ingot
            return DataResult.success(known.getOrDefault(tagName, new Material(tagName, tag)));
        }
        if (isTaczName(name)) {
            TaczEntry entry = TaczEntry.CODEC.parse(JsonOps.INSTANCE, new JsonPrimitive(name)).result().orElse(null);
            return entry == null || !entry.exists()
                    ? notFound(name, "No gun pack has " + name + ".", TaczCatalog.entries().stream().map(TaczEntry::toString))
                    : DataResult.success(new Material(name, entry.ingredient()));
        }
        ResourceLocation id = ResourceLocation.tryParse(name);
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) {
            String problem = isFromMissingMod(name) ? "There is no mod " + id.getNamespace() + " for " + name + "." : "There is no item " + name + ".";
            return notFound(name, problem, BuiltInRegistries.ITEM.stream().map(MaterialNames::shortId));
        }
        return DataResult.success(new Material(name, Ingredient.of(BuiltInRegistries.ITEM.get(id))));
    }

    /** Whether this may be a correct name that only lacks its mod or gun pack at the moment. */
    public static boolean isFromMissingMod(String name) {
        ResourceLocation id = ResourceLocation.tryParse(name);
        return isTaczName(name) || name.contains("~") || id != null && !ModList.get().isLoaded(id.getNamespace());
    }

    static boolean isTaczName(String name) {
        return Arrays.stream(TaczKind.values()).anyMatch(kind -> name.startsWith(kind.getSerializedName() + "/"));
    }

    /** Adds a suggestion: the same name from another mod or gun pack, or else the most similar one. */
    @SuppressWarnings("deprecation") // The replacement is in a library that Minecraft does not have
    private static <T> DataResult<T> notFound(String name, String problem, Stream<String> existing) {
        Map<String, Integer> similar = existing.collect(Collectors.toMap(candidate -> candidate,
                candidate -> withoutOrigin(candidate).equals(withoutOrigin(name)) ? 0
                        : StringUtils.getLevenshteinDistance(name, candidate, LARGEST_TYPO), (first, second) -> first));
        similar.values().removeIf(distance -> distance < 0);
        String suggestion = similar.entrySet().stream()
                .min(Map.Entry.<String, Integer>comparingByValue().thenComparing(Map.Entry.comparingByKey(Comparator.naturalOrder())))
                .map(closest -> " Did you mean " + closest.getKey() + "?").orElse("");
        return DataResult.error(() -> problem + suggestion);
    }

    /** {@code brass_ingot} for {@code create:brass_ingot}, {@code 9mm} for {@code ammo/tacz:9mm}. */
    private static String withoutOrigin(String name) {
        return name.replaceFirst("^([a-z]+/)?([a-z0-9_.-]+:)?", "");
    }
}
