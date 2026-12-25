package com.createcrafttacz.gametest;

import com.createcrafttacz.Registration;
import com.createcrafttacz.filter.GunsmithSelection;
import com.createcrafttacz.tacz.TaczEntry;
import com.createcrafttacz.tacz.TaczKind;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.kinetics.base.DirectionalKineticBlock;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.deployer.DeployerBlock;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ICogWheel;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.processing.basin.BasinBlockEntity;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

import java.util.List;

/** Builds the Create setups the tests run on. */
final class Machines {
    private Machines() {
    }

    static TaczEntry gun(String id) {
        return new TaczEntry(TaczKind.GUN, ResourceLocation.parse(id));
    }

    static TaczEntry attachment(String id) {
        return new TaczEntry(TaczKind.ATTACHMENT, ResourceLocation.parse(id));
    }

    static TaczEntry ammo(String id) {
        return new TaczEntry(TaczKind.AMMO, ResourceLocation.parse(id));
    }

    static ItemStack filterWith(TaczEntry... enabled) {
        ItemStack filter = new ItemStack(Registration.GUNSMITH_FILTER.get());
        filter.set(Registration.SELECTION, GunsmithSelection.of(List.of(enabled)));
        return filter;
    }

    /** A basin on a blaze burner with a running mixer on top. The basin is one block above {@code base}. */
    static BasinBlockEntity mixer(GameTestHelper helper, BlockPos base, boolean heated) {
        return mixer(helper, base, heated, AllBlocks.MECHANICAL_MIXER.getDefaultState());
    }

