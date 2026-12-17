package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.drakkar.ShotEffects;

import com.yab1oko.yblkships.client.BrigRenderer;
import com.yab1oko.yblkships.client.CoasterRenderer;
import com.yab1oko.yblkships.client.DeckAvatars;
import com.yab1oko.yblkships.client.DinghyRenderer;
import com.yab1oko.yblkships.client.DrakkarRenderer;
import com.yab1oko.yblkships.client.FishingLaunchRenderer;
import com.yab1oko.yblkships.client.Gunnery;
import com.yab1oko.yblkships.client.HelmInstruments;
import com.yab1oko.yblkships.client.ShipyardOverlay;
import com.yab1oko.yblkships.client.SloopBuildRenderer;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import com.yab1oko.yblkships.fabric.client.ShipClientOptions;
import com.yab1oko.yblkships.physics.DimensionWind;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.physics.WindField;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.rendering.v1.EntityRendererRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.entity.NoopRenderer;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

public final class ShipRendering implements ClientModInitializer {
    private final DeckAvatars remoteWalkers = new DeckAvatars();
    private int deckId = -1;
    private com.yab1oko.yblkships.physics.DeckWalking.Contact contact;
    private int sentDeckKeys = -1;
    private SailingShip previous;
    private int previousKeys;

    public void onInitializeClient() {
        net.fabricmc.fabric.api.client.rendering.v1.ColorProviderRegistry.ITEM.register(
            (stack, index) -> index == 0 ? 0xFFFFEAD5 : index == 1 ? 0xFFEBCC9F : -1, FabricShips.oar());
        net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
            .register(ShotEffects.BURST, sprites -> new com.yab1oko.yblkships.client.ImpactBurst.Provider(sprites));
        net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry.getInstance()
            .register(ShotEffects.SHOT_SMOKE, sprites -> new com.yab1oko.yblkships.client.ShotSmoke(sprites));
        ShipClientOptions.load();
        net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(com.yab1oko.yblkships.client.ShipSettings.KEY);
        net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(com.yab1oko.yblkships.client.SailKeys.MAIN);
        net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper.registerKeyBinding(com.yab1oko.yblkships.client.SailKeys.JIB);
        ClientTickEvents.START_CLIENT_TICK.register(mc -> com.yab1oko.yblkships.client.SailKeys.tick(mc, order -> {
            ClientPlayNetworking.send(new ShipPayload<>(ShipPayload.SAIL_ORDER,order));
        }));
        ClientTickEvents.START_CLIENT_TICK.register(mc -> com.yab1oko.yblkships.client.StayRenderer.tick(mc,course -> {
            ClientPlayNetworking.send(new ShipPayload<>(ShipPayload.COURSE,course));
        }));
        net.minecraft.client.gui.screens.MenuScreens.<com.yab1oko.yblkships.drakkar.SailMenu,com.yab1oko.yblkships.client.ChartScreen>register(com.yab1oko.yblkships.drakkar.SailMenu.type,
            (menu,inventory,title)->new com.yab1oko.yblkships.client.ChartScreen(menu,inventory,title,course -> {
                ClientPlayNetworking.send(new ShipPayload<>(ShipPayload.COURSE,course));
            }));
        Gunnery.bind((ship, slot, action, elevation, traverse, powder) -> {
            ClientPlayNetworking.send(new ShipPayload<>(ShipPayload.GUN_AIM,new ShipPayload.Aim(ship,slot,action,elevation,traverse,powder)));
        });
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> com.yab1oko.yblkships.client.SeaView.foam(context.matrixStack(), context.tickCounter().getGameTimeDeltaPartialTick(false)));
        WorldRenderEvents.AFTER_TRANSLUCENT.register(context -> Gunnery.render(context.matrixStack(), context.tickCounter().getGameTimeDeltaPartialTick(false)));
        ClientPlayNetworking.registerGlobalReceiver(ShipPayload.WIND,(msg,ctx)->{
            var mc=ctx.client();
            var w=msg.body();
            if(mc.level!=null && mc.level.dimension().location().equals(w.dimension()))
                DimensionWind.receive(mc.level,new WindField(w.speed(),w.yaw()),w.flags(),w.interval());
        });
        HudRenderCallback.EVENT
            .register(
                (HudRenderCallback)(gui, partial) -> {
                    Minecraft mc = Minecraft.getInstance();
                    if (mc.player != null && !mc.options.hideGui) {
                        com.yab1oko.yblkships.client.SeaView.draw(mc,gui);
        Gunnery.draw(gui);
                        if (!ShipyardOverlay.draw(mc, gui)) {
                            if (!mc.player.isSpectator()
                                && mc.options.getCameraType().isFirstPerson()
                                && mc.hitResult instanceof EntityHitResult target
                                && target.getEntity() instanceof CabinEntrance slot
                                && slot.hintIcon(mc.player) >= 0) {
                                com.yab1oko.yblkships.client.ShipHint.draw(gui, slot.hintIcon(mc.player));
                            }

                            if (!mc.player.isSpectator() && mc.options.getCameraType().isFirstPerson() && mc.hitResult instanceof FittingHit hit) {
                                int icon = hit.icon(mc.player);
                                com.yab1oko.yblkships.client.ShipHint.draw(gui, icon);
                            }

                            Entity vessel = mc.player.getVehicle();
                            if (vessel instanceof SailingShip s && s.pilot() == mc.player
                                || vessel instanceof com.yab1oko.yblkships.rowboat.YblkRowboat craft && craft.getControllingPassenger() == mc.player
                                || vessel instanceof WoodenShip b && b.getControllingPassenger() == mc.player) {
                                HelmInstruments.draw(mc, gui, vessel, partial.getGameTimeDeltaPartialTick(false));
                            }

                        }
                    }
                }
            );
        ClientPlayNetworking.registerGlobalReceiver(ShipPayload.HAUL,(msg,ctx)->{
            var h=msg.body();
            com.yab1oko.yblkships.client.HaulAnimation.begin(h.actor(),h.main(),h.station());
        });
        ClientPlayNetworking.registerGlobalReceiver(ShipPayload.DECK,(msg,ctx)->{
            var mc=ctx.client();
            var d=msg.body();
            int walkerId=d.walker(), id=d.ship();
            Vec3 local=d.local();
            float lift=d.lift();
                if (mc.player != null) {
                    if (walkerId != mc.player.getId()) {
                        this.remoteWalkers.receive(walkerId, id, local, lift);
                    } else if (local != null || id == this.deckId) {
                        if (id != this.deckId || local == null) {
                            this.sentDeckKeys = -1;
                        }

                        if (id == this.deckId && contact != null && local != null) {
                            contact.correct(local);
                            return;
                        }
                        this.deckId = local == null ? -1 : id;
                        this.contact = local == null ? null : new com.yab1oko.yblkships.physics.DeckWalking.Contact(local);
                    }
                }
        });
        ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(h, mc) -> {
            this.deckId = -1;
            this.contact = null;
            this.sentDeckKeys = -1;
            this.remoteWalkers.clear();
            Gunnery.stop();
        });
        ClientTickEvents.END_CLIENT_TICK
            .register(
                (EndTick)mc -> {
                    DeckAvatars.localDeck(null);
                    if (this.contact != null && mc.player != null && !mc.player.isPassenger() && mc.level != null) {
                        Entity ship = mc.level.getEntity(this.deckId);
                        if (ship instanceof HullCollision.Vessel) {
                            Options options = mc.options;
                            int keys = mc.screen == null && mc.isWindowActive()
                                ? (options.keyUp.isDown() ? 1 : 0)
                                    | (options.keyDown.isDown() ? 2 : 0)
                                    | (options.keyLeft.isDown() ? 4 : 0)
                                    | (options.keyRight.isDown() ? 8 : 0)
                                    | (options.keyJump.isDown() ? 16 : 0)
                                : 0;
                            this.contact.keys = keys;
                            if (keys != this.sentDeckKeys) {
                                ClientPlayNetworking.send(new ShipPayload<>(ShipPayload.DECK_INPUT,new ShipPayload.Keys(this.deckId,keys)));
                                this.sentDeckKeys = keys;
                            }

                            if (!com.yab1oko.yblkships.physics.DeckWalking.step(mc.player, ship, this.contact)) {
                                this.contact = null;
                            } else {
                                DeckAvatars.localDeck(ship);
                            }
                        }
                    }
                }
            );
        ClientTickEvents.END_CLIENT_TICK.register((EndTick)mc -> {
            this.remoteWalkers.tick(mc.level);
            com.yab1oko.yblkships.client.SeaView.tick(mc, net.fabricmc.loader.api.FabricLoader.getInstance()::isModLoaded);
            Gunnery.tick(mc);
        });
        EntityRendererRegistry.register(FabricShips.wreckChest, com.yab1oko.yblkships.client.WreckChestRenderer::new);
        EntityRendererRegistry.register(FabricShips.projectile, ThrownItemRenderer::new);
        EntityRendererRegistry.register(FabricShips.cabinEntrance, NoopRenderer::new);
        EntityRendererRegistry.register(FabricShips.dinghy, DinghyRenderer::new);
        EntityRendererRegistry.register(FabricShips.raidSloop, ctx -> new DinghyRenderer(ctx, true));
        EntityRendererRegistry.register(FabricShips.sailingSloop, ctx -> new DinghyRenderer(ctx, true));
        EntityRendererRegistry.register(FabricShips.brig, BrigRenderer::new);
        EntityRendererRegistry.register(FabricShips.raiderBrig, BrigRenderer::new);
        EntityRendererRegistry.register(FabricShips.coaster, CoasterRenderer::new);
        EntityRendererRegistry.register(FabricShips.fishingLaunch, FishingLaunchRenderer::new);
        EntityRendererRegistry.register(FabricShips.drakkar, DrakkarRenderer::new);
        FabricShips.SLOOP_BUILDS.values().forEach(type -> EntityRendererRegistry.register(type, SloopBuildRenderer::new));
        FabricShips.TYPES.forEach((name, type) -> EntityRendererRegistry.register(type, NoopRenderer::new));
        ClientTickEvents.END_CLIENT_TICK
            .register(
                (EndTick)client -> {
                    if (client.player != null && client.player.getVehicle() instanceof SailingShip ship && ship.pilot() == client.player) {
                        Options keys = client.options;
                        int state = (keys.keyUp.isDown() ? 1 : 0)
                            | (keys.keyDown.isDown() ? 2 : 0)
                            | (keys.keyLeft.isDown() ? 4 : 0)
                            | (keys.keyRight.isDown() ? 8 : 0);
                        if (this.previous != ship || state != this.previousKeys) {
                            ClientPlayNetworking.send(new ShipPayload<>(ShipPayload.INPUT,new ShipPayload.Keys(ship.getId(),state)));
                            this.previous = ship;
                            this.previousKeys = state;
                        }
                    } else {
                        this.previous = null;
                    }
                }
            );
    }
}
