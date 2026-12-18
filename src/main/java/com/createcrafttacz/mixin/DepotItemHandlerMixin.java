package com.createcrafttacz.mixin;

import com.createcrafttacz.filter.GunsmithFilterItem;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.content.logistics.depot.DepotItemHandler;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Funnels, hoppers and arms take the finished gun off the depot, but leave the blueprint where it is. */
@Mixin(DepotItemHandler.class)
abstract class DepotItemHandlerMixin {
    @Shadow
    private DepotBehaviour behaviour;

    @Inject(method = "extractItem", at = @At("HEAD"), cancellable = true)
    private void createCraftTacz$keepBlueprint(int slot, int amount, boolean simulate,
                                               CallbackInfoReturnable<ItemStack> result) {
        if (slot == 0 && GunsmithFilterItem.blueprint(behaviour.getHeldItemStack()) != null) {
            result.setReturnValue(ItemStack.EMPTY);
        }
    }
}
