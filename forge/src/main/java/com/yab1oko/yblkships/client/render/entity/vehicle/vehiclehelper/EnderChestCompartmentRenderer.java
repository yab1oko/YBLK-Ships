package com.yab1oko.yblkships.client.render.entity.vehicle.vehiclehelper;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.EnderChestCompartmentEntity;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.entity.EntityRendererProvider.Context;
import net.minecraft.client.resources.model.Material;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

@OnlyIn(Dist.CLIENT)
public class EnderChestCompartmentRenderer extends ChestCompartmentRenderer<EnderChestCompartmentEntity> {
    public EnderChestCompartmentRenderer(Context context) {
        super(context);
    }

    protected Material getMaterial(EnderChestCompartmentEntity compartmentEntity) {
        return Sheets.ENDER_CHEST_LOCATION;
    }
}
