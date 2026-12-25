package com.createcrafttacz.cost;

import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.CompoundIngredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.Arrays;
import java.util.List;

/** One ingredient of a recipe: a number of items, each of which can be any of the materials. */
public record Part(int count, List<Material> materials) {
    public Part withCount(int count) {
        return new Part(count, materials);
    }

    public Ingredient ingredient() {
        return CompoundIngredient.of(materials.stream().map(Material::ingredient).toArray(Ingredient[]::new));
    }

    public SizedIngredient sizedIngredient() {
        return new SizedIngredient(ingredient(), count);
    }

    /** How many fit into one slot, whichever of the materials somebody uses. */
    public int stackSize() {
        return materials.stream()
                .mapToInt(material -> Arrays.stream(material.ingredient().getItems()).mapToInt(ItemStack::getMaxStackSize).max().orElse(1))
                .min().orElse(1);
    }
}
