package com.createcrafttacz.recipe;

import com.createcrafttacz.Registration;
import com.mojang.serialization.MapCodec;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.init.ModItems;
import com.tacz.guns.item.AmmoBoxItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.crafting.ICustomIngredient;
import net.neoforged.neoforge.common.crafting.IngredientType;

import java.util.stream.Stream;

/**
 * TaCZ's iron, gold, diamond and creative ammo boxes are one item with different data. This matches only the iron one,
 * and only while it is empty, so nobody loses the ammo inside by crafting with it.
 */
public enum EmptyIronAmmoBoxIngredient implements ICustomIngredient {
    INSTANCE;

    public static final MapCodec<EmptyIronAmmoBoxIngredient> CODEC = MapCodec.unit(INSTANCE);

    @Override
    public boolean test(ItemStack stack) {
        return stack.getItem() instanceof IAmmoBox box
                && !box.isCreative(stack)
                && !box.isAllTypeCreative(stack)
                && box.getAmmoLevel(stack) == AmmoBoxItem.IRON_LEVEL
                && box.getAmmoCount(stack) <= 0;
    }

    @Override
    public Stream<ItemStack> getItems() {
        ItemStack box = ModItems.AMMO_BOX.get().getDefaultInstance();
        return Stream.of(((IAmmoBox) box.getItem()).setAmmoLevel(box, AmmoBoxItem.IRON_LEVEL));
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IngredientType<?> getType() {
        return Registration.EMPTY_IRON_AMMO_BOX.get();
    }
}
