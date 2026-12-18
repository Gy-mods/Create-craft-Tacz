package com.createcrafttacz.client;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.Registration;
import com.simibubi.create.foundation.item.ItemDescription;
import com.simibubi.create.foundation.item.TooltipModifier;
import com.tacz.guns.item.AmmoBoxItem;
import net.createmod.catnip.lang.FontHelper;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

@EventBusSubscriber(modid = CreateCraftTacz.MOD_ID, value = Dist.CLIENT)
public final class ClientSetup {
    private ClientSetup() {
    }

    @SubscribeEvent
    public static void registerScreens(RegisterMenuScreensEvent event) {
        event.register(Registration.GUNSMITH_FILTER_MENU.get(), GunsmithFilterScreen::new);
    }

    /** TaCZ's ammo box texture is grey and gets its olive colour from code. */
    @SubscribeEvent
    public static void registerItemColors(RegisterColorHandlersEvent.Item event) {
        event.register(AmmoBoxItem::getColor, Registration.GUNSMITH_FILTER.get());
    }

    @SubscribeEvent
    public static void setUp(FMLClientSetupEvent event) {
        Item filter = Registration.GUNSMITH_FILTER.get();
        // Like TaCZ's ammo boxes, the box is open while it is empty and closed once something is in it
        event.enqueueWork(() -> ItemProperties.register(filter, CreateCraftTacz.id("configured"),
                (stack, level, entity, seed) -> stack.has(Registration.SELECTION) ? 1 : 0));
        // "Hold [Shift] for Summary", as on Create's own items
        TooltipModifier.REGISTRY.register(filter, new ItemDescription.Modifier(filter, FontHelper.Palette.STANDARD_CREATE));
    }
}
