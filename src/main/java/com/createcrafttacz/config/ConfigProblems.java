package com.createcrafttacz.config;

import com.createcrafttacz.CreateCraftTacz;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.OnDatapackSyncEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.ArrayList;
import java.util.List;

/** The mistakes in the config files. Whoever can fix them gets a message when they join and after every reload. */
@EventBusSubscriber(modid = CreateCraftTacz.MOD_ID)
public final class ConfigProblems {
    private static final int SHOWN_IN_CHAT = 5;
    private static ConfigProblems latest = new ConfigProblems();

    private final List<String> messages = new ArrayList<>();

    void add(String place, String problem) {
        messages.add(place + ": " + problem);
    }

    public List<String> messages() {
        return List.copyOf(messages);
    }

    public void announce() {
        messages.forEach(message -> CreateCraftTacz.LOGGER.warn("Problem in the config: {}", message));
        latest = this;
    }

    @SubscribeEvent
    public static void onJoin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            latest.tell(player);
        }
    }

    @SubscribeEvent
    public static void onReload(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            event.getPlayerList().getPlayers().forEach(latest::tell);
        }
    }

    private void tell(ServerPlayer player) {
        if (messages.isEmpty() || !player.hasPermissions(2) && !player.server.isSingleplayerOwner(player.getGameProfile())) {
            return;
        }
        player.sendSystemMessage(Component.translatable("create_craft_tacz.config.problems", messages.size())
                .withStyle(ChatFormatting.GOLD));
        messages.stream().limit(SHOWN_IN_CHAT).forEach(message ->
                player.sendSystemMessage(Component.literal(message).withStyle(ChatFormatting.YELLOW)));
        if (messages.size() > SHOWN_IN_CHAT) {
            player.sendSystemMessage(Component.translatable("create_craft_tacz.config.more_problems",
                    messages.size() - SHOWN_IN_CHAT).withStyle(ChatFormatting.GOLD));
        }
    }
}
