package com.createcrafttacz.recipe;

import com.createcrafttacz.tacz.TaczEntry;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.attachment.AttachmentType;
import com.tacz.guns.resource.index.CommonGunIndex;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.crafting.SizedIngredient;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Recipes for the items a gun pack ships without any recipe at all. The costs are the typical ones of TaCZ's own recipes
 * for the same kind of weapon or attachment.
 */
final class FallbackRecipes {
    record Cost(List<SizedIngredient> ingredients, int resultCount) {
    }

    private final Map<ResourceLocation, String> gunTypeByAmmo = new HashMap<>();

    /** Looks up which type of gun shoots which ammo. Ammo that several types share follows the type with the most guns. */
    FallbackRecipes() {
        Map<ResourceLocation, Map<String, Integer>> users = new HashMap<>();
        for (Map.Entry<ResourceLocation, CommonGunIndex> gun : TimelessAPI.getAllCommonGunIndex()) {
            users.computeIfAbsent(gun.getValue().getGunData().getAmmoId(), ammo -> new HashMap<>())
                    .merge(gun.getValue().getType(), 1, Integer::sum);
        }
        Comparator<Map.Entry<String, Integer>> mostGuns = Map.Entry.<String, Integer>comparingByValue()
                .thenComparing(Map.Entry.comparingByKey());
        users.forEach((ammo, types) -> gunTypeByAmmo.put(ammo, types.entrySet().stream().max(mostGuns).orElseThrow().getKey()));
    }

    Cost costOf(TaczEntry entry) {
        return switch (entry.kind()) {
            case GUN -> new Cost(gun(TimelessAPI.getCommonGunIndex(entry.id()).orElseThrow().getType()), 1);
            case ATTACHMENT -> new Cost(attachment(TimelessAPI.getCommonAttachmentIndex(entry.id()).orElseThrow().getType()), 1);
            case AMMO -> ammo(gunTypeByAmmo.getOrDefault(entry.id(), ""));
        };
    }

    private static List<SizedIngredient> gun(String type) {
        return switch (type) {
            case "pistol" -> List.of(of(21, Tags.Items.INGOTS_IRON), of(5, Tags.Items.INGOTS_GOLD), of(2, Tags.Items.GEMS_LAPIS));
            case "smg" -> List.of(of(52, Tags.Items.INGOTS_IRON), of(6, Tags.Items.INGOTS_GOLD), of(3, Tags.Items.GEMS_QUARTZ));
            case "shotgun" -> List.of(of(28, Tags.Items.INGOTS_IRON), of(11, ItemTags.LOGS), of(6, Tags.Items.GEMS_LAPIS));
            case "sniper" -> List.of(of(200, Tags.Items.INGOTS_IRON), of(52, Tags.Items.INGOTS_GOLD),
                    of(10, Tags.Items.GEMS_DIAMOND), of(5, Tags.Items.RODS_BLAZE));
            case "dmr" -> List.of(of(72, Tags.Items.INGOTS_IRON), of(18, Tags.Items.INGOTS_GOLD),
                    of(3, Tags.Items.GEMS_DIAMOND), of(5, Tags.Items.RODS_BLAZE));
            case "mg" -> List.of(of(145, Tags.Items.INGOTS_IRON), of(30, Tags.Items.INGOTS_GOLD),
                    of(5, Tags.Items.GEMS_DIAMOND), of(6, Tags.Items.RODS_BLAZE));
            case "rpg" -> List.of(of(60, Tags.Items.INGOTS_IRON), of(12, Tags.Items.INGOTS_GOLD), of(5, Tags.Items.GEMS_LAPIS));
            default -> List.of(of(48, Tags.Items.INGOTS_IRON), of(10, Tags.Items.INGOTS_GOLD), of(8, Tags.Items.GEMS_LAPIS));
        };
    }

    private static List<SizedIngredient> attachment(AttachmentType type) {
        return switch (type) {
            case SCOPE -> List.of(of(10, Tags.Items.INGOTS_IRON), of(6, Tags.Items.DUSTS_REDSTONE),
                    of(4, Tags.Items.GEMS_AMETHYST), of(2, Tags.Items.GLASS_BLOCKS));
            case MUZZLE -> List.of(of(16, Tags.Items.INGOTS_IRON), of(5, Tags.Items.INGOTS_GOLD));
            case STOCK -> List.of(of(15, Tags.Items.INGOTS_IRON), of(5, Tags.Items.LEATHERS));
            case GRIP -> List.of(of(10, Tags.Items.INGOTS_IRON), of(4, Tags.Items.LEATHERS));
            case LASER -> List.of(of(10, Tags.Items.INGOTS_IRON), of(4, Tags.Items.DUSTS_REDSTONE));
            case EXTENDED_MAG, NONE -> List.of(of(16, Tags.Items.INGOTS_IRON), of(8, Tags.Items.INGOTS_GOLD));
        };
    }

    private static Cost ammo(String gunType) {
        return switch (gunType) {
            case "pistol", "smg" -> new Cost(List.of(of(10, Tags.Items.INGOTS_COPPER), of(2, Tags.Items.GUNPOWDERS)), 45);
            case "shotgun" -> new Cost(List.of(of(15, Tags.Items.INGOTS_COPPER), of(6, Tags.Items.GUNPOWDERS),
                    of(18, Tags.Items.NUGGETS_IRON)), 18);
            case "sniper" -> new Cost(List.of(of(25, Tags.Items.INGOTS_COPPER), of(8, Tags.Items.GUNPOWDERS),
                    of(4, Tags.Items.GEMS_LAPIS)), 18);
            case "rpg" -> new Cost(List.of(of(3, Tags.Items.INGOTS_IRON), of(30, Tags.Items.INGOTS_COPPER),
                    of(12, Tags.Items.GUNPOWDERS)), 3);
            default -> new Cost(List.of(of(15, Tags.Items.INGOTS_COPPER), of(3, Tags.Items.GUNPOWDERS)), 45);
        };
    }

    private static SizedIngredient of(int count, TagKey<Item> tag) {
        return new SizedIngredient(Ingredient.of(tag), count);
    }
}
