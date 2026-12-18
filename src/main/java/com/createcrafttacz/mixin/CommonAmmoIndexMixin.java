package com.createcrafttacz.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.tacz.guns.resource.index.CommonAmmoIndex;
import net.minecraft.world.item.Item;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Minecraft 1.21 cannot save a stack size above 99, but 1.20.1 gun packs can contain one (the Primogems of "Genshin
 * Impact Element Wars" stack to 160). A chest or player with such an ammo would fail to save, so the size is capped.
 */
@Mixin(CommonAmmoIndex.class)
abstract class CommonAmmoIndexMixin {
    // Not worth a crash if TaCZ changes this method one day
    @ModifyReturnValue(method = "getStackSize", at = @At("RETURN"), require = 0)
    private int createCraftTacz$capStackSize(int stackSize) {
        return Math.min(stackSize, Item.ABSOLUTE_MAX_STACK_SIZE);
    }
}
