package com.createcrafttacz.recipe;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.Registration;
import com.createcrafttacz.tacz.TaczEntry;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeInput;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.List;

/**
 * Builds one gun or attachment: deployers press all the ingredients, in any order, onto a Gunsmith Filter that has only
 * this gun or attachment enabled.
 */
public record GunsmithAssemblyRecipe(List<SizedIngredient> ingredients, ItemStack result) implements Recipe<RecipeInput> {
    public static final MapCodec<GunsmithAssemblyRecipe> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            SizedIngredient.NESTED_CODEC.listOf(1, 64).fieldOf("ingredients").forGetter(GunsmithAssemblyRecipe::ingredients),
            ItemStack.STRICT_CODEC.fieldOf("result").forGetter(GunsmithAssemblyRecipe::result)
    ).apply(instance, GunsmithAssemblyRecipe::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GunsmithAssemblyRecipe> STREAM_CODEC = StreamCodec.composite(
            SizedIngredient.STREAM_CODEC.apply(ByteBufCodecs.list()), GunsmithAssemblyRecipe::ingredients,
            ItemStack.STREAM_CODEC, GunsmithAssemblyRecipe::result,
            GunsmithAssemblyRecipe::new);

    /** A data pack recipe saved under this id replaces the generated one. */
    public static ResourceLocation idFor(TaczEntry entry) {
        return CreateCraftTacz.id("gunsmith_assembly/" + entry.kind().getSerializedName()
                + "/" + entry.id().getNamespace() + "/" + entry.id().getPath());
    }

    /** Deployers look the recipe up through the filter, never by its inputs. */
    @Override
    public boolean matches(RecipeInput input, Level level) {
        return false;
    }

    @Override
    public ItemStack assemble(RecipeInput input, HolderLookup.Provider registries) {
        return result.copy();
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return true;
    }

    @Override
    public ItemStack getResultItem(HolderLookup.Provider registries) {
        return result;
    }

    @Override
    public NonNullList<Ingredient> getIngredients() {
        NonNullList<Ingredient> plain = NonNullList.create();
        ingredients.forEach(ingredient -> plain.add(ingredient.ingredient()));
        return plain;
    }

    /** Keeps the recipe out of the vanilla recipe book. */
    @Override
    public boolean isSpecial() {
        return true;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return Registration.GUNSMITH_ASSEMBLY_SERIALIZER.get();
    }

    @Override
    public RecipeType<?> getType() {
        return Registration.GUNSMITH_ASSEMBLY.get();
    }

    public static final class Serializer implements RecipeSerializer<GunsmithAssemblyRecipe> {
        @Override
        public MapCodec<GunsmithAssemblyRecipe> codec() {
            return CODEC;
        }

        @Override
        public StreamCodec<RegistryFriendlyByteBuf, GunsmithAssemblyRecipe> streamCodec() {
            return STREAM_CODEC;
        }
    }
}
