package com.yab1oko.yblkships;

import com.mojang.serialization.Dynamic;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;

/** Custom entity fields are outside vanilla's inventory schema. Migrate each old stack
 * on read, without converting the whole deck record or discarding its slot index. */
public final class ShipStacks {
    private ShipStacks() {}
    public static ItemStack read(HolderLookup.Provider registries, CompoundTag saved) {
        if (!saved.contains("id", Tag.TAG_STRING)) return ItemStack.EMPTY;
        if (saved.contains("Count", Tag.TAG_ANY_NUMERIC) && !saved.contains("count")) {
            CompoundTag old = new CompoundTag();
            old.putString("id", saved.getString("id"));
            old.putByte("Count", saved.getByte("Count"));
            if (saved.contains("tag", Tag.TAG_COMPOUND)) old.put("tag", saved.getCompound("tag").copy());
            var upgraded = DataFixers.getDataFixer().update(References.ITEM_STACK,
                    new Dynamic<>(NbtOps.INSTANCE, old), 3465, 3955);
            if (upgraded.getValue() instanceof CompoundTag tag) saved = tag;
        }
        return ItemStack.parseOptional(registries, saved);
    }

    public static void loadCargo(CompoundTag saved, NonNullList<ItemStack> slots, HolderLookup.Provider registries) {
        var list = saved.getList("Items", Tag.TAG_COMPOUND);
        for (int i=0; i<list.size(); i++) {
            var item = list.getCompound(i);
            int index = Byte.toUnsignedInt(item.getByte("Slot"));
            if (index < slots.size()) slots.set(index, read(registries, item));
        }
    }
}
