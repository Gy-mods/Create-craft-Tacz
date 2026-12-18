package com.createcrafttacz.filter;

import com.createcrafttacz.Registration;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.fluids.FluidStack;

import java.util.Set;

/** What a Gunsmith Filter lets through when it sits in the filter slot of a funnel, basin, deployer and so on. */
public class GunsmithFilterItemStack extends FilterItemStack {
    private final Set<TaczEntry> enabled;
    private final boolean denyList;
    private final boolean respectData;

    GunsmithFilterItemStack(ItemStack filter) {
        super(filter);
        this.enabled = filter.getOrDefault(Registration.SELECTION, GunsmithSelection.EMPTY).entries();
        this.denyList = GunsmithFilterItem.isDenyList(filter);
        this.respectData = GunsmithFilterItem.respectsData(filter);
    }

    @Override
    public boolean test(Level level, ItemStack stack, boolean matchNBT) {
        return isEnabled(stack) != denyList;
    }

    /**
     * The gun, attachment or ammo type always has to match. "Respect data" additionally wants the item in factory
     * condition: no rounds loaded, no attachments mounted, not renamed.
     */
    private boolean isEnabled(ItemStack stack) {
        TaczEntry entry = TaczEntry.of(stack);
        return entry != null && enabled.contains(entry)
                && (!respectData || ItemStack.isSameItemSameComponents(stack, entry.createStack(null)));
    }

    @Override
    public boolean test(Level level, FluidStack stack, boolean matchNBT) {
        return denyList;
    }
}
