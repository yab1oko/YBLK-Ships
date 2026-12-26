package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.shipyard.ShipAssembly;
import com.yab1oko.yblkships.shipyard.SloopBuild;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.EntityHitResult;

public final class ShipyardOverlay {
    public static boolean draw(Minecraft mc, GuiGraphics graphics) {
        if (mc.player != null) PlanScreen.progress(mc, graphics);
        if (mc.player != null && !mc.player.isSpectator() && mc.hitResult instanceof EntityHitResult hit) {
            var target = hit.getEntity();
            if (target instanceof CabinEntrance site && site.role() == 180) target = site.workOwner();
            int step;
            int total;
            ItemStack stack;
            String partx;
            if (target instanceof ShipAssembly.Hull hull && !hull.assembly().ready()) {
                ShipAssembly build = hull.assembly();
                stack = build.requirement();
                partx = build.workName();
                step = build.stage() + 1;
                total = build.stages();
            } else if (target instanceof SloopBuild build) {
                stack = build.requirement();
                partx = build.workName();
                step = build.step() + 1;
                total = 11;
            } else {
                if (!(target instanceof Drakkar drakkar) || drakkar.ready()) {
                    return false;
                }

                stack = drakkar.requirement();
                partx = drakkar.workName();
                step = drakkar.buildStep();
                total = drakkar.buildSteps();
            }

            int x = graphics.guiWidth() / 2 + 5;
            int y = graphics.guiHeight() / 2 - 18;
            MutableComponent label = Component.translatable("yard.yblk_ships." + partx).append("  " + step + "/" + total);
            int have = mc.player.getInventory().countItem(stack.getItem());
            int missing = mc.player.getAbilities().instabuild ? 0 : Math.max(0, stack.getCount()-have);
            graphics.drawCenteredString(mc.font, label, x - 5, y + 32, 16777215);
            graphics.drawCenteredString(mc.font, stack.getHoverName().copy().append(" × "+stack.getCount())
                .append(missing>0 ? Component.translatable("chart.yblk_ships.missing",missing) : Component.empty()),
                x-5,y+44,missing>0 ? 0xffff8980 : 0xffb7efad);
            graphics.renderFakeItem(stack, x, y);
            graphics.renderItemDecorations(mc.font, stack, x, y, Integer.toString(stack.getCount()));
            return true;
        }
        return false;
    }
}
