package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.CrewPost;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Each airborne sailor has a separate line. The rig and the sailor use
 * different reference frames as the decks drift apart. */
final class BoardingLine {
    static final float ANGLE = -2.72F;

    private BoardingLine() {}

    static float grip(float t) {
        float w = Mth.clamp(Math.min((t + .15F) / .20F, (1 - t) / .18F), 0, 1);
        return w * w * (3 - 2 * w);
    }

    // The cleats sit inboard of the yard tips. Match the rig pivots and
    // authored model scale, then apply roll and pitch only to this endpoint.
    private static Vec3 yard(WoodenShip ship, int side, int slot, float partial) {
        boolean fore = slot>0;
        double inset = slot==0 ? .68 : 1;
        Vec3 point;
        if (ship instanceof Brig b) {
            float angle = 11.5F + Mth.clamp(b.windSheet(partial), -40F, 40F);
            point = new Vec3(side * (fore ? 65 : 70) * 1.12 * inset, fore ? 103 : 123, side * 13)
                    .yRot(angle * Mth.DEG_TO_RAD).add(0, 0, fore ? 58 : -45).scale(1.0 / 16);
        } else if (ship instanceof Coaster co) {
            float angle = 13 + Mth.clamp(co.windSheet(partial), -40F, 40F);
            point = new Vec3(side * (fore ? 44 : 50) * inset, fore ? 85 : 103, 4 + side * (fore ? 10 : 11))
                    .yRot(angle * Mth.DEG_TO_RAD).add(0, 0, fore ? 48 : -37).scale(1.0 / 16).add(0, 1.05, 0);
        } else if (ship instanceof Drakkar d) {
            point = new Vec3(side * (31 - (slot+1)*6), 55.4, 0).yRot(d.windSheet(partial) * Mth.DEG_TO_RAD)
                    .add(0, 0, 1.6).scale(.09375).add(0, .32, 0);
        } else return null;
        PoseStack sea = new PoseStack();
        SeaMotion.apply(ship, partial, sea);
        Vector3f anchor = sea.last().pose().transformPosition(point.toVector3f());
        return new Vec3(anchor).yRot(-Mth.rotLerp(partial, ship.yRotO, ship.getYRot()) * Mth.DEG_TO_RAD);
    }

    static void draw(WoodenShip ship, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        int side = CrewPost.swingSide(ship);
        if (side == 0) return;
        for (var passenger : ship.getPassengers()) {
            if (!(passenger instanceof Mob actor) || !CrewPost.crossing(ship, actor)) continue;
            float t = CrewPost.progress(ship, actor, partial);
            float weight = grip(t);
            if (weight <= 0) continue;
            Vec3 top = yard(ship, side, CrewPost.ropeSlot(ship,actor), partial);
            if (top == null) return;
            float body = Mth.rotLerp(partial, actor.yBodyRotO, actor.yBodyRot);
            int hand = actor.getMainArm() == HumanoidArm.RIGHT ? 1 : -1;
            Vec3 shoulder = RowingAnimation.renderPosition(actor, partial)
                    .subtract(RowingAnimation.renderPosition(ship, partial)).add(0, 1.375, 0);
            Vec3 fist = shoulder.add(new Vec3(hand * .3125, -.60 * Mth.cos(ANGLE), -.60 * Mth.sin(ANGLE))
                    .yRot(-body * Mth.DEG_TO_RAD));
            Vec3 end = top.lerp(fist, weight);
            Vec3 tail = end.add(new Vec3(0, -.54, -.23 * Mth.sin(t * Mth.PI))
                    .yRot(-body * Mth.DEG_TO_RAD).scale(weight));
            HempLine.drawCurve(pose, buffers, top, end, .035, .24 * (1 - weight), light, light, null, ship.wood());
            HempLine.drawCurve(pose, buffers, end, tail, .035, .10, light, light, null, ship.wood());
        }
    }
}