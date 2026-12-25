package com.createcrafttacz.gametest;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.Registration;
import com.createcrafttacz.cost.BasinBatch;
import com.createcrafttacz.cost.Cost;
import com.createcrafttacz.cost.Material;
import com.createcrafttacz.cost.Part;
import com.createcrafttacz.recipe.AmmoMixingRecipe;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.createcrafttacz.recipe.RecipeGenerator;
import com.createcrafttacz.tacz.TaczCatalog;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.simibubi.create.AllItems;
import io.netty.buffer.Unpooled;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.network.connection.ConnectionType;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import java.util.stream.Collectors;

@GameTestHolder(CreateCraftTacz.MOD_ID)
@PrefixGameTestTemplate(false)
public final class RecipeTests {
    private RecipeTests() {
    }

    /** Covers every installed gun pack: put some into run-gametest/tacz to test them. */
    @GameTest(template = "empty")
    public static void everyTaczItemHasARecipe(GameTestHelper helper) {
        RecipeManager recipes = helper.getLevel().getRecipeManager();
        List<String> problems = new ArrayList<>();
        List<TaczEntry> entries = TaczCatalog.entries();
        for (TaczEntry entry : entries) {
            Recipe<?> recipe = recipes.byKey(RecipeGenerator.idFor(entry)).map(RecipeHolder::value).orElse(null);
            if (recipe == null) {
                problems.add(entry + " has no recipe");
            } else if (!entry.equals(TaczEntry.of(recipe.getResultItem(helper.getLevel().registryAccess())))) {
                problems.add(entry + " has a recipe for something else");
            } else if (recipe.getIngredients().isEmpty() || recipe.getIngredients().stream().anyMatch(Ingredient::hasNoItems)) {
                problems.add(entry + " has a missing ingredient");
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " problems: " + problems);
        CreateCraftTacz.LOGGER.info("Checked the recipes of {} TaCZ items: {}", entries.size(), entries.stream()
                .collect(Collectors.groupingBy(entry -> entry.id().getNamespace() + " " + entry.kind().getSerializedName(),
                        TreeMap::new, Collectors.counting())));
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void costsAreTheOnesOfTheGunsmithTable(GameTestHelper helper) {
        GunsmithAssemblyRecipe ak47 = (GunsmithAssemblyRecipe) recipe(helper, GunsmithAssemblyRecipe.idFor(Machines.gun("tacz:ak47")));
        helper.assertValueEqual(needed(ak47.ingredients(), Items.IRON_INGOT), 38, "iron ingots");
        helper.assertValueEqual(needed(ak47.ingredients(), Items.LAPIS_LAZULI), 6, "lapis lazuli");
        helper.assertValueEqual(needed(ak47.ingredients(), Items.OAK_LOG), 10, "logs");
        helper.succeed();
    }

    /** The "testpack" in the test resources is a little gun pack in the format of Minecraft 1.20.1. */
    @GameTest(template = "empty")
    public static void oldGunPacksAreUnderstood(GameTestHelper helper) {
        Recipe<?> gunsmithTable = recipe(helper, AmmoMixingRecipe.idFor(Machines.ammo("testpack:old_format")));
        helper.assertValueEqual(gunsmithTable.getIngredients().stream()
                .filter(ingredient -> ingredient.test(new ItemStack(Items.GOLD_INGOT))).count(), 3L, "gold ingots");
        helper.assertValueEqual(gunsmithTable.getIngredients().stream()
                .filter(ingredient -> ingredient.test(Machines.ammo("testpack:material").createStack(null))).count(), 2L, "material");
        helper.assertValueEqual(gunsmithTable.getResultItem(helper.getLevel().registryAccess()).getCount(), 20, "ammo made");

        Recipe<?> craftingTable = recipe(helper, AmmoMixingRecipe.idFor(Machines.ammo("testpack:material")));
        helper.assertValueEqual(craftingTable.getIngredients().stream()
                .filter(ingredient -> ingredient.test(new ItemStack(Items.IRON_INGOT))).count(), 2L, "iron ingots");
        helper.assertValueEqual(craftingTable.getResultItem(helper.getLevel().registryAccess()).getCount(), 2, "material made");

        Recipe<?> fallback = recipe(helper, AmmoMixingRecipe.idFor(Machines.ammo("testpack:no_recipe")));
        helper.assertTrue(fallback.getIngredients().stream()
                .anyMatch(ingredient -> ingredient.test(new ItemStack(Items.GUNPOWDER))), "standard ammo needs gunpowder");
        helper.succeed();
    }

    /** Pack makers can replace a generated recipe with their own file. The stock uses the example of the README. */
    @GameTest(template = "empty")
    public static void dataPacksCanReplaceRecipes(GameTestHelper helper) {
        GunsmithAssemblyRecipe stock = (GunsmithAssemblyRecipe) recipe(helper,
                GunsmithAssemblyRecipe.idFor(Machines.attachment("tacz:stock_psg")));
        helper.assertValueEqual(needed(stock.ingredients(), Items.IRON_INGOT), 20, "iron ingots for the stock");
        helper.assertValueEqual(needed(stock.ingredients(), AllItems.PRECISION_MECHANISM.get()), 1, "mechanisms for the stock");
        Recipe<?> ammo = recipe(helper, AmmoMixingRecipe.idFor(Machines.ammo("testpack:custom_recipe")));
        helper.assertTrue(ammo.getIngredients().stream()
                .anyMatch(ingredient -> ingredient.test(new ItemStack(Items.FLINT))), "flint for the ammo");
        // A new gunsmith table recipe comes before the one of the old gun pack
        Recipe<?> newer = recipe(helper, AmmoMixingRecipe.idFor(Machines.ammo("testpack:both_formats")));
        helper.assertTrue(newer.getIngredients().stream()
                .allMatch(ingredient -> ingredient.test(new ItemStack(Items.EMERALD))), "emeralds for the ammo");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void batchesFitIntoABasin(GameTestHelper helper) {
        // Fits as it is
        assertBatch(helper, BasinBatch.fit(cost(18, 15, 6, 18), 60), 18, 15, 6, 18);
        // 100 finished rounds do not fit on one stack: exactly half
        assertBatch(helper, BasinBatch.fit(cost(100, 10, 2), 60), 50, 5, 1);
        // 110 ingots do not fit: half, with the single blaze rod rounded up
        assertBatch(helper, BasinBatch.fit(cost(24, 110, 20, 12, 1), 60), 12, 55, 10, 6, 1);
        // Nothing left to divide: the cost is capped
        assertBatch(helper, BasinBatch.fit(cost(1, 100), 60), 1, 64);
        helper.succeed();
    }

    /** One popular gun pack has an ammo with a stack size of 160. Minecraft fails to save anything that contains it. */
    @GameTest(template = "empty")
    public static void everyAmmoCanBeSaved(GameTestHelper helper) {
        for (TaczEntry entry : TaczCatalog.entries()) {
            if (entry.kind() == TaczKind.AMMO) {
                ItemStack ammo = entry.createStack(null);
                helper.assertTrue(ItemStack.CODEC.encodeStart(helper.getLevel().registryAccess()
                        .createSerializationContext(NbtOps.INSTANCE), ammo).isSuccess(), entry + " cannot be saved");
            }
        }
        helper.succeed();
    }

    /** Servers send all recipes to the players. They have to arrive complete. */
    @GameTest(template = "empty")
    public static void recipesSurviveTheNetwork(GameTestHelper helper) {
        int checked = 0;
        for (RecipeHolder<?> recipe : helper.getLevel().getRecipeManager().getRecipes()) {
            if (recipe.value().getType() == Registration.AMMO_MIXING.get() || recipe.value().getType() == Registration.GUNSMITH_ASSEMBLY.get()) {
                RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                RecipeHolder.STREAM_CODEC.encode(buffer, recipe);
                Recipe<?> received = RecipeHolder.STREAM_CODEC.decode(buffer).value();
                helper.assertTrue(received.getClass() == recipe.value().getClass() && buffer.readableBytes() == 0
                        && items(received).equals(items(recipe.value()))
                        && ItemStack.matches(received.getResultItem(helper.getLevel().registryAccess()),
                        recipe.value().getResultItem(helper.getLevel().registryAccess())), recipe.id() + " changed on the way");
                checked++;
            }
        }
        helper.assertTrue(checked > 100, "only " + checked + " recipes");
        helper.succeed();
    }

    /** What can be used for each ingredient, with the alternatives. */
    private static List<List<String>> items(Recipe<?> recipe) {
        return recipe.getIngredients().stream().map(ingredient -> Arrays.stream(ingredient.getItems())
                .map(item -> item + " " + item.getComponentsPatch()).toList()).toList();
    }

    private static Recipe<?> recipe(GameTestHelper helper, ResourceLocation id) {
        Recipe<?> recipe = helper.getLevel().getRecipeManager().byKey(id).map(RecipeHolder::value).orElse(null);
        helper.assertTrue(recipe != null, "Missing recipe " + id);
        return recipe;
    }

    private static int needed(List<SizedIngredient> ingredients, Item item) {
        return ingredients.stream().filter(ingredient -> ingredient.ingredient().test(new ItemStack(item)))
                .mapToInt(SizedIngredient::count).sum();
    }

    private static Cost cost(int makes, int... counts) {
        Material iron = new Material("iron_ingot", Ingredient.of(Items.IRON_INGOT));
        return new Cost(Arrays.stream(counts).mapToObj(count -> new Part(count, List.of(iron))).toList(), makes);
    }

    private static void assertBatch(GameTestHelper helper, Cost batch, int makes, int... counts) {
        helper.assertValueEqual(batch.makes(), makes, "ammo per batch");
        helper.assertValueEqual(batch.parts().stream().map(Part::count).toList(), Arrays.stream(counts).boxed().toList(), "ingredients per batch");
    }
}
