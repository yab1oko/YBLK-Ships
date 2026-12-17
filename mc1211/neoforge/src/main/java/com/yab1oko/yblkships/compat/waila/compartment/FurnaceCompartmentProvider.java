package com.yab1oko.yblkships.compat.waila.compartment;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.AbstractFurnaceCompartmentEntity;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.JadeIds;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;


public enum FurnaceCompartmentProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
    INSTANCE;

    private static final ResourceLocation NAME = ResourceLocation.fromNamespaceAndPath("yblk_ships", "furnace");

    public void appendTooltip(ITooltip tooltip, EntityAccessor entityAccessor, IPluginConfig iPluginConfig) {
        tooltip.remove(JadeIds.UNIVERSAL_ITEM_STORAGE);
        CompoundTag serverData = entityAccessor.getServerData();
        int progress = serverData.getInt("progress");
        if (progress != 0) {
            ListTag furnaceItems = serverData.getList("furnace", 10);
            NonNullList<ItemStack> inventory = NonNullList.withSize(3, ItemStack.EMPTY);

            for (int slotIndex = 0; slotIndex < furnaceItems.size(); slotIndex++) {
                inventory.set(slotIndex, com.yab1oko.yblkships.ShipStacks.read(entityAccessor.getEntity().registryAccess(), furnaceItems.getCompound(slotIndex)));
            }

            IElementHelper helper = IElementHelper.get();
            tooltip.add(helper.item((ItemStack)inventory.get(0)));
            tooltip.append(helper.item((ItemStack)inventory.get(1)));
            tooltip.append(helper.progress((float)progress / serverData.getInt("total")));
            tooltip.append(helper.item((ItemStack)inventory.get(2)));
        }
    }

    public void appendServerData(CompoundTag compoundTag, EntityAccessor entityAccessor) {
        AbstractFurnaceCompartmentEntity furnaceCompartment = (AbstractFurnaceCompartmentEntity)entityAccessor.getEntity();
        ListTag items = new ListTag();

        for (int slotIndex = 0; slotIndex < 3; slotIndex++) {
            items.add(furnaceCompartment.getItem(slotIndex).saveOptional(furnaceCompartment.registryAccess()));
        }

        compoundTag.put("furnace", items);
        compoundTag.putInt("progress", furnaceCompartment.getCookTime());
        compoundTag.putInt("total", furnaceCompartment.getTotalCookTime());
    }

    public ResourceLocation getUid() {
        return NAME;
    }

    public int getDefaultPriority() {
        return 1001;
    }
}
