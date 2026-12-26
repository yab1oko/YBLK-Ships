package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.network.DeckKeys;
import com.yab1oko.yblkships.network.DeckPose;
import com.yab1oko.yblkships.network.GunAim;
import com.yab1oko.yblkships.network.PacketHandler;
import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.physics.HullCollision;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent.LoggingOut;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent.ClientTickEvent;
import net.minecraftforge.event.TickEvent.Phase;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod.EventBusSubscriber;
import net.minecraftforge.network.PacketDistributor;

@EventBusSubscriber(
    modid = "yblk_ships",
    value = {Dist.CLIENT}
)
public final class ForgeDeckAvatars {
    static {
        Gunnery.bind(
            (ship, slot, action, elevation, traverse, powder) -> PacketHandler.send(
                PacketDistributor.SERVER.noArg(), new GunAim(ship, slot, action, elevation, traverse, powder)
            )
        );
        Gunnery.bindField(entity -> entity instanceof CannonEntity cannon && cannon.isLoaded());
    }

    private static final DeckAvatars avatars = new DeckAvatars();
    private static int shipId = -1;
    private static int lastKeys = -1;
    private static DeckWalking.Contact contact;

    public static void receive(DeckPose pose) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            if (player.getId() != pose.walker()) {
                avatars.receive(pose.walker(), pose.ship(), pose.local(), pose.lift());
            } else if (pose.local() != null || shipId == pose.ship()) {
                if (shipId != pose.ship() || pose.local() == null) {
                    lastKeys = -1;
                }

                if (shipId == pose.ship() && contact != null && pose.local() != null) {
                    contact.correct(pose.local());
                    return;
                }
                shipId = pose.ship();
                contact = pose.local() == null ? null : new DeckWalking.Contact(pose.local());
            }
        }
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent event) {
        if (event.phase == Phase.END) {
            Minecraft mc = Minecraft.getInstance();
            avatars.tick(mc.level);
            com.yab1oko.yblkships.client.SeaView.tick(mc, net.minecraftforge.fml.ModList.get()::isLoaded);
            Gunnery.tick(mc);
            DeckAvatars.localDeck(null);
            if (contact != null && mc.player != null && !mc.player.isPassenger() && mc.level != null) {
                Entity boat = mc.level.getEntity(shipId);
                if (boat instanceof HullCollision.Vessel) {
                    Options options = mc.options;
                    int keys = mc.screen == null && mc.isWindowActive()
                        ? (options.keyUp.isDown() ? 1 : 0)
                            | (options.keyDown.isDown() ? 2 : 0)
                            | (options.keyLeft.isDown() ? 4 : 0)
                            | (options.keyRight.isDown() ? 8 : 0)
                            | (options.keyJump.isDown() ? 16 : 0)
                        : 0;
                    if (keys != lastKeys) {
                        PacketHandler.send(PacketDistributor.SERVER.noArg(), new DeckKeys(shipId, keys));
                        lastKeys = keys;
                    }

                    contact.keys = keys;
                    if (!DeckWalking.step(mc.player, boat, contact)) {
                        contact = null;
                    } else {
                        DeckAvatars.localDeck(boat);
                    }
                }
            }
        }
    }

    @SubscribeEvent
    public static void logout(LoggingOut event) {
        avatars.clear();
        shipId = -1;
        lastKeys = -1;
        contact = null;
        Gunnery.stop();
    }

    @SubscribeEvent
    public static void renderLevel(RenderLevelStageEvent event) {
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES) {
            PlanScreen.project(event.getPoseStack());
        }
        if (event.getStage() == RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            SeaView.foam(event.getPoseStack(),event.getPartialTick());
            Gunnery.render(event.getPoseStack(), event.getPartialTick());
        }
    }
}
