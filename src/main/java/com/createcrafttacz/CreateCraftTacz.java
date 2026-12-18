package com.createcrafttacz;

import com.createcrafttacz.network.FilterPackets;
import com.mojang.logging.LogUtils;
import com.simibubi.create.AllCreativeModeTabs;
import com.tacz.guns.init.ModCreativeTabs;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import org.slf4j.Logger;

@Mod(CreateCraftTacz.MOD_ID)
public final class CreateCraftTacz {
    public static final String MOD_ID = "create_craft_tacz";
    public static final Logger LOGGER = LogUtils.getLogger();

    public CreateCraftTacz(IEventBus modBus) {
        Registration.register(modBus);
        modBus.addListener(FilterPackets::register);
        modBus.addListener(CreateCraftTacz::fillCreativeTabs);
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }

    private static void fillCreativeTabs(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey().equals(AllCreativeModeTabs.BASE_CREATIVE_TAB.getKey())
                || event.getTabKey().equals(ModCreativeTabs.OTHER_TAB.getKey())) {
            event.accept(Registration.GUNSMITH_FILTER.get());
        }
    }
}
