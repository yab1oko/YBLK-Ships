package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.SailOrder;
import java.util.function.Consumer;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import org.lwjgl.glfw.GLFW;

public final class SailKeys {
    public static final KeyMapping MAIN = new KeyMapping("key.yblk_ships.main", GLFW.GLFW_KEY_G, "YBLK Ships");
    public static final KeyMapping JIB = new KeyMapping("key.yblk_ships.jib", GLFW.GLFW_KEY_H, "YBLK Ships");

    public static void tick(Minecraft mc, Consumer<SailOrder> send) {
        handle(mc, MAIN, false, send);
        handle(mc, JIB, true, send);
    }

    private static void handle(Minecraft mc, KeyMapping key, boolean jib, Consumer<SailOrder> send) {
        while (key.consumeClick()) {
            if (mc.screen != null || mc.player == null || mc.player.isSpectator()) continue;
            Entity ship = mc.player.getRootVehicle();
            if (ship.getControllingPassenger() == mc.player && SailOrder.icon(ship, jib) >= 0)
                send.accept(new SailOrder(ship.getId(), jib));
        }
    }

    static void draw(GuiGraphics g, Entity ship, int y) {
        if (!ViewOptions.hints) return;
        int x = button(g, ship, MAIN, false, 0, y);
        x = button(g, ship, JIB, true, x, y);
        if (ship instanceof com.yab1oko.yblkships.drakkar.Coaster coaster
                && !coaster.sailOpen() && !coaster.jibOpen()) {
            var mc = Minecraft.getInstance();
            var back = Component.translatable("hud.yblk_ships.astern", mc.options.keyDown.getTranslatedKeyMessage());
            g.fill(x, y, x + mc.font.width(back) + 10, y+14, 0xDE111B23);
            g.drawString(mc.font, back, x+5, y+3, 0xFFF8E7C7);
        }
    }

    private static int button(GuiGraphics g, Entity ship, KeyMapping key, boolean jib, int x, int y) {
        int icon = SailOrder.icon(ship, jib);
        if (icon < 0 || key.isUnbound()) return x;
        var font = Minecraft.getInstance().font;
        var name = Component.translatable(key.getName());
        var binding = key.getTranslatedKeyMessage();
        int w = font.width(binding) + 8;
        int end = x + w + font.width(name) + 20;
        g.fill(x, y, end, y+14, 0xDE111B23);
        g.fill(x+1, y+1, x+w, y+13, 0xFFEACD94);
        g.drawString(font, binding, x+4, y+3, 0xFF442B17, false);
        ShipHint.drawAt(g, icon == 16 ? 2 : 16, x+w+8, y+7);
        g.drawString(font, name, x+w+15, y+3, icon == 16 ? 0xFFA3E6CD : 0xFFDFD4BE);
        return end+3;
    }
}
