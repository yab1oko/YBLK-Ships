package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.ShotEffects;

import com.yab1oko.yblkships.client.render.entity.CannonRenderer;
import com.yab1oko.yblkships.client.render.entity.CannonballRenderer;
import com.yab1oko.yblkships.common.entity.YblkShipsEntities;
import com.yab1oko.yblkships.util.VanillaWood;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.world.entity.EntityType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent.RegisterRenderers;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber.Bus;

@EventBusSubscriber(
    modid = "yblk_ships",
    bus = Bus.MOD,
    value = {Dist.CLIENT}
)
public final class RenderEventHandler {
    @SubscribeEvent
    public static void oarColor(net.minecraftforge.client.event.RegisterColorHandlersEvent.Item event) {
        event.register((stack, index) -> index == 0 ? 0xFFFFEAD5 : index == 1 ? 0xFFEBCC9F : -1,
            com.yab1oko.yblkships.common.item.YblkShipsItems.OAR.get());
    }

    @SubscribeEvent
    public static void particles(net.minecraftforge.client.event.RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ShotEffects.BURST, ImpactBurst.Provider::new);
        event.registerSpriteSet(ShotEffects.SHOT_SMOKE, ShotSmoke::new);
    }

    @SubscribeEvent
    public static void registerRenderers(RegisterRenderers event) {
        event.registerEntityRenderer((EntityType)YblkShipsEntities.CABIN_ENTRANCE.get(), NoopRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.DINGHY.get(), DinghyRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.RAIDER_SLOOP.get(), ctx -> new DinghyRenderer(ctx, true));
        event.registerEntityRenderer((EntityType)YblkShipsEntities.SAILING_SLOOP.get(), ctx -> new DinghyRenderer(ctx, true));
        event.registerEntityRenderer((EntityType)YblkShipsEntities.BRIG.get(), BrigRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.RAIDER_BRIG.get(), BrigRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.COASTER.get(), CoasterRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.FISHING_LAUNCH.get(), FishingLaunchRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.DRAKKAR.get(), DrakkarRenderer::new);

        for (VanillaWood vanillaWood : VanillaWood.values()) {
            event.registerEntityRenderer((EntityType)YblkShipsEntities.SLOOPS_UNDER_CONSTRUCTION.get(vanillaWood).get(), SloopBuildRenderer::new);
        }

        event.registerEntityRenderer(YblkShipsEntities.WRECK_CHEST.get(), com.yab1oko.yblkships.client.WreckChestRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.CANNONBALL_ENTITY.get(), CannonballRenderer::new);
        event.registerEntityRenderer((EntityType)YblkShipsEntities.CANNON_ENTITY.get(), CannonRenderer::new);
    }
}
