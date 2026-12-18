package com.createcrafttacz.network;

import com.createcrafttacz.CreateCraftTacz;
import com.createcrafttacz.filter.GunsmithFilterMenu;
import com.createcrafttacz.tacz.TaczEntry;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** What the client tells the server while the Gunsmith Filter screen is open. */
public final class FilterPackets {
    /** The player switched one item on or off. */
    public record SetEnabled(TaczEntry entry, boolean enabled) implements CustomPacketPayload {
        public static final Type<SetEnabled> TYPE = new Type<>(CreateCraftTacz.id("set_enabled"));
        public static final StreamCodec<ByteBuf, SetEnabled> STREAM_CODEC = StreamCodec.composite(
                TaczEntry.STREAM_CODEC, SetEnabled::entry,
                ByteBufCodecs.BOOL, SetEnabled::enabled,
                SetEnabled::new);

        @Override
        public Type<SetEnabled> type() {
            return TYPE;
        }
    }

    /** The player used one of the four filter setting buttons. */
    public record SetMode(boolean denyList, boolean respectData) implements CustomPacketPayload {
        public static final Type<SetMode> TYPE = new Type<>(CreateCraftTacz.id("set_mode"));
        public static final StreamCodec<ByteBuf, SetMode> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.BOOL, SetMode::denyList,
                ByteBufCodecs.BOOL, SetMode::respectData,
                SetMode::new);

        @Override
        public Type<SetMode> type() {
            return TYPE;
        }
    }

    private FilterPackets() {
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToServer(SetEnabled.TYPE, SetEnabled.STREAM_CODEC, (packet, context) -> {
            if (context.player().containerMenu instanceof GunsmithFilterMenu menu && packet.entry.exists()) {
                menu.setEnabled(packet.entry, packet.enabled);
            }
        });
        registrar.playToServer(SetMode.TYPE, SetMode.STREAM_CODEC, (packet, context) -> {
            if (context.player().containerMenu instanceof GunsmithFilterMenu menu) {
                menu.setMode(packet.denyList, packet.respectData);
            }
        });
    }
}
