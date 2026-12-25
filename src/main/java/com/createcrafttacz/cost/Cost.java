package com.createcrafttacz.cost;

import net.minecraft.world.item.crafting.Ingredient;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** What goes into a recipe, and how many items come out. */
public record Cost(List<Part> parts, int makes) {
    /**
     * Adds up parts that accept the same materials. If two parts want the same item, the one that accepts fewer items
     * goes first: machines fill the parts in this order, so when a recipe needs brass as well as "gold or brass", the
     * second one must not take the brass away from the first.
     */
    public static Cost of(List<Part> parts, int makes) {
        Map<Set<Material>, Part> merged = new LinkedHashMap<>();
        for (Part part : parts) {
            merged.merge(Set.copyOf(part.materials()), part, (first, second) -> first.withCount(first.count() + second.count()));
        }
        List<Part> result = new ArrayList<>(merged.values());
        if (wantSameItem(result)) {
            result.sort(Comparator.comparingInt(part -> part.ingredient().getItems().length));
        }
        return new Cost(List.copyOf(result), makes);
    }

    private static boolean wantSameItem(List<Part> parts) {
        List<Ingredient> ingredients = parts.stream().map(Part::ingredient)
                .sorted(Comparator.comparingInt(ingredient -> ingredient.getItems().length)).toList();
        for (int i = 0; i < ingredients.size(); i++) {
            for (Ingredient larger : ingredients.subList(i + 1, ingredients.size())) {
                if (Arrays.stream(ingredients.get(i).getItems()).anyMatch(larger)) {
                    return true;
                }
            }
        }
        return false;
    }
}
