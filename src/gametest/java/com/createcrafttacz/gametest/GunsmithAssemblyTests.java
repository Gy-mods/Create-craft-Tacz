package com.createcrafttacz.gametest;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.Registration;
import com.createcrafttacz.assembly.AssemblyProgress;
import com.createcrafttacz.assembly.GunsmithAssembly;
import com.createcrafttacz.filter.GunsmithSelection;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.AllDataComponents;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.InvWrapper;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

@GameTestHolder(CreateCraftTacz.MOD_ID)
@PrefixGameTestTemplate(false)
public final class GunsmithAssemblyTests {
    private static final BlockPos DEPOT = new BlockPos(3, 1, 3);
    private static final BlockPos DEPLOYER = DEPOT.above(2);
    private static final TaczEntry AK47 = Machines.gun("tacz:ak47");

    private GunsmithAssemblyTests() {
    }

    /** The whole machine: a hopper with mixed ingredients feeds the deployer, which builds one AK-47 after the other. */
    @GameTest(template = "empty", timeoutTicks = 2400)
    public static void hopperFedDeployerBuildsGuns(GameTestHelper helper) {
        Machines.deployerOverDepot(helper, DEPOT);
        ItemStack filter = Machines.filterWith(AK47);
        Machines.putOnDepot(helper, DEPOT, filter.copy());
        helper.setBlock(DEPLOYER.above(), Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        IItemHandler hopper = Machines.items(helper, DEPLOYER.above());
        // Two guns need 76 iron ingots, 12 lapis lazuli and 20 logs. Iron first and plenty of it, to provoke a jam.
        Machines.insert(helper, hopper, Items.IRON_INGOT, 128);
        Machines.insert(helper, hopper, Items.LAPIS_LAZULI, 12);
        Machines.insert(helper, hopper, Items.OAK_LOG, 20);
        IItemHandler depot = Machines.items(helper, DEPOT);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(Machines.count(depot, AK47), 2, "AK-47s on the depot");
            ItemStack left = Machines.onDepot(helper, DEPOT);
            helper.assertValueEqual(left.get(Registration.SELECTION), filter.get(Registration.SELECTION), "filter settings");
            helper.assertValueEqual(left.getCount(), 1, "filters on the depot");
        });
    }

    /** A mechanical arm with a full stack of every ingredient in reach only carries over what is missing. */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void mechanicalArmFeedsTheDeployer(GameTestHelper helper) {
        Machines.deployerOverDepot(helper, DEPOT);
        Machines.putOnDepot(helper, DEPOT, Machines.filterWith(AK47));
        BlockPos iron = new BlockPos(6, 1, 5);
        BlockPos lapis = new BlockPos(7, 1, 5);
        BlockPos logs = new BlockPos(8, 1, 5);
        for (BlockPos input : List.of(iron, lapis, logs)) {
            helper.setBlock(input, AllBlocks.DEPOT.getDefaultState());
        }
        Machines.putOnDepot(helper, iron, new ItemStack(Items.IRON_INGOT, 64));
        Machines.putOnDepot(helper, lapis, new ItemStack(Items.LAPIS_LAZULI, 64));
        Machines.putOnDepot(helper, logs, new ItemStack(Items.OAK_LOG, 64));
        Machines.arm(helper, new BlockPos(6, 1, 3), DEPLOYER, iron, lapis, logs);
        helper.succeedWhen(() -> {
            helper.assertValueEqual(Machines.count(Machines.items(helper, DEPOT), AK47), 1, "AK-47s on the depot");
            helper.assertTrue(Machines.onDepot(helper, DEPOT).is(Registration.GUNSMITH_FILTER.get()), "the filter is still there");
        });
    }

    /** A player can also hand over whole stacks. The deployer takes what it needs in one hit and keeps the rest. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void deployerTakesOnlyWhatIsMissing(GameTestHelper helper) {
        DeployerBlockEntity deployer = Machines.deployerOverDepot(helper, DEPOT);
        Machines.putOnDepot(helper, DEPOT, Machines.filterWith(AK47));
        helper.startSequence()
                .thenExecuteAfter(5, () -> Machines.give(deployer, new ItemStack(Items.IRON_INGOT, 64)))
                .thenWaitUntil(() -> helper.assertValueEqual(Machines.held(deployer).getCount(), 26, "iron left in the hand"))
                .thenExecute(() -> Machines.give(deployer, new ItemStack(Items.SPRUCE_LOG, 10)))
                .thenWaitUntil(() -> helper.assertTrue(Machines.held(deployer).isEmpty(), "logs are used up"))
                .thenExecute(() -> {
                    AssemblyProgress progress = Machines.onDepot(helper, DEPOT).get(Registration.ASSEMBLY_PROGRESS);
                    helper.assertTrue(progress != null && progress.parts().size() == 2, "progress is saved on the filter");
                    Machines.give(deployer, new ItemStack(Items.LAPIS_LAZULI, 6));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(
                        Machines.count(Machines.items(helper, DEPOT), AK47), 1, "AK-47s on the depot"))
                .thenExecute(() -> helper.assertFalse(
                        Machines.onDepot(helper, DEPOT).has(Registration.ASSEMBLY_PROGRESS), "progress starts over"))
                .thenSucceed();
    }

    /** Funnels and hoppers below the depot may take the gun, but not the filter. */
    @GameTest(template = "empty", timeoutTicks = 100)
    public static void filterStaysOnTheDepot(GameTestHelper helper) {
        Machines.deployerOverDepot(helper, DEPOT);
        IItemHandler depot = Machines.items(helper, DEPOT);
        Machines.putOnDepot(helper, DEPOT, Machines.filterWith(AK47));
        helper.assertTrue(depot.extractItem(0, 1, false).isEmpty(), "a blueprint cannot be pulled off the depot");
        Machines.putOnDepot(helper, DEPOT, Machines.filterWith(AK47, Machines.ammo("tacz:9mm")));
        helper.assertFalse(depot.extractItem(0, 1, false).isEmpty(), "any other filter can");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void onlyOneEnabledGunOrAttachmentWorks(GameTestHelper helper) {
        ItemStack denyList = Machines.filterWith(AK47);
        denyList.set(AllDataComponents.FILTER_ITEMS_BLACKLIST, true);
        helper.assertTrue(GunsmithAssembly.recipeFor(helper.getLevel(), Machines.filterWith(AK47)) != null, "one gun");
        helper.assertTrue(GunsmithAssembly.recipeFor(helper.getLevel(),
                Machines.filterWith(Machines.attachment("tacz:grip_magpul_afg_2"))) != null, "one attachment");
        helper.assertTrue(GunsmithAssembly.recipeFor(helper.getLevel(), Machines.filterWith()) == null, "nothing enabled");
        helper.assertTrue(GunsmithAssembly.recipeFor(helper.getLevel(),
                Machines.filterWith(AK47, Machines.gun("tacz:m4a1"))) == null, "two guns");
        helper.assertTrue(GunsmithAssembly.recipeFor(helper.getLevel(), Machines.filterWith(Machines.ammo("tacz:9mm"))) == null, "ammo");
        helper.assertTrue(GunsmithAssembly.recipeFor(helper.getLevel(), denyList) == null, "deny-list");
        helper.succeed();
    }

    /** With eight guns waiting on the depot there is no room for a ninth, so the deployer has to stop. */
    @GameTest(template = "empty", timeoutTicks = 400)
    public static void fullDepotStopsTheDeployer(GameTestHelper helper) {
        TaczEntry grip = Machines.attachment("tacz:grip_magpul_afg_2");
        DeployerBlockEntity deployer = Machines.deployerOverDepot(helper, DEPOT);
        Machines.putOnDepot(helper, DEPOT, Machines.filterWith(grip));
        GunsmithAssemblyRecipe recipe = GunsmithAssembly.recipeFor(helper.getLevel(), Machines.filterWith(grip)).value();
        // Always hand the deployer the next ingredient it needs
        helper.onEachTick(() -> {
            ItemStack filter = Machines.onDepot(helper, DEPOT);
            if (deployer.getPlayer() != null && GunsmithAssembly.missing(recipe, filter, Machines.held(deployer)) == 0) {
                recipe.ingredients().stream().map(ingredient -> ingredient.getItems()[0])
                        .filter(item -> GunsmithAssembly.missing(recipe, filter, item) > 0)
                        .findFirst().ifPresent(item -> Machines.give(deployer, item));
            }
        });
        helper.runAfterDelay(350, () -> {
            helper.assertValueEqual(Machines.count(Machines.items(helper, DEPOT), grip), 8, "grips on the depot");
            helper.assertTrue(helper.getEntities(EntityType.ITEM, DEPOT, 4).isEmpty(), "nothing was dropped");
            helper.succeed();
        });
    }

    /** An assembly line: the filter rides along a belt below three deployers, each with its own ingredient. */
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void assemblyLineOnABelt(GameTestHelper helper) {
        Machines.belt(helper, new BlockPos(1, 1, 3), new BlockPos(9, 1, 3));
        DeployerBlockEntity iron = Machines.deployer(helper, new BlockPos(3, 3, 3));
        DeployerBlockEntity lapis = Machines.deployer(helper, new BlockPos(5, 3, 3));
        DeployerBlockEntity logs = Machines.deployer(helper, new BlockPos(7, 3, 3));
        // Both fall off the end of the belt, one after the other
        Set<String> arrived = new HashSet<>();
        helper.onEachTick(() -> helper.getEntities(EntityType.ITEM).forEach(dropped -> {
            if (AK47.equals(TaczEntry.of(dropped.getItem()))) {
                arrived.add("gun");
            } else if (dropped.getItem().is(Registration.GUNSMITH_FILTER.get())) {
                arrived.add("filter");
            }
        }));
        helper.startSequence()
                .thenExecuteAfter(10, () -> {
                    Machines.give(iron, new ItemStack(Items.IRON_INGOT, 64));
                    Machines.give(lapis, new ItemStack(Items.LAPIS_LAZULI, 64));
                    Machines.give(logs, new ItemStack(Items.OAK_LOG, 64));
                    Machines.insert(helper, Machines.items(helper, new BlockPos(1, 1, 3)), Machines.filterWith(AK47));
                })
                .thenWaitUntil(() -> helper.assertValueEqual(arrived, Set.of("gun", "filter"), "items at the end of the belt"))
                .thenExecute(() -> {
                    helper.assertValueEqual(Machines.held(iron).getCount(), 26, "iron ingots left");
                    helper.assertValueEqual(Machines.held(lapis).getCount(), 58, "lapis lazuli left");
                })
                .thenSucceed();
    }

    /** Picking up a half-finished blueprint returns the parts. */
    @GameTest(template = "empty")
    public static void partsAreHandedBack(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack filter = Machines.filterWith(AK47);
        filter.set(Registration.ASSEMBLY_PROGRESS, AssemblyProgress.EMPTY
                .with(0, new ItemStack(Items.IRON_INGOT), 70)
                .with(0, new ItemStack(Items.IRON_INGOT), 30)
                .with(1, new ItemStack(Items.LAPIS_LAZULI), 3));
        player.getInventory().setItem(0, filter);
        filter.inventoryTick(helper.getLevel(), player, 0, true);
        InvWrapper inventory = new InvWrapper(player.getInventory());
        helper.assertValueEqual(Machines.count(inventory, Items.IRON_INGOT), 100, "iron ingots returned");
        helper.assertValueEqual(Machines.count(inventory, Items.LAPIS_LAZULI), 3, "lapis lazuli returned");
        helper.assertFalse(filter.has(Registration.ASSEMBLY_PROGRESS), "progress is cleared");
        helper.assertValueEqual(filter.get(Registration.SELECTION), GunsmithSelection.of(List.of(AK47)), "settings are kept");
        helper.succeed();
    }

    /** Progress has to survive a server restart, even when a recipe needs more of an item than a stack can hold. */
    @GameTest(template = "empty")
    public static void progressIsSaved(GameTestHelper helper) {
        BlockPos pos = new BlockPos(1, 1, 1);
        helper.setBlock(pos, AllBlocks.DEPOT.getDefaultState());
        ItemStack filter = Machines.filterWith(AK47, Machines.ammo("tacz:9mm"));
        filter.set(Registration.ASSEMBLY_PROGRESS, AssemblyProgress.EMPTY.with(0, new ItemStack(Items.IRON_INGOT), 900));
        Machines.putOnDepot(helper, pos, filter.copy());
        DepotBlockEntity depot = helper.getBlockEntity(pos);
        CompoundTag saved = depot.saveWithFullMetadata(helper.getLevel().registryAccess());
        Machines.putOnDepot(helper, pos, ItemStack.EMPTY);
        depot.loadWithComponents(saved, helper.getLevel().registryAccess());
        helper.assertTrue(ItemStack.matches(Machines.onDepot(helper, pos), filter), "the filter is loaded unchanged");
        helper.succeed();
    }
}
