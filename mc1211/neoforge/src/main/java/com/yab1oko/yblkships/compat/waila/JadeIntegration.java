package com.yab1oko.yblkships.compat.waila;

import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.BlockCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.AbstractFurnaceCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.BrewingStandCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.JukeboxCompartmentEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.vanilla.NoteBlockCompartmentEntity;
import com.yab1oko.yblkships.compat.waila.compartment.BlockCompartmentProvider;
import com.yab1oko.yblkships.compat.waila.compartment.BrewingStandCompartmentProvider;
import com.yab1oko.yblkships.compat.waila.compartment.FurnaceCompartmentProvider;
import com.yab1oko.yblkships.compat.waila.compartment.JukeboxCompartmentProvider;
import com.yab1oko.yblkships.compat.waila.compartment.NoteBlockCompartmentProvider;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;

@WailaPlugin
public class JadeIntegration implements IWailaPlugin {
    public void register(IWailaCommonRegistration registry) {
        registry.registerEntityDataProvider(JukeboxCompartmentProvider.INSTANCE, JukeboxCompartmentEntity.class);
        registry.registerEntityDataProvider(FurnaceCompartmentProvider.INSTANCE, AbstractFurnaceCompartmentEntity.class);
        registry.registerEntityDataProvider(BrewingStandCompartmentProvider.INSTANCE, BrewingStandCompartmentEntity.class);
    }

    public void registerClient(IWailaClientRegistration registry) {
        registry.registerEntityComponent(JukeboxCompartmentProvider.INSTANCE, JukeboxCompartmentEntity.class);
        registry.registerEntityComponent(NoteBlockCompartmentProvider.INSTANCE, NoteBlockCompartmentEntity.class);
        registry.registerEntityComponent(FurnaceCompartmentProvider.INSTANCE, AbstractFurnaceCompartmentEntity.class);
        registry.registerEntityComponent(BrewingStandCompartmentProvider.INSTANCE, BrewingStandCompartmentEntity.class);
        registry.registerEntityComponent(BlockCompartmentProvider.INSTANCE, BlockCompartmentEntity.class);
        registry.registerEntityComponent(BlockCompartmentProvider.INSTANCE, AbstractFurnaceCompartmentEntity.class);
        registry.registerEntityComponent(BlockCompartmentProvider.INSTANCE, BrewingStandCompartmentEntity.class);
    }
}