    static BasinBlockEntity mixer(GameTestHelper helper, BlockPos base, boolean heated, BlockState mixer) {
        helper.setBlock(base, AllBlocks.BLAZE_BURNER.getDefaultState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.SMOULDERING));
        if (heated) {
            BlockPos burner = helper.absolutePos(base);
            BlazeBurnerBlock.tryInsert(helper.getLevel().getBlockState(burner), helper.getLevel(), burner,
                    new ItemStack(Items.COAL_BLOCK), false, false, false);
        }
        helper.setBlock(base.above(), AllBlocks.BASIN.getDefaultState());
        helper.setBlock(base.above(3), mixer);
        // Large cogwheels, like the one of a Golden Mixer, only turn small ones that are diagonal to them
        BlockPos cogwheel = ICogWheel.isLargeCog(mixer) ? base.above(3).east().south() : base.above(3).east();
        helper.setBlock(cogwheel, AllBlocks.COGWHEEL.getDefaultState());
        motor(helper, cogwheel.below(), Direction.UP, 256);
        return helper.getBlockEntity(base.above());
    }

    /** A running deployer pointing down at a depot at {@code base}. */
    static DeployerBlockEntity deployerOverDepot(GameTestHelper helper, BlockPos base) {
        helper.setBlock(base, AllBlocks.DEPOT.getDefaultState());
        return deployer(helper, base.above(2));
    }

    /** A running deployer pointing down. Its motor is on the south side. */
    static DeployerBlockEntity deployer(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, AllBlocks.DEPLOYER.getDefaultState()
                .setValue(DirectionalKineticBlock.FACING, Direction.DOWN)
                .setValue(DeployerBlock.AXIS_ALONG_FIRST_COORDINATE, false));
        motor(helper, pos.south(), Direction.NORTH, 256);
        return helper.getBlockEntity(pos);
    }

    /** A running belt from west to east. */
    static void belt(GameTestHelper helper, BlockPos start, BlockPos end) {
        for (BlockPos shaft : List.of(start, end)) {
            helper.setBlock(shaft, AllBlocks.SHAFT.getDefaultState().setValue(ShaftBlock.AXIS, Direction.Axis.Z));
        }
        BeltConnectorItem.createBelts(helper.getLevel(), helper.absolutePos(start), helper.absolutePos(end));
        motor(helper, start.south(), Direction.NORTH, 64);
    }

    /** A running mechanical arm that carries items from the inputs to the output. */
    static void arm(GameTestHelper helper, BlockPos pos, BlockPos output, BlockPos... inputs) {
        helper.setBlock(pos, AllBlocks.MECHANICAL_ARM.getDefaultState());
        helper.setBlock(pos.east(), AllBlocks.COGWHEEL.getDefaultState());
        motor(helper, pos.east().above(), Direction.DOWN, 256);
        ListTag points = new ListTag();
        points.add(armPoint(helper, pos, output, ArmInteractionPoint.Mode.DEPOSIT));
        for (BlockPos input : inputs) {
            points.add(armPoint(helper, pos, input, ArmInteractionPoint.Mode.TAKE));
        }
        ArmBlockEntity arm = helper.getBlockEntity(pos);
        CompoundTag saved = arm.saveWithFullMetadata(helper.getLevel().registryAccess());
        saved.put("InteractionPoints", points);
        arm.loadWithComponents(saved, helper.getLevel().registryAccess());
    }

    private static CompoundTag armPoint(GameTestHelper helper, BlockPos arm, BlockPos target, ArmInteractionPoint.Mode mode) {
        ArmInteractionPoint point = ArmInteractionPoint.create(helper.getLevel(), helper.absolutePos(target), helper.getBlockState(target));
        while (point.getMode() != mode) {
            point.cycleMode();
        }
        return point.serialize(helper.absolutePos(arm));
    }

    private static void motor(GameTestHelper helper, BlockPos pos, Direction facing, int speed) {
        helper.setBlock(pos, AllBlocks.CREATIVE_MOTOR.getDefaultState().setValue(DirectionalKineticBlock.FACING, facing));
        CreativeMotorBlockEntity motor = helper.getBlockEntity(pos);
        motor.generatedSpeed.setValue(speed);
    }

    /** Puts a stack into the deployer's hand, like a player who right-clicks it. */
    static void give(DeployerBlockEntity deployer, ItemStack stack) {
        deployer.getPlayer().setItemInHand(InteractionHand.MAIN_HAND, stack.copy());
        deployer.notifyUpdate();
    }

    static ItemStack held(DeployerBlockEntity deployer) {
        return deployer.getPlayer().getMainHandItem();
    }

    static void putOnDepot(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        DepotBlockEntity depot = helper.getBlockEntity(pos);
        depot.setHeldItem(stack);
        depot.notifyUpdate();
    }

    static ItemStack onDepot(GameTestHelper helper, BlockPos pos) {
        return helper.<DepotBlockEntity>getBlockEntity(pos).getHeldItem();
    }

    static IItemHandler items(GameTestHelper helper, BlockPos pos) {
        IItemHandler handler = helper.getLevel().getCapability(Capabilities.ItemHandler.BLOCK, helper.absolutePos(pos), null);
        helper.assertTrue(handler != null, "No inventory at " + pos);
        return handler;
    }

    static void insert(GameTestHelper helper, IItemHandler inventory, Item item, int count) {
        insert(helper, inventory, new ItemStack(item, count));
    }

    static void insert(GameTestHelper helper, IItemHandler inventory, ItemStack stack) {
        helper.assertTrue(ItemHandlerHelper.insertItemStacked(inventory, stack.copy(), false).isEmpty(), "No room for " + stack);
    }

    /** How many items of this TaCZ entry are in the inventory. */
    static int count(IItemHandler inventory, TaczEntry entry) {
        int count = 0;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (entry.equals(TaczEntry.of(inventory.getStackInSlot(slot)))) {
                count += inventory.getStackInSlot(slot).getCount();
            }
        }
        return count;
    }

    static int count(IItemHandler inventory, Item item) {
        int count = 0;
        for (int slot = 0; slot < inventory.getSlots(); slot++) {
            if (inventory.getStackInSlot(slot).is(item)) {
                count += inventory.getStackInSlot(slot).getCount();
            }
        }
        return count;
    }
}
