package com.yab1oko.yblkships.compat.waila.compartment;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.BrewingStandCompartmentEntity;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.ui.IElementHelper;

public enum BrewingStandCompartmentProvider implements IEntityComponentProvider, IServerDataProvider<EntityAccessor> {
    INSTANCE;

    private static final ResourceLocation NAME = ResourceLocation.fromNamespaceAndPath("yblk_ships", "brewing_stand");

    public void appendTooltip(ITooltip tooltip, EntityAccessor entityAccessor, IPluginConfig iPluginConfig) {
        CompoundTag serverData = entityAccessor.getServerData();
        if (serverData.contains("BrewingStand", 10)) {
            CompoundTag brewingStand = serverData.getCompound("BrewingStand");
            IElementHelper helper = IElementHelper.get();
            tooltip.add(helper.smallItem(new ItemStack(Items.BLAZE_POWDER)));
            tooltip.append(Component.literal(Integer.toString(brewingStand.getInt("Fuel"))));
            int time = brewingStand.getInt("Time");
            if (time > 0) {
                tooltip.append(helper.spacer(5, 0));
                tooltip.append(helper.smallItem(new ItemStack(Items.CLOCK)));
                tooltip.append(Component.translatable("jade.seconds", new Object[]{time / 20}));
            }
        }
    }

    public void appendServerData(CompoundTag compoundTag, EntityAccessor entityAccessor) {
        BrewingStandCompartmentEntity brewingStandCompartment = (BrewingStandCompartmentEntity)entityAccessor.getEntity();
        CompoundTag brewingStand = new CompoundTag();
        brewingStand.putInt("Time", brewingStandCompartment.getBrewTime());
        brewingStand.putInt("Fuel", brewingStandCompartment.getFuel());
        compoundTag.put("BrewingStand", brewingStand);
    }

    public ResourceLocation getUid() {
        return NAME;
    }
}
