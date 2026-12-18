package com.createcrafttacz.mixin;

import com.createcrafttacz.assembly.GunsmithAssembly;
import com.createcrafttacz.filter.GunsmithFilterItem;
import com.createcrafttacz.tacz.TaczEntry;
import com.simibubi.create.api.equipment.goggles.IHaveGoggleInformation;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.foundation.blockEntity.SmartBlockEntity;
import com.simibubi.create.foundation.utility.CreateLang;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;

import java.util.List;

/** Looking at a depot with a blueprint through Engineer's Goggles lists which parts are in and which are missing. */
@Mixin(DepotBlockEntity.class)
abstract class DepotBlockEntityMixin extends SmartBlockEntity implements IHaveGoggleInformation {
    private DepotBlockEntityMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    @Shadow
    public abstract ItemStack getHeldItem();

    @Override
    public boolean addToGoggleTooltip(List<Component> tooltip, boolean isPlayerSneaking) {
        TaczEntry blueprint = GunsmithFilterItem.blueprint(getHeldItem());
        List<Component> parts = GunsmithAssembly.describeParts(level, getHeldItem());
        if (blueprint == null || parts.isEmpty()) {
            return false;
        }
        CreateLang.builder().add(Component.translatable("create_craft_tacz.assembly.building",
                blueprint.createStack(null).getHoverName())).style(ChatFormatting.GOLD).forGoggles(tooltip);
        parts.forEach(part -> CreateLang.builder().add(part.copy()).forGoggles(tooltip));
        return true;
    }
}
