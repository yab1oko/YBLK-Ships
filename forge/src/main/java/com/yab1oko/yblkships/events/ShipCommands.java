package com.yab1oko.yblkships.events;

import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.commands.SpawnShips;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.shipyard.DeckWork;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent.LevelTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;

@EventBusSubscriber(
    modid = "yblk_ships"
)
public final class ShipCommands {
    @SubscribeEvent
    public static void encounter(LevelTickEvent event) {
        if (event.phase == Phase.END && event.level instanceof ServerLevel level) {
            DeckWork.tick(level);
            RaiderShips.encounterTick(level, l -> ((EntityType)YblkShipsEntities.RAIDER_SLOOP.get()).create(l));
        }
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        SpawnShips.register(
            event.getDispatcher(),
            level -> ((EntityType)YblkShipsEntities.DINGHY.get()).create(level),
            level -> ((EntityType)YblkShipsEntities.SAILING_SLOOP.get()).create(level),
            level -> ((EntityType)YblkShipsEntities.RAIDER_SLOOP.get()).create(level)
        );
    }
}
