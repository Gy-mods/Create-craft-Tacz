package com.createcrafttacz.compat.jei;

import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.simibubi.create.compat.jei.category.CreateRecipeCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedDeployer;
import com.simibubi.create.foundation.gui.AllGuiTextures;
import com.simibubi.create.foundation.utility.CreateLang;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;

import java.util.List;

/** A deployer over a depot, with all ingredients on the left and the Gunsmith Filter next to the depot. */
class GunsmithAssemblyCategory extends CreateRecipeCategory<GunsmithAssemblyRecipe> {
    private static final int INGREDIENT_COLUMNS = 3;

    private final AnimatedDeployer deployer = new AnimatedDeployer();

    GunsmithAssemblyCategory(Info<GunsmithAssemblyRecipe> info) {
        super(info);
    }

    @Override
    protected void setRecipe(IRecipeLayoutBuilder builder, GunsmithAssemblyRecipe recipe, IFocusGroup focuses) {
        // The page has room for three rows with gaps, or four without. No recipe from the config can have more.
        int rows = Mth.positiveCeilDiv(recipe.ingredients().size(), INGREDIENT_COLUMNS);
        int rowHeight = rows > 3 ? 18 : 19;
        int bottom = rows > 3 ? 55 : 51;
        for (int i = 0; i < recipe.ingredients().size(); i++) {
            builder.addSlot(RecipeIngredientRole.INPUT, 4 + i % INGREDIENT_COLUMNS * 19, bottom - i / INGREDIENT_COLUMNS * rowHeight)
                    .setBackground(getRenderedSlot(), -1, -1)
                    .addItemStacks(List.of(recipe.ingredients().get(i).getItems()));
        }
        builder.addSlot(RecipeIngredientRole.CATALYST, 119, 51)
                .setBackground(getRenderedSlot(), -1, -1)
                .addItemStack(JeiIntegration.filterFor(recipe.result()))
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(
                        CreateLang.translateDirect("recipe.deploying.not_consumed").withStyle(ChatFormatting.GOLD)));
        builder.addSlot(RecipeIngredientRole.OUTPUT, 152, 51)
                .setBackground(getRenderedSlot(), -1, -1)
                .addItemStack(recipe.result());
    }

    @Override
    protected void draw(GunsmithAssemblyRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        AllGuiTextures.JEI_SHADOW.render(graphics, 63, 57);
        AllGuiTextures.JEI_DOWN_ARROW.render(graphics, 146, 29);
        deployer.draw(graphics, 76, 22);
    }
}
