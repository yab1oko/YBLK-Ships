package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.CrewRoll;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/** Shares the helm's paper, wood, brass, ink and accessibility settings. */
final class CrewPanel {
    private static final Component TITLE = label("alive"), ALLIES = label("friends"), RAIDERS = label("raiders");
    private static final int HEIGHT = 51;

    private static Component label(String key) {
        return Component.translatable("hud.yblk_ships.crew." + key);
    }

    static void draw(Minecraft mc, GuiGraphics g) {
        var player = mc.player;
        if (player == null || player.isSpectator() || ViewOptions.opacity == 0) return;
        var vessel = player.isPassenger() ? player.getRootVehicle() : DeckAvatars.support(player);
        if (!(vessel instanceof Brig ship) || ship.crewRoll() == 0) return;
        var counts = CrewRoll.Counts.read(ship.crewRoll());
        var font = mc.font;
        int col = 29 + Math.max(font.width(ALLIES), font.width(RAIDERS));
        String ours = counts.friends() + " / " + counts.company();
        String theirs = counts.foes() + " / " + counts.patrol();
        int width = Math.max(col + Math.max(font.width(ours), font.width(theirs)) + 11, font.width(TITLE) + 32);
        float scale = Math.min(ViewOptions.scale, Math.min(g.guiWidth() / 310F, g.guiHeight() / 173F));
        float x = g.guiWidth() - (width + 7) * scale;
        float y = player.getActiveEffects().isEmpty() ? 7 * scale : 54;
        // A moved compass, large UI scale or compact window can occupy the same corner.
        float helmScale = Math.min(ViewOptions.scale, g.guiWidth()/205F);
        float left = Math.min(ViewOptions.x, g.guiWidth() - 205 * helmScale);
        float top = Math.min(Math.max(5 * helmScale, ViewOptions.y), g.guiHeight() - 88 * helmScale);
        if (ship.getControllingPassenger() == player && x < left + 205 * helmScale
                && y < top + 88 * helmScale && y + HEIGHT * scale > top - 5 * helmScale) {
            if (left > (width + 10) * scale) x = 7 * scale;
            else y = top + 88 * helmScale;
        }
        g.pose().pushPose();
        g.pose().translate(x, Math.min(y, g.guiHeight() - (HEIGHT + 4) * scale), 0);
        g.pose().scale(scale, scale, 1);
        g.setColor(1,1,1,ViewOptions.opacity);
        HelmInstruments.frame(g, width, HEIGHT);
        g.fill(4, 3, width - 4, 16, 0xFF50331A);
        g.drawString(font, TITLE, (width - font.width(TITLE))/2, 5, 0xFFFFDE93, false);
        g.fill(4, 16, width - 4, HEIGHT - 4, 0xFFF1D8A5);
        g.fill(7, 31, width - 7, 32, 0xFFC79E64);
        g.fill(col - 5, 18, col - 4, HEIGHT - 6, 0xFFC79E64);
        line(g, font, ALLIES, ours, 19, width, 0xFF14506A, 0xFF197E98);
        line(g, font, RAIDERS, theirs, 34, width, 0xFF932D16, 0xFFCE5132);
        g.setColor(1,1,1,1);
        g.pose().popPose();
    }

    private static void line(GuiGraphics g, Font font, Component name, String count, int y, int width, int ink, int cloth) {
        g.fill(9,y - 1,11,y + 11,0xFF50331A);
        g.fill(8,y - 1,11,y + 1,0xFFBA742A);
        g.fill(11,y,20,y + 7,ink);
        g.fill(11,y,21,y + 2,cloth);
        g.fill(18,y + 2,21,y + 5,0xFFF1D8A5);
        g.fill(19,y + 2,20,y + 3,ink);
        g.fill(19,y + 4,20,y + 5,ink);
        g.fill(19,y + 6,21,y + 7,ink);
        g.drawString(font, name, 23,y + 1,ink,false);
        g.drawString(font, count, width - 8 - font.width(count),y + 1,ink,false);
    }
}