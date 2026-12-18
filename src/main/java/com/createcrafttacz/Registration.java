package com.createcrafttacz;

import com.createcrafttacz.assembly.AssemblyProgress;
import com.createcrafttacz.filter.GunsmithFilterItem;
import com.createcrafttacz.filter.GunsmithFilterMenu;
import com.createcrafttacz.filter.GunsmithSelection;
import com.createcrafttacz.recipe.AmmoMixingRecipe;
import com.createcrafttacz.recipe.EmptyIronAmmoBoxIngredient;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.crafting.IngredientType;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import static com.createcrafttacz.CreateCraftTacz.MOD_ID;

/** Everything the mod adds to Minecraft's registries. */
public final class Registration {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MOD_ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MOD_ID);
    private static final DeferredRegister<RecipeType<?>> RECIPE_TYPES = DeferredRegister.create(Registries.RECIPE_TYPE, MOD_ID);
    private static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, MOD_ID);
    private static final DeferredRegister<IngredientType<?>> INGREDIENT_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.INGREDIENT_TYPES, MOD_ID);

    /** Stack size 1: a filter lying on a depot remembers the parts pressed onto it, and a stack could be split up. */
    public static final DeferredItem<GunsmithFilterItem> GUNSMITH_FILTER =
            ITEMS.registerItem("gunsmith_filter", GunsmithFilterItem::new, new Item.Properties().stacksTo(1));

    public static final DeferredHolder<DataComponentType<?>, DataComponentType<GunsmithSelection>> SELECTION =
            COMPONENTS.registerComponentType("selection", builder -> builder
                    .persistent(GunsmithSelection.CODEC).networkSynchronized(GunsmithSelection.STREAM_CODEC).cacheEncoding());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AssemblyProgress>> ASSEMBLY_PROGRESS =
            COMPONENTS.registerComponentType("assembly_progress", builder -> builder
                    .persistent(AssemblyProgress.CODEC).networkSynchronized(AssemblyProgress.STREAM_CODEC));

    public static final DeferredHolder<MenuType<?>, MenuType<GunsmithFilterMenu>> GUNSMITH_FILTER_MENU =
            MENUS.register("gunsmith_filter", () -> IMenuTypeExtension.create(GunsmithFilterMenu::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<AmmoMixingRecipe>> AMMO_MIXING =
            RECIPE_TYPES.register("ammo_mixing", RecipeType::simple);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<AmmoMixingRecipe>> AMMO_MIXING_SERIALIZER =
            RECIPE_SERIALIZERS.register("ammo_mixing", () -> new StandardProcessingRecipe.Serializer<>(AmmoMixingRecipe::new));

    public static final DeferredHolder<RecipeType<?>, RecipeType<GunsmithAssemblyRecipe>> GUNSMITH_ASSEMBLY =
            RECIPE_TYPES.register("gunsmith_assembly", RecipeType::simple);
    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<GunsmithAssemblyRecipe>> GUNSMITH_ASSEMBLY_SERIALIZER =
            RECIPE_SERIALIZERS.register("gunsmith_assembly", GunsmithAssemblyRecipe.Serializer::new);

    public static final DeferredHolder<IngredientType<?>, IngredientType<EmptyIronAmmoBoxIngredient>> EMPTY_IRON_AMMO_BOX =
            INGREDIENT_TYPES.register("empty_iron_ammo_box", () -> new IngredientType<>(EmptyIronAmmoBoxIngredient.CODEC));

    private Registration() {
    }

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        MENUS.register(modBus);
        RECIPE_TYPES.register(modBus);
        RECIPE_SERIALIZERS.register(modBus);
        INGREDIENT_TYPES.register(modBus);
    }
}
