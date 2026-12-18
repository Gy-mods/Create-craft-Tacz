package com.createcrafttacz.mixin;

import com.createcrafttacz.recipe.AmmoMixingRecipe;
import com.simibubi.create.content.kinetics.mixer.MechanicalMixerBlockEntity;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Adds the ammo recipes to the list a mechanical mixer searches. */
@Mixin(MechanicalMixerBlockEntity.class)
abstract class MechanicalMixerBlockEntityMixin {
    @Inject(method = "matchStaticFilters", at = @At("HEAD"), cancellable = true)
    private void createCraftTacz$includeAmmoMixing(RecipeHolder<? extends Recipe<?>> recipe,
                                                   CallbackInfoReturnable<Boolean> result) {
        if (recipe.value() instanceof AmmoMixingRecipe) {
            result.setReturnValue(true);
        }
    }
}
