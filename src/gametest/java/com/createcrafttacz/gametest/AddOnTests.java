package com.createcrafttacz.gametest;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.assembly.GunsmithAssembly;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.createcrafttacz.tacz.TaczCatalog;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.mojang.serialization.JsonOps;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Works together with add-ons of TaCZ and Create. Without the add-on there is nothing to test, so these tests succeed.
 * LesRaisins Tactical Equipments is part of the development environment; other mods go into run-gametest/mods.
 */
@GameTestHolder(CreateCraftTacz.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AddOnTests {
    private static final BlockPos DEPOT = new BlockPos(3, 1, 3);

    private AddOnTests() {
    }

    /** Every melee weapon, throwable and consumable can be told apart, saved in a filter and found again. */
    @GameTest(template = "empty")
    public static void equipmentIsInTheCatalog(GameTestHelper helper) {
        List<TaczEntry> equipment = TaczCatalog.entries().stream().filter(entry -> entry.kind().ordinal() > TaczKind.AMMO.ordinal()).toList();
        helper.assertValueEqual(!equipment.isEmpty(), ModList.get().isLoaded("lrtactical"), "equipment in the catalog");
        for (TaczEntry entry : equipment) {
            ItemStack stack = entry.createStack(helper.getLevel().registryAccess());
            helper.assertValueEqual(TaczEntry.of(stack), entry, "entry of its own item");
            helper.assertTrue(entry.ingredient().test(stack), entry + " fits its own ingredient");
            helper.assertValueEqual(TaczEntry.CODEC.encodeStart(JsonOps.INSTANCE, entry)
                    .flatMap(json -> TaczEntry.CODEC.parse(JsonOps.INSTANCE, json)).getOrThrow(), entry, "saved entry");
            helper.assertTrue(equipment.stream().filter(other -> other.ingredient().test(stack)).count() == 1, entry + " is no other item");
        }
        helper.succeed();
    }

    /** Builds one of everything, some of it several times at once, and checks that nothing gets lost. */
    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void deployerBuildsEquipment(GameTestHelper helper) {
        DeployerBlockEntity deployer = Machines.deployerOverDepot(helper, DEPOT);
        // The ones that make the most separate items, and one of each kind
        List<TaczEntry> all = TaczCatalog.entries().stream().filter(entry -> entry.kind().ordinal() > TaczKind.AMMO.ordinal()).toList();
        List<TaczEntry> chosen = Stream.concat(
                all.stream().sorted(Comparator.comparingInt(entry -> -stacks(recipe(helper, entry).result()))).limit(3),
                all.stream().filter(entry -> all.stream().filter(other -> other.kind() == entry.kind()).findFirst().orElseThrow().equals(entry)))
                .distinct().toList();
        IItemHandler depot = Machines.items(helper, DEPOT);
        int[] next = {0};
        helper.onEachTick(() -> {
            if (next[0] == chosen.size() || deployer.getPlayer() == null) {
                return;
            }
            TaczEntry entry = chosen.get(next[0]);
            GunsmithAssemblyRecipe recipe = recipe(helper, entry);
            if (Machines.count(depot, entry) > 0) {
                helper.assertValueEqual(Machines.count(depot, entry), recipe.result().getCount(), entry + " on the depot");
                for (int slot = 1; slot < depot.getSlots(); slot++) {
                    ItemStack made = depot.getStackInSlot(slot);
                    helper.assertTrue(made.getCount() <= made.getMaxStackSize(), entry + " is on a stack that is too high");
                    depot.extractItem(slot, 64, false);
                }
                next[0]++;
                Machines.putOnDepot(helper, DEPOT, ItemStack.EMPTY);
                return;
            }
            ItemStack filter = Machines.onDepot(helper, DEPOT);
            if (filter.isEmpty()) {
                Machines.putOnDepot(helper, DEPOT, Machines.filterWith(entry));
            } else if (GunsmithAssembly.missing(recipe, filter, Machines.held(deployer)) == 0) {
                recipe.ingredients().stream().map(ingredient -> ingredient.getItems()[0])
                        .filter(item -> GunsmithAssembly.missing(recipe, filter, item) > 0)
                        .findFirst().ifPresent(item -> Machines.give(deployer, item.copyWithCount(item.getMaxStackSize())));
            }
        });
        helper.succeedWhen(() -> {
            helper.assertValueEqual(next[0], chosen.size(), "items built of " + chosen);
            helper.assertTrue(helper.getEntities(EntityType.ITEM, DEPOT, 4).isEmpty(), "nothing was dropped");
        });
    }

    private static int stacks(ItemStack result) {
        return result.getCount() / result.getMaxStackSize();
    }

    private static GunsmithAssemblyRecipe recipe(GameTestHelper helper, TaczEntry entry) {
        return GunsmithAssembly.recipeFor(helper.getLevel(), Machines.filterWith(entry)).value();
    }

    /** The Golden Mixer of Create: Dreams & Desires. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void goldenMixerMakesAmmo(GameTestHelper helper) {
        ResourceLocation id = ResourceLocation.parse("dndesires:gold_mixer");
        if (!BuiltInRegistries.BLOCK.containsKey(id)) {
            helper.succeed();
            return;
        }
        BlockPos base = new BlockPos(1, 1, 1);
        BasinBlockEntity basin = Machines.mixer(helper, base, true, BuiltInRegistries.BLOCK.get(id).defaultBlockState());
        basin.getFilter().setFilter(Machines.filterWith(Machines.ammo("tacz:9mm")));
        IItemHandler items = Machines.items(helper, base.above());
        Machines.insert(helper, items, Items.COPPER_INGOT, 10);
        Machines.insert(helper, items, Items.GUNPOWDER, 2);
        helper.succeedWhen(() -> helper.assertValueEqual(Machines.count(items, Machines.ammo("tacz:9mm")), 50, "9mm in the basin"));
    }

    /** Create itself is enough for zinc and brass, the other alternatives come from add-ons of Create. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void mixerTakesAlternatives(GameTestHelper helper) {
        BlockPos base = new BlockPos(1, 1, 1);
        BasinBlockEntity basin = Machines.mixer(helper, base, true);
        basin.getFilter().setFilter(Machines.filterWith(Machines.ammo("tacz:9mm")));
        IItemHandler items = Machines.items(helper, base.above());
        Machines.insert(helper, items, Items.COPPER_INGOT, 3);
        Machines.insert(helper, items, AllItems.ZINC_INGOT.get(), 7);
        Machines.insert(helper, items, Items.GUNPOWDER, 2);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(Machines.count(items, Machines.ammo("tacz:9mm")), 50, "9mm in the basin");
            helper.assertValueEqual(Machines.count(items, AllItems.ZINC_INGOT.get()), 0, "zinc left over");
        });
    }

    /** Different alternatives can be mixed in one gun. */
    @GameTest(template = "empty", timeoutTicks = 600)
    public static void deployerTakesAlternatives(GameTestHelper helper) {
        TaczEntry entry = TaczCatalog.entries().stream().filter(candidate -> candidate.kind() == TaczKind.GUN)
                .filter(gun -> recipe(helper, gun).ingredients().stream().anyMatch(ingredient -> ingredient.count() > 1
                        && ingredient.ingredient().test(new ItemStack(Items.GOLD_INGOT)))).findFirst().orElseThrow();
        GunsmithAssemblyRecipe recipe = recipe(helper, entry);
        DeployerBlockEntity deployer = Machines.deployerOverDepot(helper, DEPOT);
        Machines.putOnDepot(helper, DEPOT, Machines.filterWith(entry));
        helper.onEachTick(() -> {
            ItemStack filter = Machines.onDepot(helper, DEPOT);
            if (deployer.getPlayer() == null || GunsmithAssembly.missing(recipe, filter, Machines.held(deployer)) > 0
                    || Machines.count(Machines.items(helper, DEPOT), entry) > 0) {
                return;
            }
            int gold = GunsmithAssembly.missing(recipe, filter, new ItemStack(Items.GOLD_INGOT));
            if (gold > 0) {
                Machines.give(deployer, new ItemStack(gold > 1 ? AllItems.BRASS_INGOT.get() : Items.GOLD_INGOT, 1));
            } else {
                recipe.ingredients().stream().map(ingredient -> ingredient.getItems()[ingredient.getItems().length - 1])
                        .filter(item -> GunsmithAssembly.missing(recipe, filter, item) > 0)
                        .findFirst().ifPresent(item -> Machines.give(deployer, item.copyWithCount(item.getMaxStackSize())));
            }
        });
        helper.succeedWhen(() -> helper.assertValueEqual(Machines.count(Machines.items(helper, DEPOT), entry), 1, entry + " on the depot"));
    }
}
