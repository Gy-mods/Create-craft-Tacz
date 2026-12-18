package com.createcrafttacz.mixin;

import com.createcrafttacz.filter.GunsmithFilterItem;
import com.createcrafttacz.recipe.AmmoMixingRecipe;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A basin without a filter accepts every recipe. Ammo types share their ingredients, so without this check copper and
 * gunpowder would turn into some random ammo. Which ammo the filter allows is checked by Create itself.
 */
@Mixin(BasinRecipe.class)
abstract class BasinRecipeMixin {
    @Inject(method = "match", at = @At("HEAD"), cancellable = true)
    private static void createCraftTacz$ammoNeedsGunsmithFilter(BasinBlockEntity basin, Recipe<?> recipe,
                                                                CallbackInfoReturnable<Boolean> result) {
        if (recipe instanceof AmmoMixingRecipe && (basin.getFilter() == null
                || !(basin.getFilter().getFilter().getItem() instanceof GunsmithFilterItem))) {
            result.setReturnValue(false);
        }
    }
}
