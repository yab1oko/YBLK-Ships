package com.yab1oko.yblkships.common.entity.vehiclehelper.compartment;

import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.EntityBlock;

public interface CompartmentCloneable {
    CompoundTag saveForItemStack();

    default void copyToStack(ItemStack stack) {
        CompoundTag data = saveForItemStack();
        if (this instanceof Container inventory && data.contains("Items")) {
            var slots = NonNullList.withSize(inventory.getContainerSize(), ItemStack.EMPTY);
            for (int i = 0; i < slots.size(); i++) slots.set(i, inventory.getItem(i));
            stack.set(DataComponents.CONTAINER, ItemContainerContents.fromItems(slots));
            data.remove("Items");
        }
        if (this instanceof Entity entity && entity.hasCustomName()) {
            stack.set(DataComponents.CUSTOM_NAME, entity.getCustomName());
            data.remove("CustomName");
        }
        if (!data.isEmpty() && stack.getItem() instanceof BlockItem item && item.getBlock() instanceof EntityBlock block) {
            var instance = block.newBlockEntity(BlockPos.ZERO, item.getBlock().defaultBlockState());
            if (instance != null) BlockItem.setBlockEntityData(stack, instance.getType(), data);
        }
    }
}
