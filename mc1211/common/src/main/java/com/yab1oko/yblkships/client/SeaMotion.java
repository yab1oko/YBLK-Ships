package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.vehicle.Boat;

final class SeaMotion {
    private SeaMotion() {
    }

    static void apply(Boat boat, float partial, PoseStack pose) {
        if (OceanMotion.active(boat)) return;
        if (boat.isInWater() && !boat.isUnderWater() && !DeckAvatars.onDeck(boat)
            && (net.minecraft.client.Minecraft.getInstance().player == null
                || net.minecraft.client.Minecraft.getInstance().player.getRootVehicle() != boat)) {
            double length = SeaView.Waterline.of(boat).bow();
            float response = (float)Math.sqrt(2.4 / length);
            float sea = 1 + .48F*boat.level().getRainLevel(partial) + .55F*boat.level().getThunderLevel(partial);
            float phase = (boat.tickCount+partial)*(.033F+.041F*response) + (boat.getUUID().hashCode() & 255)*.02454F;
            float swell = Mth.sin(phase) + .29F*Mth.sin(phase*1.67F+.7F);
            float chop = Mth.cos(phase*.83F) + .24F*Mth.cos(phase*2.35F);
            // Keep the seat and hull together on occupied vessels.
            if (boat.isVehicle()) sea *= .52F;
            pose.translate(0, .035*sea*response*swell, 0);
            pose.mulPose(Axis.ZP.rotationDegrees(1.18F*sea*response*chop));
            pose.mulPose(Axis.XP.rotationDegrees(.67F*sea*response*swell));
        }
    }
}
