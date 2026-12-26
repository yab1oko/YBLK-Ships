package com.yab1oko.yblkships.events;

import com.yab1oko.yblkships.drakkar.Cabins;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import net.minecraft.world.InteractionResult;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "yblk_ships",
    bus = Bus.GAME
)
public final class ForgeEventHandler {
    @SubscribeEvent
    public static void onBlockClick(RightClickBlock event) {
        InteractionResult result = ShipHardware.tie(event.getEntity(), event.getHand(), event.getPos());
        if (result == InteractionResult.PASS) {
            result = Cabins.useExit(event.getEntity(), event.getPos());
            if (!result.consumesAction()) return;
        }
        event.setCancellationResult(result);
        event.setCanceled(true);
    }
}
