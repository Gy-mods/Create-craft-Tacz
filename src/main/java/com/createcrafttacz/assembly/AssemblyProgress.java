package com.createcrafttacz.assembly;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.ExtraCodecs;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/**
 * The parts deployers have pressed onto a Gunsmith Filter so far. Saved on the filter itself, so it survives a restart
 * and can travel along a belt from one deployer to the next. The real items are kept in order to hand them back.
 */
public record AssemblyProgress(List<Part> parts) {
    public static final AssemblyProgress EMPTY = new AssemblyProgress(List.of());
    public static final Codec<AssemblyProgress> CODEC =
            Part.CODEC.listOf().xmap(AssemblyProgress::new, AssemblyProgress::parts);
    public static final StreamCodec<RegistryFriendlyByteBuf, AssemblyProgress> STREAM_CODEC =
            Part.STREAM_CODEC.apply(ByteBufCodecs.list()).map(AssemblyProgress::new, AssemblyProgress::parts);

    /** How many items were added for one ingredient of the recipe. */
    public int added(int ingredient) {
        return parts.stream().filter(part -> part.ingredient == ingredient).mapToInt(Part::count).sum();
    }

    public AssemblyProgress with(int ingredient, ItemStack item, int count) {
        List<Part> updated = new ArrayList<>(parts);
        for (int i = 0; i < updated.size(); i++) {
            Part part = updated.get(i);
            if (part.ingredient == ingredient && ItemStack.isSameItemSameComponents(part.item, item)) {
                updated.set(i, new Part(ingredient, part.item, part.count + count));
                return new AssemblyProgress(List.copyOf(updated));
            }
        }
        updated.add(new Part(ingredient, item.copyWithCount(1), count));
        return new AssemblyProgress(List.copyOf(updated));
    }

    public void giveBackTo(Player player) {
        for (Part part : parts) {
            for (int left = part.count; left > 0; left -= part.item.getMaxStackSize()) {
                player.getInventory().placeItemBackInInventory(
                        part.item.copyWithCount(Math.min(left, part.item.getMaxStackSize())));
            }
        }
    }

    /** {@code item} always has a count of one. A recipe can ask for 900 of something, which no item stack can hold. */
    public record Part(int ingredient, ItemStack item, int count) {
        static final Codec<Part> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                ExtraCodecs.NON_NEGATIVE_INT.fieldOf("ingredient").forGetter(Part::ingredient),
                ItemStack.SINGLE_ITEM_CODEC.fieldOf("item").forGetter(Part::item),
                ExtraCodecs.POSITIVE_INT.fieldOf("count").forGetter(Part::count)
        ).apply(instance, Part::new));
        static final StreamCodec<RegistryFriendlyByteBuf, Part> STREAM_CODEC = StreamCodec.composite(
                ByteBufCodecs.VAR_INT, Part::ingredient,
                ItemStack.STREAM_CODEC, Part::item,
                ByteBufCodecs.VAR_INT, Part::count,
                Part::new);

        /** Item stacks do not compare by content on their own, but item data has to. */
        @Override
        public boolean equals(Object other) {
            return other instanceof Part part && part.ingredient == ingredient && part.count == count
                    && ItemStack.isSameItemSameComponents(part.item, item);
        }

        @Override
        public int hashCode() {
            return 31 * (31 * ingredient + count) + ItemStack.hashItemAndComponents(item);
        }
    }
}
