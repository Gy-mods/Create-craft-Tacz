package com.createcrafttacz.cost;

import net.minecraft.util.Mth;

/**
 * Cuts ammo recipes down to a size that fits a basin. A basin holds one stack of every item, but gunsmith table recipes go
 * higher than that: 110 copper ingots for .50 BMG, or 100 finished rounds of .22 WMR.
 */
public final class BasinBatch {
    /** How many different items a basin can hold */
    public static final int SLOTS = 9;
    private static final int SLOT_LIMIT = 64;

    private BasinBatch() {
    }

    /**
     * Uses the recipe as it is when it fits. Otherwise it is divided evenly, or, when the numbers do not allow that, with
     * the ingredients rounded up and the ammo rounded down.
     */
    public static Cost fit(Cost cost, int ammoStackSize) {
        int ammoLimit = Math.min(ammoStackSize, SLOT_LIMIT);
        int common = cost.makes();
        for (Part part : cost.parts()) {
            common = gcd(common, part.count());
        }
        for (int divisor = 1; divisor <= common; divisor++) {
            if (common % divisor == 0 && fits(cost, ammoLimit, divisor)) {
                return divide(cost, ammoLimit, divisor);
            }
        }
        for (int divisor = 2; divisor <= cost.makes(); divisor++) {
            if (fits(cost, ammoLimit, divisor)) {
                return divide(cost, ammoLimit, divisor);
            }
        }
        return divide(cost, ammoLimit, 1);
    }

    private static boolean fits(Cost cost, int ammoLimit, int divisor) {
        return cost.makes() / divisor <= ammoLimit && cost.parts().stream()
                .allMatch(part -> Mth.positiveCeilDiv(part.count(), divisor) <= slotLimit(part));
    }

    private static Cost divide(Cost cost, int ammoLimit, int divisor) {
        return new Cost(cost.parts().stream().map(part ->
                part.withCount(Math.min(Mth.positiveCeilDiv(part.count(), divisor), slotLimit(part)))).toList(),
                Math.min(cost.makes() / divisor, ammoLimit));
    }

    private static int slotLimit(Part part) {
        return Math.min(part.stackSize(), SLOT_LIMIT);
    }

    private static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }
}
