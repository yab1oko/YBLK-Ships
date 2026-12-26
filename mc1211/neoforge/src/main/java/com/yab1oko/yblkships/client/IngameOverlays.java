package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;

public enum IngameOverlays {
    COMPARTMENT_STATUS(IngameOverlays::renderEntityIcons),
    SAILING_ELEMENT(IngameOverlays::renderSailingElement),
    SLOOP_CONSTRUCTION(IngameOverlays::renderSloopConstructionStatus),
    CANNON_LOAD_STATE(IngameOverlays::renderCannonLoadState);

    @FunctionalInterface
    private interface IGuiOverlay { void render(GuiGraphics graphics, float partialTick, int width, int height); }
    private final IGuiOverlay overlay;
    private final String id = this.name().toLowerCase(Locale.ROOT);

    private IngameOverlays(IGuiOverlay overlay) {
        this.overlay = overlay;
    }

    public static void registerOverlays(RegisterGuiLayersEvent event) {
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR, COMPARTMENT_STATUS);
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR, SLOOP_CONSTRUCTION);
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR, CANNON_LOAD_STATE);
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR, SAILING_ELEMENT);
    }

    private static void above(RegisterGuiLayersEvent event, net.minecraft.resources.ResourceLocation vanilla, IngameOverlays overlay) {
        event.registerAbove(vanilla, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships",overlay.id),
            (g,t)->overlay.overlay.render(g,t.getGameTimeDeltaPartialTick(true),g.guiWidth(),g.guiHeight()));
    }

    private static void renderSloopConstructionStatus(GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (setup(mc) && !mc.player.isSpectator() && mc.options.getCameraType().isFirstPerson()) {
                ShipyardOverlay.draw(mc, graphics);
            }
        }
    }

    private static void renderCannonLoadState(GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (setup(mc) && !mc.player.isSpectator() && mc.options.getCameraType().isFirstPerson()) {
                if (!Gunnery.active() && mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof CannonEntity cannon && !cannon.isLit()) {
                    Component line = Component.translatable(cannon.isLoaded() ? "ship.yblk_ships.gun_field_look" : "ship.yblk_ships.gun_need_ball");
                    graphics.drawString(mc.font, line, (width - mc.font.width(line)) / 2, height / 2 - 18, 0xFFF2D48A);
                }
            }
        }
    }

    private static void renderSailingElement(GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (setup(mc) && !mc.player.isSpectator()) {
                if (mc.player.getRootVehicle() instanceof WoodenShip ship && ship.getControllingPassenger() == mc.player) {
                    HelmInstruments.draw(mc, graphics, ship, partialTick);
                }
            }
        }
    }

    private static void renderEntityIcons(GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            Player player = mc.player;
            if (setup(mc) && !player.isSpectator() && mc.options.getCameraType().isFirstPerson()) {
                if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof CabinEntrance slot && slot.hintIcon(mc.player) >= 0) {
                    com.yab1oko.yblkships.client.ShipHint.draw(graphics, slot.hintIcon(mc.player));
                }
            }
        }
    }

    public static boolean setup(Minecraft minecraft) {
        if (!minecraft.options.hideGui && minecraft.getCameraEntity() instanceof Player) {

            return true;
        } else {
            return false;
        }
    }
}
