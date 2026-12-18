package com.createcrafttacz.mixin;

import com.createcrafttacz.assembly.DeployerAssembly;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerItemHandler;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

/** Limits what funnels, hoppers and arms can put into a deployer that works on a Gunsmith Filter. */
@Mixin(DeployerItemHandler.class)
abstract class DeployerItemHandlerMixin {
    @Shadow
    private DeployerBlockEntity be;

    @WrapMethod(method = "insertItem")
    private ItemStack createCraftTacz$onlyTakeMissingParts(int slot, ItemStack stack, boolean simulate,
                                                           Operation<ItemStack> original) {
        int accepted = DeployerAssembly.acceptedAmount(be, stack);
        if (accepted == stack.getCount()) {
            return original.call(slot, stack, simulate);
        }
        if (accepted == 0) {
            return stack;
        }
        ItemStack rejected = original.call(slot, stack.copyWithCount(accepted), simulate);
        return stack.copyWithCount(stack.getCount() - accepted + rejected.getCount());
    }
}
