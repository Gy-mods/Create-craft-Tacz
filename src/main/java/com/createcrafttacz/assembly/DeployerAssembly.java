package com.createcrafttacz.assembly;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.filter.GunsmithFilterItem;
import com.createcrafttacz.mixin.DeployerFakePlayerAccessor;
import com.createcrafttacz.recipe.GunsmithAssemblyRecipe;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour;
import com.simibubi.create.content.kinetics.belt.behaviour.TransportedItemStackHandlerBehaviour.TransportedResult;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.deployer.DeployerBlock;
import com.simibubi.create.content.kinetics.deployer.DeployerBlockEntity;
import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import com.simibubi.create.content.kinetics.deployer.DeployerRecipeSearchEvent;
import com.simibubi.create.content.logistics.depot.DepotBehaviour;
import com.simibubi.create.foundation.advancement.AllAdvancements;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.items.IItemHandler;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.IntStream;

/** Connects {@link GunsmithAssembly} to Create's deployers, depots and belts. */
@EventBusSubscriber(modid = CreateCraftTacz.MOD_ID)
public final class DeployerAssembly {
    /** Above everything Create looks for itself (sequenced assembly uses 100). */
    private static final int RECIPE_PRIORITY = 200;

    private DeployerAssembly() {
    }

    /** Create asks this whenever a deployer finds an item below it: is there something to do with this item? */
    @SubscribeEvent
    public static void findRecipe(DeployerRecipeSearchEvent event) {
        ItemStack filter = event.getInventory().getItem(0);
        if (filter.getItem() instanceof GunsmithFilterItem) {
            event.addRecipe(() -> Optional.ofNullable(
                    usableRecipe(event.getBlockEntity(), filter, event.getInventory().getItem(1))), RECIPE_PRIORITY);
        }
    }

    @Nullable
    private static RecipeHolder<GunsmithAssemblyRecipe> usableRecipe(DeployerBlockEntity deployer, ItemStack filter, ItemStack held) {
        RecipeHolder<GunsmithAssemblyRecipe> recipe = GunsmithAssembly.recipeFor(deployer.getLevel(), filter);
        if (recipe == null || GunsmithAssembly.missing(recipe.value(), filter, held) == 0) {
            return null;
        }
        ItemStack result = GunsmithAssembly.press(recipe.value(), filter, held).result();
        return result.isEmpty() || hasRoomFor(result, deployer) ? recipe : null;
    }

    /** Runs when the deployer's hand touches the filter, in place of Create's one-item-per-hit logic. */
    public static void press(TransportedItemStack transported, TransportedItemStackHandlerBehaviour handler,
                             DeployerBlockEntity deployer, GunsmithAssemblyRecipe recipe) {
        DeployerFakePlayer player = deployer.getPlayer();
        ItemStack held = player.getMainHandItem();
        GunsmithAssembly.Step step = GunsmithAssembly.press(recipe, transported.stack, held);
        if (step.used() == 0) {
            return;
        }
        ((DeployerFakePlayerAccessor) player).createCraftTacz$setSpawnedItemEffects(held.copyWithCount(1));

        TransportedItemStack filter = transported.copy();
        filter.stack = step.filter();
        List<TransportedItemStack> results = new ArrayList<>();
        // Some gun packs make several medkits at once, which do not stack
        for (ItemStack left = step.result().copy(); !left.isEmpty(); ) {
            TransportedItemStack result = transported.copy();
            result.stack = left.split(left.getMaxStackSize());
            results.add(result);
        }
        handler.handleProcessingOnItem(transported, TransportedResult.convertToAndLeaveHeld(results, filter));

        ItemStack emptied = held.getCraftingRemainingItem();
        held.shrink(step.used());
        if (!emptied.isEmpty()) {
            putAside(player.getInventory(), emptied.copyWithCount(step.used()));
        }

        Level level = deployer.getLevel();
        BlockPos pos = deployer.getBlockPos();
        level.playSound(null, pos, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.25f, 0.75f);
        if (!step.result().isEmpty()) {
            level.playSound(null, pos, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.5f, 1.0f);
        }
        deployer.award(AllAdvancements.DEPLOYER);
        deployer.notifyUpdate();
    }

    /** Empty buckets and bottles go behind the hand. The deployer itself then offers them to funnels as left-overs. */
    private static void putAside(Inventory inventory, ItemStack leftover) {
        for (int slot = 0; slot < inventory.items.size() && !leftover.isEmpty(); slot++) {
            if (slot != inventory.selected && inventory.getItem(slot).isEmpty()) {
                inventory.setItem(slot, leftover.split(leftover.getMaxStackSize()));
            }
        }
        if (!leftover.isEmpty()) {
            inventory.player.drop(leftover, false);
        }
    }

    /**
     * How many of the offered items a deployer should take from a funnel, hopper or arm. Above a depot with a blueprint
     * it only wants parts that are still missing. Otherwise its single hand would fill up with the first ingredient that
     * comes along, and no other ingredient could follow.
     */
    public static int acceptedAmount(DeployerBlockEntity deployer, ItemStack offered) {
        DepotBehaviour depot = depotBelow(deployer);
        ItemStack filter = depot == null ? ItemStack.EMPTY : depot.getHeldItemStack();
        RecipeHolder<GunsmithAssemblyRecipe> recipe = GunsmithAssembly.recipeFor(deployer.getLevel(), filter);
        if (recipe == null || deployer.getPlayer() == null) {
            return offered.getCount();
        }
        int missing = GunsmithAssembly.missing(recipe.value(), filter, offered);
        ItemStack held = deployer.getPlayer().getMainHandItem();
        if (ItemStack.isSameItemSameComponents(held, offered)) {
            missing -= held.getCount();
        }
        return Mth.clamp(missing, 0, offered.getCount());
    }

    /** A depot keeps finished items in a small output buffer (its slots 1 to 8) and drops what does not fit. */
    private static boolean hasRoomFor(ItemStack result, DeployerBlockEntity deployer) {
        DepotBehaviour depot = depotBelow(deployer);
        if (depot == null) {
            return true;
        }
        IItemHandler slots = depot.itemHandler;
        long free = IntStream.range(1, slots.getSlots()).filter(slot -> slots.getStackInSlot(slot).isEmpty()).count();
        int needed = Mth.positiveCeilDiv(result.getCount(), result.getMaxStackSize());
        return free >= Math.min(needed, slots.getSlots() - 1);
    }

    @Nullable
    private static DepotBehaviour depotBelow(DeployerBlockEntity deployer) {
        return deployer.getBlockState().getValue(DeployerBlock.FACING) == Direction.DOWN
                ? BlockEntityBehaviour.get(deployer.getLevel(), deployer.getBlockPos().below(2), DepotBehaviour.TYPE)
                : null;
    }
}
