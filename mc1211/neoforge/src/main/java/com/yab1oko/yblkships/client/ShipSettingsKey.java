package com.yab1oko.yblkships.client;

@net.neoforged.fml.common.EventBusSubscriber(modid="yblk_ships",value=net.neoforged.api.distmarker.Dist.CLIENT,bus=net.neoforged.fml.common.EventBusSubscriber.Bus.MOD)
public final class ShipSettingsKey {
    @net.neoforged.bus.api.SubscribeEvent
    public static void register(net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent event){
        event.register(ShipSettings.KEY);
        event.register(SailKeys.MAIN);
        event.register(SailKeys.JIB);
    }
}
