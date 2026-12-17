package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.common.entity.vehicle.AbstractYblkBoatEntity;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.neoforge.client.event.RenderGuiEvent.Post;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;

@EventBusSubscriber(
    modid = "yblk_ships",
    value = {Dist.CLIENT}
)
public final class ShipWindHud {
    @SubscribeEvent
    public static void tick(net.neoforged.neoforge.client.event.ClientTickEvent.Pre event) {
        {
            SailKeys.tick(Minecraft.getInstance(), com.yab1oko.yblkships.network.PacketHandler::sendSail);
            StayRenderer.tick(Minecraft.getInstance(), com.yab1oko.yblkships.network.PacketHandler::sendCourse);
        }
    }

    @SubscribeEvent
    public static void render(Post event) {
        Minecraft mc = Minecraft.getInstance();
        com.yab1oko.yblkships.client.SeaView.draw(mc,event.getGuiGraphics());
        if (mc.player != null && !mc.options.hideGui && !mc.player.isSpectator()
            && mc.player.getVehicle() instanceof com.yab1oko.yblkships.rowboat.YblkRowboat craft && craft.getControllingPassenger() == mc.player)
            HelmInstruments.draw(mc, event.getGuiGraphics(), craft, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        Gunnery.draw(event.getGuiGraphics());
        if (mc.player != null && !mc.options.hideGui && !mc.player.isSpectator()
            && mc.player.getRootVehicle() instanceof AbstractYblkBoatEntity boat
            && !(boat instanceof com.yab1oko.yblkships.common.entity.vehicle.SloopEntity)
            && boat.getControllingPassenger() == mc.player) {
            HelmInstruments.draw(mc, event.getGuiGraphics(), boat, event.getPartialTick().getGameTimeDeltaPartialTick(true));
        }
    }
}
