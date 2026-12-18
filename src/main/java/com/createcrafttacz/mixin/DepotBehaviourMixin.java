package com.createcrafttacz.mixin;

import com.createcrafttacz.filter.GunsmithFilterItem;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The same as {@link DepotItemHandlerMixin} for belt funnels standing on the depot, which bypass its item handler. */
@Mixin(DepotBehaviour.class)
abstract class DepotBehaviourMixin {
    @Shadow
    public abstract ItemStack getHeldItemStack();

    // The first export call handles the finished items, the second one the item lying on the depot
    @Inject(method = "handleBeltFunnelOutput", cancellable = true, at = @At(value = "INVOKE", ordinal = 1,
            target = "Lcom/simibubi/create/content/kinetics/belt/behaviour/DirectBeltInputBehaviour;tryExportingToBeltFunnel(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/core/Direction;Z)Lnet/minecraft/world/item/ItemStack;"))
    private void createCraftTacz$keepBlueprint(CallbackInfoReturnable<Boolean> result) {
        if (GunsmithFilterItem.blueprint(getHeldItemStack()) != null) {
            result.setReturnValue(false);
        }
    }
}
