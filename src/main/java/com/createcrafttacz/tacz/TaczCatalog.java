package com.createcrafttacz.tacz;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.resource.index.CommonAttachmentIndex;
import com.tacz.guns.resource.index.CommonGunIndex;
import com.tacz.guns.util.ContentPackOrder;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

/** Lists everything TaCZ, LesRaisins Tactical Equipments and the installed gun packs add. */
public final class TaczCatalog {
    /** The order of TaCZ's creative tabs. Types a gun pack makes up go last. */
    private static final List<String> GUN_TYPES =
            List.of("pistol", "sniper", "dmr", "rifle", "shotgun", "smg", "rpg", "mg");

    private static final Comparator<Sortable> ORDER = Comparator
            .<Sortable>comparingInt(item -> item.entry.kind().ordinal())
            .thenComparingInt(Sortable::group)
            .thenComparing(item -> item.entry.id().getNamespace(), ContentPackOrder.NAMESPACE_ORDER)
            .thenComparingInt(Sortable::sort)
            .thenComparing(item -> item.entry.id());

    private TaczCatalog() {
    }

    /**
     * Everything a player can get, sorted like TaCZ's creative tabs. Parts that TaCZ hides from its
     * own tabs (the sights and stocks that are fixed to a gun) are left out.
     */
    public static List<TaczEntry> entries() {
        List<Sortable> found = new ArrayList<>();
        for (Map.Entry<ResourceLocation, CommonGunIndex> gun : TimelessAPI.getAllCommonGunIndex()) {
            int type = GUN_TYPES.indexOf(gun.getValue().getType());
            found.add(new Sortable(new TaczEntry(TaczKind.GUN, gun.getKey()),
                    type < 0 ? GUN_TYPES.size() : type, gun.getValue().getSort()));
        }
        for (Map.Entry<ResourceLocation, CommonAttachmentIndex> attachment : TimelessAPI.getAllCommonAttachmentIndex()) {
            if (!attachment.getValue().getPojo().isHidden()) {
                found.add(new Sortable(new TaczEntry(TaczKind.ATTACHMENT, attachment.getKey()),
                        attachment.getValue().getType().ordinal(), attachment.getValue().getSort()));
            }
        }
        TimelessAPI.getAllCommonAmmoIndex().forEach(ammo ->
                found.add(new Sortable(new TaczEntry(TaczKind.AMMO, ammo.getKey()), 0, ammo.getValue().getSort())));
        if (TaczEntry.LR_TACTICAL) {
            LrTactical.forEach((entry, sort) -> found.add(new Sortable(entry, 0, sort)));
        }
        return found.stream().sorted(ORDER).map(Sortable::entry).toList();
    }

    private record Sortable(TaczEntry entry, int group, int sort) {
    }
}
