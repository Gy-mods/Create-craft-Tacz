package com.createcrafttacz.compat.jei;

import com.simibubi.create.compat.jei.category.BasinCategory;
import com.simibubi.create.compat.jei.category.animations.AnimatedBlazeBurner;
import com.simibubi.create.compat.jei.category.animations.AnimatedMixer;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import com.simibubi.create.foundation.utility.CreateLang;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphics;

/** Create's heated mixing page with the Gunsmith Filter added to it. */
class AmmoMixingCategory extends BasinCategory {
    private final AnimatedMixer mixer = new AnimatedMixer();
    private final AnimatedBlazeBurner heater = new AnimatedBlazeBurner();

    AmmoMixingCategory(Info<BasinRecipe> info) {
        super(info, true);
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, BasinRecipe recipe, IFocusGroup focuses) {
        super.setRecipe(builder, recipe, focuses);
        builder.addSlot(RecipeIngredientRole.CATALYST, 153, 81)
                .addItemStack(JeiIntegration.filterFor(recipe.getRollableResults().getFirst().getStack()))
                .addRichTooltipCallback((slot, tooltip) -> tooltip.add(
                        CreateLang.translateDirect("recipe.deploying.not_consumed").withStyle(ChatFormatting.GOLD)));
    }

    @Override
    public void draw(BasinRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        super.draw(recipe, slots, graphics, mouseX, mouseY);
        int center = getBackground().getWidth() / 2 + 3;
        heater.withHeat(recipe.getRequiredHeat().visualizeAsBlazeBurner()).draw(graphics, center, 55);
        mixer.draw(graphics, center, 34);
    }
}
