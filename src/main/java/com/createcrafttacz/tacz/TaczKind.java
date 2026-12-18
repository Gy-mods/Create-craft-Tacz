package com.createcrafttacz.tacz;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/** The kinds of TaCZ content the Gunsmith Filter lists. The names are the ones TaCZ uses in its recipe files. */
public enum TaczKind implements StringRepresentable {
    GUN("gun"),
    ATTACHMENT("attachment"),
    AMMO("ammo");

    public static final StreamCodec<ByteBuf, TaczKind> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(TaczKind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), TaczKind::ordinal);

    private final String name;

    TaczKind(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return name;
    }
}
