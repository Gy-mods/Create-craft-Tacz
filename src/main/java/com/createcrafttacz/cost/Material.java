package com.createcrafttacz.cost;

import com.createcrafttacz.tacz.InGameNames;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;

import java.util.Arrays;
import java.util.List;

/**
 * One thing a recipe can ask for: an item, an item tag, or a gun, attachment or ammo.
 *
 * @param name what the config files call it, for example {@code iron_ingot} or {@code ammo/tacz:9mm}
 */
public record Material(String name, Ingredient ingredient) {
    /** Whether this is something from TaCZ or a gun pack. */
    public boolean isTacz() {
        return MaterialNames.isTaczName(name);
    }

    /** What the player sees in the game, for example "Iron Ingot" or "Oak Log and 57 others". */
    public String displayName(InGameNames names) {
        ItemStack[] items = ingredient.getItems();
        if (name.startsWith("#")) {
            List<String> all = Arrays.stream(items).map(names::of).distinct().toList();
            return all.size() <= 3 ? String.join(" or ", all) : all.getFirst() + " and " + (all.size() - 1) + " others";
        }
        // The name iron_ingot can stand for the tag c:ingots/iron, which may contain more than one
        return names.of(Arrays.stream(items).filter(item -> MaterialNames.shortId(item.getItem()).equals(name))
                .findFirst().orElse(items[0]));
    }

    /** The name decides. Some recipes ask for the item iron_ingot and others for the tag, but it is the same material. */
    @Override
    public boolean equals(Object other) {
        return other instanceof Material material && material.name.equals(name);
    }

    @Override
    public int hashCode() {
        return name.hashCode();
    }

    @Override
    public String toString() {
        return name;
    }
}
