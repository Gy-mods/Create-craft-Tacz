package com.createcrafttacz.assembly;

import com.createcrafttacz.Registration;
import com.createcrafttacz.filter.GunsmithFilterItem;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.createcrafttacz.tacz.TaczEntry;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentUtils;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** The rules for building a gun or attachment on top of a Gunsmith Filter, independent of the machine that does it. */
public final class GunsmithAssembly {
    /**
     * The outcome of pressing some items onto a filter.
     *
     * @param filter the filter afterwards, with its settings untouched
     * @param used   how many of the items went into it
     * @param result the finished gun or attachment, or empty while parts are missing
     */
    public record Step(ItemStack filter, int used, ItemStack result) {
    }

    private GunsmithAssembly() {
    }

    /** The recipe of the one gun or attachment this filter is set to, or null when the filter cannot build anything. */
    @Nullable
    public static RecipeHolder<GunsmithAssemblyRecipe> recipeFor(Level level, ItemStack filter) {
        TaczEntry blueprint = GunsmithFilterItem.blueprint(filter);
        if (blueprint == null) {
            return null;
        }
        RecipeHolder<?> holder = level.getRecipeManager().byKey(GunsmithAssemblyRecipe.idFor(blueprint)).orElse(null);
        return holder != null && holder.value() instanceof GunsmithAssemblyRecipe recipe
                ? new RecipeHolder<>(holder.id(), recipe) : null;
    }

    /** How many items like {@code offered} the filter still needs. */
    public static int missing(GunsmithAssemblyRecipe recipe, ItemStack filter, ItemStack offered) {
        AssemblyProgress progress = progress(filter);
        int missing = 0;
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            SizedIngredient ingredient = recipe.ingredients().get(i);
            if (ingredient.ingredient().test(offered)) {
                missing += Math.max(0, ingredient.count() - progress.added(i));
            }
        }
        return missing;
    }

    /** Puts as many of the offered items into the filter as it needs. Neither of the two stacks is changed. */
    public static Step press(GunsmithAssemblyRecipe recipe, ItemStack filter, ItemStack offered) {
        AssemblyProgress progress = progress(filter);
        int used = 0;
        boolean complete = true;
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            SizedIngredient ingredient = recipe.ingredients().get(i);
            int missing = Math.max(0, ingredient.count() - progress.added(i));
            int added = ingredient.ingredient().test(offered) ? Math.min(missing, offered.getCount() - used) : 0;
            if (added > 0) {
                progress = progress.with(i, offered, added);
                used += added;
            }
            complete &= added == missing;
        }
        ItemStack updated = filter.copy();
        if (complete) {
            updated.remove(Registration.ASSEMBLY_PROGRESS);
            return new Step(updated, used, recipe.result().copy());
        }
        updated.set(Registration.ASSEMBLY_PROGRESS, progress);
        return new Step(updated, used, ItemStack.EMPTY);
    }

    /** One line for every ingredient of the filter's blueprint. Empty when the filter cannot build anything. */
    public static List<Component> describeParts(Level level, ItemStack filter) {
        RecipeHolder<GunsmithAssemblyRecipe> recipe = recipeFor(level, filter);
        if (recipe == null) {
            return List.of();
        }
        AssemblyProgress progress = progress(filter);
        List<Component> lines = new ArrayList<>();
        for (int i = 0; i < recipe.value().ingredients().size(); i++) {
            SizedIngredient ingredient = recipe.value().ingredients().get(i);
            int added = progress.added(i);
            String amount = progress.parts().isEmpty() ? ingredient.count() + "x " : added + "/" + ingredient.count() + " ";
            lines.add(Component.literal("  " + amount).append(nameOf(ingredient.ingredient()))
                    .withStyle(added >= ingredient.count() ? ChatFormatting.GREEN : ChatFormatting.GRAY));
        }
        return lines;
    }

    /** A few alternatives are listed. More of them, like the items of a tag, are shown one after the other. */
    private static Component nameOf(Ingredient ingredient) {
        List<Component> names = Arrays.stream(ingredient.getItems()).map(ItemStack::getHoverName).distinct().toList();
        return names.size() <= 3 ? ComponentUtils.formatList(names, Component.literal(" / "))
                : names.get((int) (Util.getMillis() / 1000 % names.size()));
    }

    private static AssemblyProgress progress(ItemStack filter) {
        return filter.getOrDefault(Registration.ASSEMBLY_PROGRESS, AssemblyProgress.EMPTY);
    }
}
