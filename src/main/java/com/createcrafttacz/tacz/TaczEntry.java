package com.createcrafttacz.tacz;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAttachment;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.crafting.NBTIngredient;
import com.tacz.guns.crafting.result.RawGunTableResult;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

import java.util.Optional;

/**
 * One gun, attachment or ammo type, from TaCZ itself or from a gun pack. All guns share a single Minecraft item (and so
 * do all attachments and all ammo), so the id stored in the item data is what tells them apart. The melee weapons,
 * throwables and consumables of LesRaisins Tactical Equipments work the same way.
 */
public record TaczEntry(TaczKind kind, ResourceLocation id) {
    static final boolean LR_TACTICAL = ModList.get().isLoaded("lrtactical");

    /** Written as {@code kind/id}, for example {@code gun/tacz:ak47}. */
    public static final Codec<TaczEntry> CODEC = Codec.STRING.comapFlatMap(TaczEntry::parse, TaczEntry::toString);
    public static final StreamCodec<ByteBuf, TaczEntry> STREAM_CODEC = StreamCodec.composite(
            TaczKind.STREAM_CODEC, TaczEntry::kind,
            ResourceLocation.STREAM_CODEC, TaczEntry::id,
            TaczEntry::new);

    /** What this stack is, or null when it is not a gun, attachment or ammo. */
    @Nullable
    public static TaczEntry of(ItemStack stack) {
        if (stack.getItem() instanceof IGun gun) {
            return create(TaczKind.GUN, gun.getGunId(stack), DefaultAssets.EMPTY_GUN_ID);
        }
        if (stack.getItem() instanceof IAttachment attachment) {
            return create(TaczKind.ATTACHMENT, attachment.getAttachmentId(stack), DefaultAssets.EMPTY_ATTACHMENT_ID);
        }
        if (stack.getItem() instanceof IAmmo ammo) {
            return create(TaczKind.AMMO, ammo.getAmmoId(stack), DefaultAssets.EMPTY_AMMO_ID);
        }
        return LR_TACTICAL ? LrTactical.entryOf(stack) : null;
    }

    /** Whether stacks of this item can be one of our entries. */
    public static boolean isTaczItem(Item item) {
        return item instanceof IGun || item instanceof IAttachment || item instanceof IAmmo
                || LR_TACTICAL && LrTactical.isEquipment(item);
    }

    @Nullable
    private static TaczEntry create(TaczKind kind, ResourceLocation id, ResourceLocation empty) {
        return id.equals(empty) ? null : new TaczEntry(kind, id);
    }

    /** False when the gun pack this came from is no longer installed. */
    public boolean exists() {
        return switch (kind) {
            case GUN -> TimelessAPI.getCommonGunIndex(id).isPresent();
            case ATTACHMENT -> TimelessAPI.getCommonAttachmentIndex(id).isPresent();
            case AMMO -> TimelessAPI.getCommonAmmoIndex(id).isPresent();
            default -> LR_TACTICAL && !LrTactical.createStack(this).isEmpty();
        };
    }

    /** A fresh item, exactly as TaCZ's own gunsmith table would hand it out. Empty when the entry no longer exists. */
    public ItemStack createStack(@Nullable HolderLookup.Provider registries) {
        if (!exists()) {
            return ItemStack.EMPTY;
        }
        return switch (kind) {
            case GUN, ATTACHMENT, AMMO ->
                    RawGunTableResult.init(registries, new RawGunTableResult(kind.getSerializedName(), id, 1)).getResult();
            default -> LrTactical.createStack(this);
        };
    }

    /** Accepts this gun, attachment or ammo in any condition: loaded or empty, new or used. */
    public Ingredient ingredient() {
        ItemStack stack = createStack(null);
        if (!stack.has(DataComponents.CUSTOM_DATA)) {
            return Ingredient.of(stack.getItem());
        }
        CompoundTag data = new CompoundTag();
        data.putString(kind.idTag(), id.toString());
        return new NBTIngredient(HolderSet.direct(stack.getItemHolder()), data, true).toVanilla();
    }

    Optional<String> translationKey() {
        return switch (kind) {
            case GUN -> TimelessAPI.getCommonGunIndex(id).map(index -> index.getPojo().getName());
            case ATTACHMENT -> TimelessAPI.getCommonAttachmentIndex(id).map(index -> index.getPojo().getName());
            case AMMO -> TimelessAPI.getCommonAmmoIndex(id).map(index -> index.getPojo().getName());
            default -> LR_TACTICAL ? LrTactical.translationKey(this) : Optional.empty();
        };
    }

    private static DataResult<TaczEntry> parse(String text) {
        int slash = text.indexOf('/');
        for (TaczKind kind : TaczKind.values()) {
            if (slash > 0 && kind.getSerializedName().equals(text.substring(0, slash))) {
                return ResourceLocation.read(text.substring(slash + 1)).map(id -> new TaczEntry(kind, id));
            }
        }
        return DataResult.error(() -> "Not a TaCZ entry (expected something like gun/tacz:ak47): " + text);
    }

    @Override
    public String toString() {
        return kind.getSerializedName() + "/" + id;
    }
}
