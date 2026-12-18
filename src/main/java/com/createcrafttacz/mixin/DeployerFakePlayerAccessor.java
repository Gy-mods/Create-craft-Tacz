package com.createcrafttacz.mixin;

import com.simibubi.create.content.kinetics.deployer.DeployerFakePlayer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(DeployerFakePlayer.class)
public interface DeployerFakePlayerAccessor {
    /** The item whose particles the deployer shows the next time it updates. */
    @Accessor("spawnedItemEffects")
    void createCraftTacz$setSpawnedItemEffects(ItemStack stack);
}
