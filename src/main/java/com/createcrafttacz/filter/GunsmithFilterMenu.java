package com.createcrafttacz.filter;

import com.createcrafttacz.Registration;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.logistics.filter.AbstractFilterMenu;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.ItemStackHandler;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Holds the settings while the Gunsmith Filter screen is open and writes them to the item when it closes. Unlike the
 * list filter's menu it has no slots for filter items, because the player cannot add or remove any.
 */
public class GunsmithFilterMenu extends AbstractFilterMenu {
    // The super constructor fills these through initAndReadInventory. Initial values here would erase them again.
    private Set<TaczEntry> enabled;
    private boolean denyList;
    private boolean respectData;

    public GunsmithFilterMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        super(Registration.GUNSMITH_FILTER_MENU.get(), id, inventory, buffer);
    }

    public GunsmithFilterMenu(int id, Inventory inventory, ItemStack filter) {
        super(Registration.GUNSMITH_FILTER_MENU.get(), id, inventory, filter);
    }

    public boolean isEnabled(TaczEntry entry) {
        return enabled.contains(entry);
    }

    public int enabledCount() {
        return enabled.size();
    }

    public void setEnabled(TaczEntry entry, boolean enable) {
        if (enable) {
            enabled.add(entry);
        } else {
            enabled.remove(entry);
        }
    }

    public boolean isDenyList() {
        return denyList;
    }

    public boolean respectsData() {
        return respectData;
    }

    public void setMode(boolean denyList, boolean respectData) {
        this.denyList = denyList;
        this.respectData = respectData;
    }

    /** The trash button: everything is disabled again. */
    @Override
    public void clearContents() {
        enabled.clear();
    }

    @Override
    protected void initAndReadInventory(ItemStack filter) {
        super.initAndReadInventory(filter);
        enabled = new LinkedHashSet<>(GunsmithFilterItem.enabledEntries(filter));
        denyList = GunsmithFilterItem.isDenyList(filter);
        respectData = GunsmithFilterItem.respectsData(filter);
    }

    /**
     * Only the server saves. Create closes a filter screen as soon as its item differs from the one in the player's
     * hand, so changing the client's copy here would close the screen when the player comes back from a JEI page.
     */
    @Override
    protected void saveData(ItemStack filter) {
        if (player.level().isClientSide) {
            return;
        }
        if (enabled.isEmpty()) {
            filter.remove(Registration.SELECTION);
        } else {
            filter.set(Registration.SELECTION, GunsmithSelection.of(enabled));
        }
        saveFlag(filter, AllDataComponents.FILTER_ITEMS_BLACKLIST, denyList);
        saveFlag(filter, AllDataComponents.FILTER_ITEMS_RESPECT_NBT, respectData);
    }

    private static void saveFlag(ItemStack filter, DataComponentType<Boolean> flag, boolean value) {
        if (value) {
            filter.set(flag, true);
        } else {
            filter.remove(flag);
        }
    }

    @Override
    protected ItemStackHandler createGhostInventory() {
        return new ItemStackHandler(0);
    }

    @Override
    protected void addFilterSlots() {
    }

    // The player inventory sits in the same place as in Create's list filter screen

    @Override
    protected int getPlayerInventoryXOffset() {
        return 38;
    }

    @Override
    protected int getPlayerInventoryYOffset() {
        return 121;
    }
}
