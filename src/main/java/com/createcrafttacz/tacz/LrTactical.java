package com.createcrafttacz.tacz;

import me.xjqsh.lrtactical.api.LrTacticalAPI;
import me.xjqsh.lrtactical.api.index.ICustomItemIndex;
import me.xjqsh.lrtactical.api.item.IConsumable;
import me.xjqsh.lrtactical.api.item.ICustomItem;
import me.xjqsh.lrtactical.api.item.IMeleeWeapon;
import me.xjqsh.lrtactical.api.item.IThrowable;
import me.xjqsh.lrtactical.init.ModItems;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.Collection;
import java.util.Optional;
import java.util.function.ObjIntConsumer;

/**
 * LesRaisins Tactical Equipments, an add-on with which gun packs can also add melee weapons, throwables and consumables.
 * It is optional: this class must not be touched unless {@link TaczEntry#LR_TACTICAL} says that the mod is there.
 */
final class LrTactical {
    private LrTactical() {
    }

    static boolean isEquipment(Item item) {
        return item instanceof IMeleeWeapon || item instanceof IThrowable || item instanceof IConsumable || isShield(item);
    }

    /** The flash shield is an ordinary item without an id in its data. The mod lists it with the melee weapons. */
    private static boolean isShield(Item item) {
        return item == ModItems.FLASH_SHIELD.get();
    }

    @Nullable
    static TaczEntry entryOf(ItemStack stack) {
        if (isShield(stack.getItem())) {
            return new TaczEntry(TaczKind.MELEE, ModItems.FLASH_SHIELD.getId());
        }
        TaczKind kind = switch (stack.getItem()) {
            case IMeleeWeapon melee -> TaczKind.MELEE;
            case IThrowable throwable -> TaczKind.THROWABLE;
            case IConsumable consumable -> TaczKind.CONSUMABLE;
            default -> null;
        };
        if (kind == null || ((ICustomItem) stack.getItem()).getId(stack).equals(IMeleeWeapon.EMPTY)) {
            return null;
        }
        return new TaczEntry(kind, ((ICustomItem) stack.getItem()).getId(stack));
    }

    /** Empty when there is no such weapon, throwable or consumable. */
    static ItemStack createStack(TaczEntry entry) {
        if (entry.kind() == TaczKind.MELEE && entry.id().equals(ModItems.FLASH_SHIELD.getId())) {
            return new ItemStack(ModItems.FLASH_SHIELD.get());
        }
        ItemStack stack = new ItemStack(switch (entry.kind()) {
            case MELEE -> ModItems.MELEE.get();
            case THROWABLE -> ModItems.THROWABLE.get();
            case CONSUMABLE -> ModItems.CONSUMABLE.get();
            default -> throw new IllegalArgumentException(entry + " belongs to TaCZ");
        });
        ((ICustomItem) stack.getItem()).setId(stack, entry.id());
        return indexOf(entry.kind(), stack).map(ICustomItemIndex::createItemStack).orElse(ItemStack.EMPTY);
    }

    static Optional<String> translationKey(TaczEntry entry) {
        ItemStack stack = createStack(entry);
        return isShield(stack.getItem()) ? Optional.of(stack.getDescriptionId())
                : indexOf(entry.kind(), stack).map(ICustomItemIndex::getDescriptionId);
    }

    private static Optional<? extends ICustomItemIndex> indexOf(TaczKind kind, ItemStack stack) {
        return switch (kind) {
            case MELEE -> LrTacticalAPI.getMeleeIndex(stack);
            case THROWABLE -> LrTacticalAPI.getThrowableIndex(stack);
            default -> LrTacticalAPI.getConsumableIndex(stack);
        };
    }

    /** Lists everything with its position in the mod's creative tabs. */
    static void forEach(ObjIntConsumer<TaczEntry> action) {
        action.accept(new TaczEntry(TaczKind.MELEE, ModItems.FLASH_SHIELD.getId()), Integer.MAX_VALUE);
        list(TaczKind.MELEE, LrTacticalAPI.getMeleeIndexes(), action);
        list(TaczKind.THROWABLE, LrTacticalAPI.getThrowableIndexes(), action);
        list(TaczKind.CONSUMABLE, LrTacticalAPI.getConsumableIndexes(), action);
    }

    private static void list(TaczKind kind, Collection<? extends ICustomItemIndex> indexes, ObjIntConsumer<TaczEntry> action) {
        indexes.forEach(index -> action.accept(new TaczEntry(kind, index.getId()), index.getSort()));
    }
}
