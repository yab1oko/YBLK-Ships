package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.common.entity.CannonEntity;
import com.yab1oko.yblkships.common.entity.IHaveIcons;
import com.yab1oko.yblkships.common.entity.vehicle.SloopEntity;
import com.yab1oko.yblkships.common.entity.vehiclehelper.compartment.EmptyCompartmentEntity;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import com.yab1oko.yblkships.util.CommonHelper;
import java.awt.Color;
import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;




public enum IngameOverlays {
    COMPARTMENT_STATUS(IngameOverlays::renderEntityIcons),
    PASSENGER_STATUS(IngameOverlays::renderPassengerStatus),
    SAILING_ELEMENT(IngameOverlays::renderSailingElement),
    SLOOP_CONSTRUCTION(IngameOverlays::renderSloopConstructionStatus),
    CANNON_LOAD_STATE(IngameOverlays::renderCannonLoadState);

    public static final Component PRESS_BUTTON = Component.translatable("press_button");
    public static final Component EJECT_PASSENGERS = Component.translatable("eject_passengers");
    public static final int MAGIC_STRING_COLOR = 16777215;
    @FunctionalInterface
    private interface IGuiOverlay { void render(GuiGraphics graphics, float partialTick, int width, int height); }
    private final IGuiOverlay overlay;
    private final String id = this.name().toLowerCase(Locale.ROOT);

    private IngameOverlays(IGuiOverlay overlay) {
        this.overlay = overlay;
    }

    public static void registerOverlays(RegisterGuiLayersEvent event) {
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR, COMPARTMENT_STATUS);
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR, PASSENGER_STATUS);
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR, SLOOP_CONSTRUCTION);
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.CROSSHAIR, CANNON_LOAD_STATE);
        above(event, net.neoforged.neoforge.client.gui.VanillaGuiLayers.HOTBAR, SAILING_ELEMENT);
    }

    private static void above(RegisterGuiLayersEvent event, net.minecraft.resources.ResourceLocation vanilla, IngameOverlays overlay) {
        event.registerAbove(vanilla, net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("yblk_ships",overlay.id),
            (g,t)->overlay.overlay.render(g,t.getGameTimeDeltaPartialTick(true),g.guiWidth(),g.guiHeight()));
    }

    private static void renderPassengerStatus(GuiGraphics graphics, float partialTick, int width, int height) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) {
            if (setup(mc) && !mc.player.isSpectator() && mc.options.getCameraType().isFirstPerson()) {
                Entity entity = CommonHelper.getEntity(mc.hitResult);
                if (entity != null) {
                    PoseStack stack = graphics.pose();
                    if (entity.getVehicle() instanceof EmptyCompartmentEntity
                        || entity instanceof EmptyCompartmentEntity compartment && compartment.hasPassenger(e -> true)) {
                        if ((entity instanceof EmptyCompartmentEntity || entity instanceof LivingEntity) && !(entity instanceof ArmorStand)) {
                            if (!(entity instanceof EmptyCompartmentEntity compartmentx && compartmentx.getFirstPassenger() instanceof ArmorStand)) {
                                stack.pushPose();
                                stack.translate(width / 2.0F, height / 2.0F - 15.0F, 0.0F);
                                stack.scale(1.0F, 1.0F, 1.0F);
                                String string = PRESS_BUTTON.getString()
                                    + " "
                                    + mc.options.keyShift.getTranslatedKeyMessage().getString()
                                    + " + "
                                    + mc.options.keyUse.getTranslatedKeyMessage().getString()
                                    + " "
                                    + EJECT_PASSENGERS.getString();
                                graphics.drawString(mc.font, string, -mc.font.width(string) / 2, 0, Color.WHITE.getRGB(), true);
                                stack.popPose();
                            }
                        }
                    }
                }
            }
        }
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
                if (!Gunnery.active() && CommonHelper.getEntity(mc.hitResult) instanceof CannonEntity cannon && !cannon.isLit()) {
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
                } else if (mc.player.getRootVehicle() instanceof SloopEntity sloop && sloop.getPilotCompartment() != null
                        && sloop.getPilotCompartment().getFirstPassenger() == mc.player) {
                    HelmInstruments.draw(mc, graphics, sloop, partialTick);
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
                } else {
                    Entity entity = CommonHelper.getEntity(mc.hitResult);
                    if (entity instanceof IHaveIcons) {
                        int row = 0;
                        for (IconState state : ((IHaveIcons)entity).getIconStates(player)) {
                            int icon = switch (state) {
                                case HELM -> 0;
                                case BLOCK -> 1;
                                case SAIL_ARROW_UP -> 2;
                                case SAIL_ARROW_DOWN -> 16;
                                case PADDLE -> 5;
                                case SEAT -> 4;
                                case EJECT -> 6;
                                case LEAD -> 14;
                                case ANCHOR_ARROW_UP -> 17;
                                case ANCHOR_ARROW_DOWN -> 9;
                                case BRUSH -> 7;
                                case HAMMER -> 8;
                                default -> -1;
                            };
                            if (icon >= 0) ShipHint.prompt(graphics, icon, row++);
                        }
                    }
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

    public static enum IconState {
        NONE,
        HELM,
        BLOCK,
        SAIL_ARROW_UP,
        SAIL_ARROW_DOWN,
        PADDLE,
        SEAT,
        EJECT,
        LEAD,
        ANCHOR_ARROW_UP,
        ANCHOR_ARROW_DOWN,
        BRUSH,
        HAMMER;
    }
}
