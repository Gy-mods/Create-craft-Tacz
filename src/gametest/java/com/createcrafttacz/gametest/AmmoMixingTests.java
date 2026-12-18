package com.createcrafttacz.gametest;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.recipe.AmmoMixingRecipe;
import com.createcrafttacz.Registration;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.basin.BasinRecipe;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.ArrayList;
import java.util.List;

@GameTestHolder(CreateCraftTacz.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AmmoMixingTests {
    private static final BlockPos LEFT = new BlockPos(1, 1, 1);
    private static final BlockPos RIGHT = new BlockPos(6, 1, 6);

    private AmmoMixingTests() {
    }

    /** 9mm and .45 ACP both need 10 copper ingots and 2 gunpowder, so only the filter can tell them apart. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void filterDecidesWhichAmmoIsMade(GameTestHelper helper) {
        IItemHandler left = basinWithCopperAndGunpowder(helper, LEFT, true, Machines.filterWith(Machines.ammo("tacz:9mm")));
        IItemHandler right = basinWithCopperAndGunpowder(helper, RIGHT, true, Machines.filterWith(Machines.ammo("tacz:45acp")));
        helper.succeedWhen(() -> {
            helper.assertValueEqual(Machines.count(left, Machines.ammo("tacz:9mm")), 50, "9mm in the left basin");
            helper.assertValueEqual(Machines.count(right, Machines.ammo("tacz:45acp")), 30, ".45 ACP in the right basin");
            helper.assertValueEqual(Machines.count(left, Items.COPPER_INGOT), 0, "copper left over");
            helper.assertValueEqual(Machines.count(left, Items.GUNPOWDER), 0, "gunpowder left over");
        });
    }

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void nothingHappensWithoutFilterOrHeat(GameTestHelper helper) {
        IItemHandler noFilter = basinWithCopperAndGunpowder(helper, LEFT, true, ItemStack.EMPTY);
        IItemHandler noHeat = basinWithCopperAndGunpowder(helper, RIGHT, false, Machines.filterWith(Machines.ammo("tacz:9mm")));
        helper.runAfterDelay(300, () -> {
            helper.assertValueEqual(Machines.count(noFilter, Items.COPPER_INGOT), 10, "copper in the basin without filter");
            helper.assertValueEqual(Machines.count(noHeat, Items.COPPER_INGOT), 10, "copper in the basin without heat");
            helper.succeed();
        });
    }

    /** Guns and attachments in the filter do not matter to the mixer. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void gunsInTheFilterAreIgnored(GameTestHelper helper) {
        IItemHandler basin = basinWithCopperAndGunpowder(helper, LEFT, true,
                Machines.filterWith(Machines.gun("tacz:ak47"), Machines.ammo("tacz:9mm")));
        helper.succeedWhen(() -> helper.assertValueEqual(
                Machines.count(basin, Machines.ammo("tacz:9mm")), 50, "9mm in the basin"));
    }

    /** The gunsmith table wants 110 copper ingots for .50 BMG, more than fits into a basin. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void bigRecipesAreHalved(GameTestHelper helper) {
        BasinBlockEntity basin = Machines.mixer(helper, LEFT, true);
        basin.getFilter().setFilter(Machines.filterWith(Machines.ammo("tacz:50bmg")));
        IItemHandler items = Machines.items(helper, LEFT.above());
        Machines.insert(helper, items, Items.COPPER_INGOT, 55);
        Machines.insert(helper, items, Items.GUNPOWDER, 10);
        Machines.insert(helper, items, Items.LAPIS_LAZULI, 6);
        Machines.insert(helper, items, Items.BLAZE_ROD, 1);
        helper.succeedWhen(() -> helper.assertValueEqual(
                Machines.count(items, Machines.ammo("tacz:50bmg")), 12, ".50 BMG in the basin"));
    }

    /** Puts the ingredients of every ammo recipe, those of all installed gun packs included, into a real basin. */
    @GameTest(template = "empty")
    public static void everyAmmoRecipeWorksInABasin(GameTestHelper helper) {
        BasinBlockEntity basin = Machines.mixer(helper, LEFT, true);
        IItemHandler items = Machines.items(helper, LEFT.above());
        List<String> problems = new ArrayList<>();
        List<RecipeHolder<AmmoMixingRecipe>> recipes =
                helper.getLevel().getRecipeManager().getAllRecipesFor(Registration.AMMO_MIXING.get());
        for (RecipeHolder<AmmoMixingRecipe> recipe : recipes) {
            basin.getInputInventory().clearContent();
            basin.getOutputInventory().clearContent();
            for (Ingredient ingredient : recipe.value().getIngredients()) {
                basin.getInputInventory().insertItem(firstSlotFor(items, ingredient.getItems()[0]),
                        ingredient.getItems()[0].copyWithCount(1), false);
            }
            ItemStack result = recipe.value().getRollableResults().getFirst().getStack();
            TaczEntry ammo = TaczEntry.of(result);
            basin.getFilter().setFilter(Machines.filterWith(ammo));
            if (!BasinRecipe.match(basin, recipe.value()) || !BasinRecipe.apply(basin, recipe.value())) {
                problems.add(recipe.id() + " does not run");
            } else if (Machines.count(items, ammo) != result.getCount()) {
                problems.add(recipe.id() + " made " + Machines.count(items, ammo) + " instead of " + result.getCount());
            } else if (!basin.getInputInventory().isEmpty()) {
                problems.add(recipe.id() + " left something over");
            }
        }
        helper.assertTrue(problems.isEmpty(), problems.size() + " problems: " + problems);
        CreateCraftTacz.LOGGER.info("Checked {} ammo recipes in a basin", recipes.size());
        helper.succeed();
    }

    private static int firstSlotFor(IItemHandler basin, ItemStack stack) {
        for (int slot = 0; slot < 9; slot++) {
            if (ItemStack.isSameItemSameComponents(basin.getStackInSlot(slot), stack)) {
                return slot;
            }
        }
        for (int slot = 0; slot < 9; slot++) {
            if (basin.getStackInSlot(slot).isEmpty()) {
                return slot;
            }
        }
        return 0;
    }

    private static IItemHandler basinWithCopperAndGunpowder(GameTestHelper helper, BlockPos base, boolean heated, ItemStack filter) {
        BasinBlockEntity basin = Machines.mixer(helper, base, heated);
        basin.getFilter().setFilter(filter);
        IItemHandler items = Machines.items(helper, base.above());
        Machines.insert(helper, items, Items.COPPER_INGOT, 10);
        Machines.insert(helper, items, Items.GUNPOWDER, 2);
        return items;
    }
}
