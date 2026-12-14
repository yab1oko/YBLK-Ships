package com.yab1oko.yblkships.client;

@net.minecraftforge.fml.common.Mod.EventBusSubscriber(modid="yblk_ships",value=net.minecraftforge.api.distmarker.Dist.CLIENT,bus=net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus.MOD)
public final class ShipSettingsKey {
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public static void register(net.minecraftforge.client.event.RegisterKeyMappingsEvent event){
        event.register(ShipSettings.KEY);
        event.register(SailKeys.MAIN);
        event.register(SailKeys.JIB);
    }
}
