package com.createcrafttacz.filter;

import com.createcrafttacz.tacz.TaczEntry;
import com.mojang.serialization.Codec;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** The entries that are enabled (green) in a Gunsmith Filter. Saved on the item. */
public record GunsmithSelection(Set<TaczEntry> entries) {
    public static final GunsmithSelection EMPTY = new GunsmithSelection(Set.of());
    public static final Codec<GunsmithSelection> CODEC =
            TaczEntry.CODEC.listOf().xmap(GunsmithSelection::of, GunsmithSelection::asList);
    public static final StreamCodec<ByteBuf, GunsmithSelection> STREAM_CODEC =
            TaczEntry.STREAM_CODEC.apply(ByteBufCodecs.list()).map(GunsmithSelection::of, GunsmithSelection::asList);

    public static GunsmithSelection of(Collection<TaczEntry> entries) {
        return new GunsmithSelection(Collections.unmodifiableSet(new LinkedHashSet<>(entries)));
    }

    private List<TaczEntry> asList() {
        return List.copyOf(entries);
    }
}
