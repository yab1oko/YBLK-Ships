package com.yab1oko.yblkships.client;

import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

public final class YblkShipsClientEvents {
    public static void init() {
        net.minecraftforge.fml.ModLoadingContext.get().registerExtensionPoint(
            net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory.class,
            () -> new net.minecraftforge.client.ConfigScreenHandler.ConfigScreenFactory(
                (minecraft, parent) -> new ShipSettings(parent)));
        FMLJavaModLoadingContext.get().getModEventBus().addListener((net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent event) ->
            event.enqueueWork(() -> net.minecraft.client.gui.screens.MenuScreens.<com.yab1oko.yblkships.drakkar.SailMenu,com.yab1oko.yblkships.client.ChartScreen>register(
                com.yab1oko.yblkships.drakkar.SailMenu.type,(menu,inventory,title) ->
                    new ChartScreen(menu,inventory,title,com.yab1oko.yblkships.network.PacketHandler::sendCourse))));
        FMLJavaModLoadingContext.get().getModEventBus().addListener(IngameOverlays::registerOverlays);
    }
}
