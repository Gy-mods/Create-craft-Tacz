package com.createcrafttacz.compat.jei;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.Registration;
import com.createcrafttacz.client.GunsmithFilterScreen;
import com.createcrafttacz.filter.GunsmithSelection;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IClickableIngredientFactory;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.runtime.IClickableIngredient;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Optional;

/** Shows the generated recipes in JEI. JEI finds this class by its annotation, so nothing happens without JEI. */
@JeiPlugin
public class JeiIntegration implements IModPlugin {
    /** From Create: Dreams & Desires, which may not be installed */
    private static final ResourceLocation GOLDEN_MIXER = ResourceLocation.fromNamespaceAndPath("dndesires", "gold_mixer");

    private List<CreateRecipeCategory<?>> categories = List.of();

    @Override
    public ResourceLocation getPluginUid() {
        return CreateCraftTacz.id("jei");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        categories = List.of(
                new CreateRecipeCategory.Builder<BasinRecipe>(BasinRecipe.class)
                        .addTypedRecipes(Registration.AMMO_MIXING)
                        .catalyst(Registration.GUNSMITH_FILTER::get)
                        .catalyst(AllBlocks.MECHANICAL_MIXER::get)
                        .catalyst(AllBlocks.BASIN::get)
                        .catalyst(AllBlocks.BLAZE_BURNER::get)
                        .doubleItemIcon(AllBlocks.MECHANICAL_MIXER, Registration.GUNSMITH_FILTER)
                        .emptyBackground(177, 103)
                        .build(CreateCraftTacz.id("ammo_mixing"), AmmoMixingCategory::new),
                new CreateRecipeCategory.Builder<GunsmithAssemblyRecipe>(GunsmithAssemblyRecipe.class)
                        .addTypedRecipes(Registration.GUNSMITH_ASSEMBLY)
                        .catalyst(Registration.GUNSMITH_FILTER::get)
                        .catalyst(AllBlocks.DEPLOYER::get)
                        .catalyst(AllBlocks.DEPOT::get)
                        .doubleItemIcon(AllBlocks.DEPLOYER, Registration.GUNSMITH_FILTER)
                        .emptyBackground(177, 74)
                        .build(CreateCraftTacz.id("gunsmith_assembly"), GunsmithAssemblyCategory::new));
        registration.addRecipeCategories(categories.toArray(CreateRecipeCategory[]::new));
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        categories.forEach(category -> category.registerRecipes(registration));
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        categories.forEach(category -> category.registerCatalysts(registration));
        BuiltInRegistries.ITEM.getOptional(GOLDEN_MIXER)
                .ifPresent(mixer -> registration.addRecipeCatalyst(mixer, categories.getFirst().getRecipeType()));
    }

    /** Pressing R or U over an item in the Gunsmith Filter screen looks it up. */
    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(GunsmithFilterScreen.class, new IGuiContainerHandler<>() {
            @Override
            public Optional<? extends IClickableIngredient<?>> getClickableIngredientUnderMouse(
                    IClickableIngredientFactory factory, GunsmithFilterScreen screen, double mouseX, double mouseY) {
                ItemStack item = screen.itemAt(mouseX, mouseY);
                return item.isEmpty() ? Optional.empty()
                        : factory.createBuilder(item).buildWithArea(screen.slotAreaAt(mouseX, mouseY));
            }
        });
    }

    /** A Gunsmith Filter with the settings this recipe needs. */
    static ItemStack filterFor(ItemStack result) {
        ItemStack filter = new ItemStack(Registration.GUNSMITH_FILTER.get());
        TaczEntry entry = TaczEntry.of(result);
        if (entry != null) {
            filter.set(Registration.SELECTION, GunsmithSelection.of(List.of(entry)));
        }
        return filter;
    }
}
