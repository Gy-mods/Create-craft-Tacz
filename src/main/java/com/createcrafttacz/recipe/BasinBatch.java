package com.createcrafttacz.recipe;

import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.ArrayList;
import java.util.List;

/**
 * An ammo recipe cut down to a size that fits a basin. A basin holds one stack of every item, but gunsmith table recipes
 * go higher than that: 110 copper ingots for .50 BMG, or 100 finished rounds of .22 WMR.
 */
public record BasinBatch(List<SizedIngredient> ingredients, int resultCount) {
    private static final int BASIN_SLOT_LIMIT = 64;

    /**
     * Uses the recipe as it is when it fits. Otherwise it is divided evenly, or, when the numbers do not allow that, with
     * the ingredients rounded up and the ammo rounded down.
     */
    public static BasinBatch fit(List<SizedIngredient> ingredients, int resultCount, int resultStackSize) {
        int resultLimit = Math.min(resultStackSize, BASIN_SLOT_LIMIT);
        int common = resultCount;
        for (SizedIngredient ingredient : ingredients) {
            common = gcd(common, ingredient.count());
        }
        for (int divisor = 1; divisor <= common; divisor++) {
            if (common % divisor == 0 && fits(ingredients, resultCount, resultLimit, divisor)) {
                return divide(ingredients, resultCount, resultLimit, divisor);
            }
        }
        for (int divisor = 2; divisor <= resultCount; divisor++) {
            if (fits(ingredients, resultCount, resultLimit, divisor)) {
                return divide(ingredients, resultCount, resultLimit, divisor);
            }
        }
        return divide(ingredients, resultCount, resultLimit, 1);
    }

    private static boolean fits(List<SizedIngredient> ingredients, int resultCount, int resultLimit, int divisor) {
        return resultCount / divisor <= resultLimit && ingredients.stream()
                .allMatch(ingredient -> Mth.positiveCeilDiv(ingredient.count(), divisor) <= slotLimit(ingredient));
    }

    private static BasinBatch divide(List<SizedIngredient> ingredients, int resultCount, int resultLimit, int divisor) {
        List<SizedIngredient> smaller = new ArrayList<>(ingredients.size());
        for (SizedIngredient ingredient : ingredients) {
            int count = Math.min(Mth.positiveCeilDiv(ingredient.count(), divisor), slotLimit(ingredient));
            smaller.add(new SizedIngredient(ingredient.ingredient(), count));
        }
        return new BasinBatch(List.copyOf(smaller), Math.min(resultCount / divisor, resultLimit));
    }

    private static int slotLimit(SizedIngredient ingredient) {
        int largest = 1;
        for (ItemStack stack : ingredient.ingredient().getItems()) {
            largest = Math.max(largest, stack.getMaxStackSize());
        }
        return Math.min(largest, BASIN_SLOT_LIMIT);
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
