package com.createcrafttacz.cost;

import com.createcrafttacz.tacz.TaczEntry;
import net.minecraft.world.item.ItemStack;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * A gun, attachment or ammo together with its Create recipes.
 *
 * @param result  the item that comes out of the machine
 * @param recipes the best one first. Only ammo can have more than one, for example one with gunpowder and a cheaper one
 *                with a pack's special powder.
 */
public record Craftable(TaczEntry entry, ItemStack result, List<Cost> recipes, Origin origin) {
    /** Where the recipes come from. */
    public enum Origin {
        /** The gunsmith table recipe of TaCZ or the gun pack */
        GUN_PACK,
        /** The gun pack has no recipe, so we made one up */
        STANDARD_COST,
        /** Somebody wrote a data pack recipe for our machines */
        DATA_PACK,
        /** The player has changed them in the all-recipes config */
        CONFIG
    }

    public Craftable with(List<Cost> recipes, Origin origin) {
        return new Craftable(entry, result, List.copyOf(recipes), origin);
    }

    /** Makes the recipes of ammo small enough for a basin. */
    public Craftable fitIntoBasin() {
        if (!entry.kind().isMixed() || origin == Origin.DATA_PACK) {
            return this;
        }
        // Once they are smaller or have other materials, two recipes can turn out to be the same
        Set<List<Part>> seen = new HashSet<>();
        return with(recipes.stream().map(cost -> BasinBatch.fit(cost, result.getMaxStackSize()))
                .filter(cost -> seen.add(cost.parts())).toList(), origin);
    }
}
