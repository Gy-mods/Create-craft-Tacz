package com.createcrafttacz.mixin;

import com.createcrafttacz.assembly.DeployerAssembly;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.BeltDeployerCallbacks;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import net.minecraft.world.item.crafting.Recipe;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Create's deployer recipes use up one item per hit and replace the item below. Ours do neither. */
@Mixin(BeltDeployerCallbacks.class)
abstract class BeltDeployerCallbacksMixin {
    @Inject(method = "activate", at = @At("HEAD"), cancellable = true)
    private static void createCraftTacz$pressOntoGunsmithFilter(TransportedItemStack transported,
                                                                TransportedItemStackHandlerBehaviour handler,
                                                                DeployerBlockEntity deployer, Recipe<?> recipe,
                                                                CallbackInfo info) {
        if (recipe instanceof GunsmithAssemblyRecipe assembly) {
            DeployerAssembly.press(transported, handler, deployer, assembly);
            info.cancel();
        }
    }
}
