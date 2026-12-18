package com.createcrafttacz.recipe;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.resource.convert.PackConversionRules;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import org.jetbrains.annotations.Nullable;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Rewrites Minecraft 1.20.1 recipe files into the gunsmith table format of 1.21.1. Understands gunsmith table recipes
 * and crafting table recipes (some packs make their special ammo in the crafting table).
 */
final class OldRecipeConverter {
    /** TaCZ's own list of which old item tag is which new one, for example forge:gunpowder is c:gunpowders today. */
    private static final PackConversionRules TAG_RULES = PackConversionRules.defaults();

    private OldRecipeConverter() {
    }

    /**
     * Returns null for other kinds of recipes, and for recipes that do not make a gun, attachment or ammo.
     *
     * @throws JsonParseException when the file is broken
     */
    @Nullable
    static JsonObject toGunsmithRecipe(JsonObject old) {
        Map<JsonElement, Integer> materials = new LinkedHashMap<>();
        JsonObject result;
        switch (GsonHelper.getAsString(old, "type", "")) {
            case "tacz:gun_smith_table_crafting" -> {
                for (JsonElement element : GsonHelper.getAsJsonArray(old, "materials")) {
                    JsonObject material = GsonHelper.convertToJsonObject(element, "material");
                    materials.merge(ingredient(GsonHelper.getNonNull(material, "item")),
                            Math.max(1, GsonHelper.getAsInt(material, "count", 1)), Integer::sum);
                }
                result = GsonHelper.getAsJsonObject(old, "result").deepCopy();
                if (GsonHelper.getAsString(result, "type", "").equals("custom")) {
                    JsonObject item = GsonHelper.getAsJsonObject(result, "item");
                    if (!isTaczItem(item)) {
                        return null;
                    }
                    result.add("item", itemStack(item));
                }
            }
            case "minecraft:crafting_shapeless" -> {
                if (!isTaczItem(old.get("result"))) {
                    return null;
                }
                for (JsonElement ingredient : GsonHelper.getAsJsonArray(old, "ingredients")) {
                    materials.merge(ingredient(ingredient), 1, Integer::sum);
                }
                result = craftingTableResult(old);
            }
            case "minecraft:crafting_shaped" -> {
                if (!isTaczItem(old.get("result"))) {
                    return null;
                }
                JsonObject key = GsonHelper.getAsJsonObject(old, "key");
                for (JsonElement row : GsonHelper.getAsJsonArray(old, "pattern")) {
                    row.getAsString().chars().filter(symbol -> symbol != ' ').forEach(symbol ->
                            materials.merge(ingredient(GsonHelper.getNonNull(key, Character.toString(symbol))), 1, Integer::sum));
                }
                result = craftingTableResult(old);
            }
            default -> {
                return null;
            }
        }

        JsonArray materialList = new JsonArray();
        materials.forEach((ingredient, count) -> {
            JsonObject material = new JsonObject();
            material.add("item", ingredient);
            material.addProperty("count", count);
            materialList.add(material);
        });
        JsonObject converted = new JsonObject();
        converted.add("materials", materialList);
        converted.add("result", result);
        return converted;
    }

    /** Packs also make workbenches, or items of mods that are not installed. Those are not our business. */
    private static boolean isTaczItem(@Nullable JsonElement stack) {
        if (!(stack instanceof JsonObject json)) {
            return false;
        }
        ResourceLocation id = ResourceLocation.tryParse(GsonHelper.getAsString(json, "item", ""));
        Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
        return item instanceof IGun || item instanceof IAttachment || item instanceof IAmmo;
    }

    private static JsonObject craftingTableResult(JsonObject old) {
        JsonObject result = new JsonObject();
        result.addProperty("type", "custom");
        result.add("item", itemStack(GsonHelper.getAsJsonObject(old, "result")));
        return result;
    }

    /** {@code {item, count, nbt}} became {@code {id, count, components}}. TaCZ keeps its data in custom_data now. */
    private static JsonObject itemStack(JsonObject old) {
        JsonObject stack = new JsonObject();
        stack.addProperty("id", GsonHelper.getAsString(old, "item"));
        stack.addProperty("count", Math.max(1, GsonHelper.getAsInt(old, "count", 1)));
        if (old.has("nbt")) {
            JsonObject components = new JsonObject();
            components.addProperty("minecraft:custom_data", nbtText(old.get("nbt")));
            stack.add("components", components);
        }
        return stack;
    }

    private static JsonElement ingredient(JsonElement old) {
        if (old.isJsonArray()) {
            JsonObject anyOf = new JsonObject();
            JsonArray children = new JsonArray();
            old.getAsJsonArray().forEach(child -> children.add(ingredient(child)));
            anyOf.addProperty("type", "neoforge:compound");
            anyOf.add("children", children);
            return children.size() == 1 ? children.get(0) : anyOf;
        }
        JsonObject json = GsonHelper.convertToJsonObject(old, "ingredient");
        if (json.has("nbt")) {
            JsonArray items = new JsonArray();
            if (json.has("items")) {
                items = GsonHelper.getAsJsonArray(json, "items");
            } else {
                items.add(GsonHelper.getAsString(json, "item"));
            }
            JsonObject withData = new JsonObject();
            withData.addProperty("type", "tacz:nbt");
            withData.add("items", items);
            withData.addProperty("nbt", nbtText(json.get("nbt")));
            withData.addProperty("partial", true);
            return withData;
        }
        if (json.has("tag")) {
            return tag(GsonHelper.getAsString(json, "tag"));
        }
        return property("item", GsonHelper.getAsString(json, "item"));
    }

    private static JsonObject tag(String old) {
        PackConversionRules.Rule rule = TAG_RULES.get(old);
        if (rule == null) {
            return property("tag", old.startsWith("forge:") ? "c:" + old.substring("forge:".length()) : old);
        }
        if (rule.tag() != null) {
            return property("tag", rule.tag());
        }
        if (rule.item() != null) {
            return property("item", rule.item());
        }
        JsonArray children = new JsonArray();
        rule.allOf().forEach(tag -> children.add(property("tag", tag)));
        JsonObject allOf = new JsonObject();
        allOf.addProperty("type", "neoforge:intersection");
        allOf.add("children", children);
        return allOf;
    }

    private static JsonObject property(String key, String value) {
        JsonObject json = new JsonObject();
        json.addProperty(key, value);
        return json;
    }

    /** NBT was allowed as a JSON object or as text. As text the numbers keep their type. */
    private static String nbtText(JsonElement nbt) {
        return nbt.isJsonPrimitive() ? nbt.getAsString() : nbt.toString();
    }
}
