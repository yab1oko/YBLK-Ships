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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

@Mod("yblk_ships")
public class YblkShips {
    public static final String MOD_ID = "yblk_ships";
    public static final Logger LOGGER = LogUtils.getLogger();

    public YblkShips() {
        MinecraftForge.EVENT_BUS.addListener(EventPriority.LOWEST, false, LivingDeathEvent.class, event -> CrewManifest.died(event.getEntity()));
        SailingOptions.load(FMLPaths.CONFIGDIR.get());
        IEventBus eventBus = FMLJavaModLoadingContext.get().getModEventBus();
        eventBus.addListener((net.minecraftforge.registries.RegisterEvent event) -> {
            event.register(Registries.MENU,SailMenu.ID,()->SailMenu.type=net.minecraftforge.common.extensions.IForgeMenuType.create(SailMenu::new));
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
        eventBus.addListener(this::setup);
        YblkShipsConfig.init();
        PacketHandler.init();
        if (FMLEnvironment.dist == Dist.CLIENT) {
            YblkShipsClientEvents.init();
        }
    }

    private void setup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            VanillaWood.registerFrames();
            WindModels.register(Level.OVERWORLD, OverworldWindModel::new);
        });
    }
}
