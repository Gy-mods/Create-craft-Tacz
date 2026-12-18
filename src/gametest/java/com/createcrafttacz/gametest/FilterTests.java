package com.createcrafttacz.gametest;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.Registration;
import com.createcrafttacz.filter.GunsmithFilterItem;
import com.createcrafttacz.filter.GunsmithFilterMenu;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.AllItems;
import com.simibubi.create.content.logistics.filter.FilterItemStack;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.init.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

@GameTestHolder(CreateCraftTacz.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FilterTests {
    private static final TaczEntry AK47 = Machines.gun("tacz:ak47");
    private static final TaczEntry M4A1 = Machines.gun("tacz:m4a1");

    private FilterTests() {
    }

    @GameTest(template = "empty")
    public static void allowAndDenyList(GameTestHelper helper) {
        ItemStack filter = Machines.filterWith(AK47);
        assertPasses(helper, filter, AK47.createStack(null), true);
        assertPasses(helper, filter, M4A1.createStack(null), false);
        assertPasses(helper, filter, new ItemStack(Items.DIRT), false);
        filter.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, true);
        assertPasses(helper, filter, AK47.createStack(null), false);
        assertPasses(helper, filter, M4A1.createStack(null), true);
        assertPasses(helper, filter, new ItemStack(Items.DIRT), true);
        helper.succeed();
    }

    /** All guns are the same Minecraft item, so even "ignore data" must look at the gun id. */
    @GameTest(template = "empty")
    public static void respectAndIgnoreData(GameTestHelper helper) {
        ItemStack loaded = AK47.createStack(null);
        ((IGun) loaded.getItem()).setCurrentAmmoCount(loaded, 12);
        ItemStack renamed = AK47.createStack(null);
        renamed.set(DataComponents.CUSTOM_NAME, Component.literal("Old friend"));
        ItemStack filter = Machines.filterWith(AK47);
        assertPasses(helper, filter, loaded, true);
        assertPasses(helper, filter, renamed, true);
        filter.set(AllDataComponents.FILTER_ITEMS_RESPECT_NBT, true);
        assertPasses(helper, filter, AK47.createStack(null), true);
        assertPasses(helper, filter, loaded, false);
        assertPasses(helper, filter, renamed, false);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void craftedFromIronAmmoBoxAndListFilter(GameTestHelper helper) {
        ItemStack gold = ammoBox();
        ((IAmmoBox) gold.getItem()).setAmmoLevel(gold, 1);
        ItemStack creative = ammoBox();
        ((IAmmoBox) creative.getItem()).setCreative(creative, false);
        ItemStack filled = ammoBox();
        ((IAmmoBox) filled.getItem()).setAmmoId(filled, ResourceLocation.parse("tacz:9mm"));
        ((IAmmoBox) filled.getItem()).setAmmoCount(filled, 30);
        ItemStack usedAndEmptied = filled.copy();
        ((IAmmoBox) usedAndEmptied.getItem()).setAmmoCount(usedAndEmptied, 0);

        helper.assertTrue(craft(helper, ammoBox()).is(Registration.GUNSMITH_FILTER.get()), "iron ammo box works");
        helper.assertTrue(craft(helper, usedAndEmptied).is(Registration.GUNSMITH_FILTER.get()), "emptied iron ammo box works");
        helper.assertTrue(craft(helper, gold).isEmpty(), "gold ammo box does not work");
        helper.assertTrue(craft(helper, creative).isEmpty(), "creative ammo box does not work");
        helper.assertTrue(craft(helper, filled).isEmpty(), "ammo box with ammo in it does not work");
        helper.succeed();
    }

    /** Opens the filter's menu, changes everything and closes it again. */
    @GameTest(template = "empty")
    public static void menuSavesToTheItem(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack filter = Machines.filterWith(AK47);
        player.getInventory().setItem(0, filter);

        GunsmithFilterMenu menu = new GunsmithFilterMenu(1, player.getInventory(), filter);
        helper.assertTrue(menu.isEnabled(AK47) && !menu.isEnabled(M4A1), "the menu shows the saved selection");
        menu.setEnabled(AK47, false);
        menu.setEnabled(M4A1, true);
        menu.setMode(true, true);
        menu.removed(player);
        helper.assertValueEqual(filter.get(Registration.SELECTION), Machines.filterWith(M4A1).get(Registration.SELECTION), "selection");
        helper.assertValueEqual(filter.get(AllDataComponents.FILTER_ITEMS_BLACKLIST), true, "deny-list");
        helper.assertValueEqual(filter.get(AllDataComponents.FILTER_ITEMS_RESPECT_NBT), true, "respect data");

        menu = new GunsmithFilterMenu(2, player.getInventory(), filter);
        menu.clearContents();
        menu.setMode(false, false);
        menu.removed(player);
        helper.assertTrue(filter.isComponentsPatchEmpty(), "a cleared filter is like new");
        helper.succeed();
    }

    /** A gun pack can be removed while one of its guns is still selected. It must not block the filter. */
    @GameTest(template = "empty")
    public static void entriesOfRemovedPacksDoNotCount(GameTestHelper helper) {
        ItemStack filter = Machines.filterWith(AK47, Machines.gun("removed_pack:old_gun"));
        helper.assertValueEqual(GunsmithFilterItem.blueprint(filter), AK47, "blueprint");
        helper.assertTrue(Machines.gun("removed_pack:old_gun").createStack(null).isEmpty(), "no item for a missing gun");
        helper.succeed();
    }

    private static void assertPasses(GameTestHelper helper, ItemStack filter, ItemStack item, boolean expected) {
        helper.assertValueEqual(FilterItemStack.of(filter.copy()).test(helper.getLevel(), item), expected, "filter result for " + item);
    }

    private static ItemStack ammoBox() {
        ItemStack box = ModItems.AMMO_BOX.get().getDefaultInstance();
        return ((IAmmoBox) box.getItem()).setAmmoLevel(box, 0);
    }

    private static ItemStack craft(GameTestHelper helper, ItemStack box) {
        CraftingInput grid = CraftingInput.of(2, 1, List.of(box, AllItems.FILTER.asStack()));
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, grid, helper.getLevel())
                .map(recipe -> recipe.value().assemble(grid, helper.getLevel().registryAccess())).orElse(ItemStack.EMPTY);
    }
}
