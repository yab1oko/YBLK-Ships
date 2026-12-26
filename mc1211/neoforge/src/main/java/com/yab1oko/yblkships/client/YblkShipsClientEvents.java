package com.yab1oko.yblkships.client;



public final class YblkShipsClientEvents {
    public static void init(net.neoforged.bus.api.IEventBus modBus) {
        net.neoforged.fml.ModLoadingContext.get().getActiveContainer().registerExtensionPoint(
            net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
            (container, parent) -> new ShipSettings(parent));
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent event) ->
            event.<com.yab1oko.yblkships.drakkar.SailMenu,com.yab1oko.yblkships.client.ChartScreen>register(
                com.yab1oko.yblkships.drakkar.SailMenu.type,(menu,inventory,title) ->
                    new ChartScreen(menu,inventory,title,com.yab1oko.yblkships.network.PacketHandler::sendCourse)));
        modBus.addListener(IngameOverlays::registerOverlays);
    }
}
