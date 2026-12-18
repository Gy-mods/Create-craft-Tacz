package com.createcrafttacz.recipe;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.content.processing.recipe.HeatCondition;
import com.simibubi.create.content.processing.recipe.ProcessingRecipeParams;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;

/**
 * Makes one type of ammo in a heated mechanical mixer. Many ammo types need the same ingredients, so the basin must hold
 * a Gunsmith Filter that says which one to make (see {@code BasinRecipeMixin}).
 */
public class AmmoMixingRecipe extends BasinRecipe {
    public AmmoMixingRecipe(ProcessingRecipeParams params) {
        super(AmmoMixingType.INSTANCE, params);
    }

    public static AmmoMixingRecipe create(ResourceLocation id, List<SizedIngredient> ingredients, ItemStack ammo) {
        NonNullList<Ingredient> singles = NonNullList.create();
        for (SizedIngredient ingredient : ingredients) {
            for (int i = 0; i < ingredient.count(); i++) {
                singles.add(ingredient.ingredient());
            }
        }
        return new StandardProcessingRecipe.Builder<>(AmmoMixingRecipe::new, id)
                .withItemIngredients(singles)
                .withSingleItemOutput(ammo)
                .requiresHeat(HeatCondition.HEATED)
                .build();
    }

    /** A data pack recipe saved under this id replaces the generated one. */
    public static ResourceLocation idFor(TaczEntry ammo) {
        return CreateCraftTacz.id("ammo_mixing/" + ammo.id().getNamespace() + "/" + ammo.id().getPath());
    }
}
