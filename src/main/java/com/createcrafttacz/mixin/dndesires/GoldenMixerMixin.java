package com.createcrafttacz.mixin.dndesires;

import com.createcrafttacz.recipe.AmmoMixingRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Adds the ammo recipes to the ones a Golden Mixer can do. It belongs to Create: Dreams & Desires. If a new version of that
 * mod changes the mixer, then only this stops working.
 */
@Pseudo
@Mixin(targets = "dev.lopyluna.dndesires.content.blocks.kinetics.golden_mixer.GoldenMixerBE")
abstract class GoldenMixerMixin {
    @Inject(method = "matchStaticFilters", at = @At("HEAD"), cancellable = true)
    private void createCraftTacz$includeAmmoMixing(RecipeHolder<? extends Recipe<?>> recipe,
                                                   CallbackInfoReturnable<Boolean> result) {
        if (recipe.value() instanceof AmmoMixingRecipe) {
            result.setReturnValue(true);
        }
    }
}
