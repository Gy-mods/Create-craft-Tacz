package com.createcrafttacz.recipe;

import com.createcrafttacz.Registration;
import com.simibubi.create.foundation.recipe.IRecipeTypeInfo;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;

/** Tells Create's processing recipe code which type and serializer {@link AmmoMixingRecipe} uses. */
enum AmmoMixingType implements IRecipeTypeInfo {
    INSTANCE;

    @Override
    public ResourceLocation getId() {
        return Registration.AMMO_MIXING.getId();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T extends RecipeSerializer<?>> T getSerializer() {
        return (T) Registration.AMMO_MIXING_SERIALIZER.get();
    }

    @Override
    @SuppressWarnings("unchecked")
    public <I extends RecipeInput, R extends Recipe<I>> RecipeType<R> getType() {
        return (RecipeType<R>) Registration.AMMO_MIXING.get();
    }
}
