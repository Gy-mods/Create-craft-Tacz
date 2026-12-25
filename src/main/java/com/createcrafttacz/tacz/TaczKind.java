package com.createcrafttacz.tacz;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ByIdMap;
import net.minecraft.util.StringRepresentable;

/**
 * The kinds of things the Gunsmith Filter lists. The first three belong to TaCZ and have the names that TaCZ uses in its
 * recipe files. The others only exist together with LesRaisins Tactical Equipments.
 */
public enum TaczKind implements StringRepresentable {
    GUN("gun", "GunId"),
    ATTACHMENT("attachment", "AttachmentId"),
    AMMO("ammo", "AmmoId"),
    MELEE("melee", "MeleeWeaponId"),
    THROWABLE("throwable", "ThrowableId"),
    CONSUMABLE("consumable", "ConsumableId");

    public static final StreamCodec<ByteBuf, TaczKind> STREAM_CODEC = ByteBufCodecs.idMapper(
            ByIdMap.continuous(TaczKind::ordinal, values(), ByIdMap.OutOfBoundsStrategy.ZERO), TaczKind::ordinal);

    private final String name;
    private final String idTag;

    TaczKind(String name, String idTag) {
        this.name = name;
        this.idTag = idTag;
    }

    @Override
    public String getSerializedName() {
        return name;
    }

    /** Where in the item's custom data the id is. */
    String idTag() {
        return idTag;
    }

    /** Ammo is mixed in a basin, everything else is built by deployers. */
    public boolean isMixed() {
        return this == AMMO;
    }
}
