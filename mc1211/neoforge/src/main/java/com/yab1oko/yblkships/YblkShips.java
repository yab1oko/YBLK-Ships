package com.yab1oko.yblkships;

import com.yab1oko.yblkships.drakkar.SailMenu;
import com.yab1oko.yblkships.drakkar.ShotEffects;

import com.mojang.logging.LogUtils;
import com.yab1oko.yblkships.client.YblkShipsClientEvents;
import com.yab1oko.yblkships.client.YblkShipsSounds;
import com.yab1oko.yblkships.commands.CrewManifest;
import com.yab1oko.yblkships.common.block.YblkShipsBlocks;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.common.item.YblkShipsItems;
import com.yab1oko.yblkships.common.item.YblkShipsTabs;
import com.yab1oko.yblkships.events.config.YblkShipsConfig;
import com.yab1oko.yblkships.network.YblkShipsEntityDataSerializers;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.physics.SailingOptions;
import com.yab1oko.yblkships.shipyard.BuildCosts;
import com.yab1oko.yblkships.util.VanillaWood;
import com.yab1oko.yblkships.wind.OverworldWindModel;
import com.yab1oko.yblkships.wind.WindModels;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.fml.loading.FMLPaths;
import org.slf4j.Logger;

@Mod("yblk_ships")
public class YblkShips {
    public static final String MOD_ID = "yblk_ships";
    public static final Logger LOGGER = LogUtils.getLogger();

    public YblkShips(IEventBus eventBus) {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, event -> CrewManifest.died(event.getEntity()));
        SailingOptions.load(FMLPaths.CONFIGDIR.get());

        eventBus.addListener((net.neoforged.neoforge.registries.RegisterEvent event) -> {
            event.register(Registries.MENU,SailMenu.ID,()->SailMenu.type=net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(SailMenu::new));
            event.register(Registries.SOUND_EVENT, ShotEffects.REPORT_ID, () -> ShotEffects.REPORT);
            event.register(Registries.SOUND_EVENT, ShotEffects.HAMMER_ID, () -> ShotEffects.HAMMER);
            event.register(Registries.PARTICLE_TYPE, ShotEffects.BURST_ID, () -> ShotEffects.BURST);
            event.register(Registries.PARTICLE_TYPE, ShotEffects.SMOKE_ID, () -> ShotEffects.SHOT_SMOKE);
            event.register(Registries.RECIPE_TYPE, BuildCosts.TYPE_ID, () -> BuildCosts.TYPE);
            event.register(Registries.RECIPE_SERIALIZER, BuildCosts.TYPE_ID, () -> BuildCosts.SERIALIZER);
        });
        YblkShipsTabs.CREATIVE_MODE_TABS.register(eventBus);
        YblkShipsItems.ITEMS.register(eventBus);
        YblkShipsBlocks.BLOCKS.register(eventBus);
        YblkShipsEntities.ENTITY_TYPES.register(eventBus);
        YblkShipsEntityDataSerializers.ENTITY_DATA_SERIALIZERS.register(eventBus);
        YblkShipsSounds.SOUNDS.register(eventBus);
        eventBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) -> {
            var inventory=net.neoforged.neoforge.capabilities.Capabilities.ItemHandler.ENTITY_AUTOMATION;
            event.registerEntity(inventory,YblkShipsEntities.BARREL_COMPARTMENT_ENTITY.get(),(station,side)->station.automation(side));
            event.registerEntity(inventory,YblkShipsEntities.CHEST_COMPARTMENT_ENTITY.get(),(station,side)->station.automation(side));
            event.registerEntity(inventory,YblkShipsEntities.SHULKER_BOX_COMPARTMENT_ENTITY.get(),(station,side)->station.automation(side));
            event.registerEntity(inventory,YblkShipsEntities.FURNACE_COMPARTMENT_ENTITY.get(),(station,side)->station.automation(side));
            event.registerEntity(inventory,YblkShipsEntities.BLAST_FURNACE_COMPARTMENT_ENTITY.get(),(station,side)->station.automation(side));
            event.registerEntity(inventory,YblkShipsEntities.SMOKER_COMPARTMENT_ENTITY.get(),(station,side)->station.automation(side));
            event.registerEntity(inventory,YblkShipsEntities.BREWING_STAND_COMPARTMENT_ENTITY.get(),(station,side)->station.automation(side));
        });
        eventBus.addListener(this::setup);
        YblkShipsConfig.init();
        PacketHandler.init(eventBus);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            YblkShipsClientEvents.init(eventBus);
        }
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            VanillaWood.registerFrames();
            WindModels.register(Level.OVERWORLD, OverworldWindModel::new);
        });
    }
}
