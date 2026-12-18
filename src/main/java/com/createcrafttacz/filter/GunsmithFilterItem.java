package com.createcrafttacz.filter;

import com.createcrafttacz.Registration;
import com.createcrafttacz.assembly.AssemblyProgress;
import com.createcrafttacz.assembly.GunsmithAssembly;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllKeys;
import com.simibubi.create.content.logistics.filter.FilterItem;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A version of Create's list filter that already contains everything TaCZ and its gun packs add. The player does not put
 * items in, but switches them on and off.
 */
public class GunsmithFilterItem extends FilterItem {
    private static final int NAMES_IN_TOOLTIP = 4;

    public GunsmithFilterItem(Properties properties) {
        super(properties);
    }

    /** The enabled entries. Those of a gun pack that has been removed since do not count. */
    public static List<TaczEntry> enabledEntries(ItemStack filter) {
        return filter.getOrDefault(Registration.SELECTION, GunsmithSelection.EMPTY).entries().stream()
                .filter(TaczEntry::exists)
                .toList();
    }

    public static boolean isDenyList(ItemStack filter) {
        return filter.getOrDefault(AllDataComponents.FILTER_ITEMS_BLACKLIST, false);
    }

    public static boolean respectsData(ItemStack filter) {
        return filter.getOrDefault(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, false);
    }

    /**
     * The gun or attachment that this filter builds on a depot. That only works while it is the one and only thing
     * enabled on an allow-list, so this is null for every other filter (and for every other item).
     */
    @Nullable
    public static TaczEntry blueprint(ItemStack filter) {
        if (!(filter.getItem() instanceof GunsmithFilterItem) || isDenyList(filter)) {
            return null;
        }
        List<TaczEntry> enabled = enabledEntries(filter);
        return enabled.size() == 1 && enabled.getFirst().kind() != TaczKind.AMMO ? enabled.getFirst() : null;
    }

    @Override
    public void appendHoverText(ItemStack filter, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(filter, context, tooltip, flag);
        if (!AllKeys.shiftDown() && context.level() != null) {
            List<Component> parts = GunsmithAssembly.describeParts(context.level(), filter);
            if (!parts.isEmpty()) {
                tooltip.add(CommonComponents.EMPTY);
                tooltip.add(Component.translatable("create_craft_tacz.assembly.parts").withStyle(ChatFormatting.GOLD));
                tooltip.addAll(parts);
            }
        }
    }

    @Override
    public List<Component> makeSummary(ItemStack filter) {
        List<TaczEntry> enabled = enabledEntries(filter);
        if (enabled.isEmpty()) {
            return List.of();
        }
        List<Component> summary = new ArrayList<>();
        summary.add(CreateLang.translateDirect(isDenyList(filter) ? "gui.filter.deny_list" : "gui.filter.allow_list")
                .withStyle(ChatFormatting.GOLD));
        for (TaczEntry entry : enabled.subList(0, Math.min(enabled.size(), NAMES_IN_TOOLTIP))) {
            summary.add(Component.literal("- ").append(entry.createStack(null).getHoverName()).withStyle(ChatFormatting.GRAY));
        }
        if (enabled.size() > NAMES_IN_TOOLTIP) {
            summary.add(Component.literal("- ...").withStyle(ChatFormatting.DARK_GRAY));
        }
        return summary;
    }

    /** Taking a half-finished blueprint off its depot hands the parts back to the player. */
    @Override
    public void inventoryTick(ItemStack filter, Level level, Entity entity, int slot, boolean selected) {
        if (!level.isClientSide && entity instanceof Player player) {
            AssemblyProgress progress = filter.remove(Registration.ASSEMBLY_PROGRESS);
            if (progress != null) {
                progress.giveBackTo(player);
            }
        }
    }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new GunsmithFilterMenu(id, inventory, player.getMainHandItem());
    }

    @Override
    public DataComponentType<?> getComponentType() {
        return Registration.SELECTION.get();
    }

    /** Create's "copy a filter in the crafting grid" puts all copies in one stack, and this item does not stack. */
    @Override
    public boolean canCopyFromItem(ItemStack filter) {
        return false;
    }

    @Override
    public FilterItemStack makeStackWrapper(ItemStack filter) {
        // Filter slots can be cloned with a clipboard or a schematic, which must not clone the parts as well
        filter.remove(Registration.ASSEMBLY_PROGRESS);
        return new GunsmithFilterItemStack(filter);
    }

    @Override
    public ItemStack[] getFilterItems(ItemStack filter) {
        if (isDenyList(filter)) {
            return new ItemStack[0];
        }
        return enabledEntries(filter).stream().map(entry -> entry.createStack(null)).toArray(ItemStack[]::new);
    }
}
