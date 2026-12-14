package com.yab1oko.yblkships.compat.waila.compartment;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartment;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.ResourceLocation;
import snownee.jade.api.EntityAccessor;
import snownee.jade.api.IEntityComponentProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.Identifiers;
import snownee.jade.api.config.IPluginConfig;
import snownee.jade.api.config.IWailaConfig;
import snownee.jade.api.config.IWailaConfig.IConfigFormatting;

public enum BlockCompartmentProvider implements IEntityComponentProvider {
    INSTANCE;

    private static final ResourceLocation NAME = new ResourceLocation("yblk_ships", "block");

    public void appendTooltip(ITooltip tooltip, EntityAccessor entityAccessor, IPluginConfig iPluginConfig) {
        tooltip.remove(Identifiers.CORE_OBJECT_NAME);
        String blockName = I18n.get(((BlockCompartment)entityAccessor.getEntity()).getDisplayBlockState().getBlock().getDescriptionId(), new Object[0]);
        MutableComponent name = Component.translatable("yblk_ships.jade.compartment_block", new Object[]{blockName});
        IConfigFormatting formatting = IWailaConfig.get().getFormatting();
        tooltip.add(0, formatting.title(name), Identifiers.CORE_OBJECT_NAME);
    }

    public ResourceLocation getUid() {
        return NAME;
    }

    public int getDefaultPriority() {
        return -10000;
    }
}
