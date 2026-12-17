package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.texture.OverlayTexture;

final class ShipVertices {
    private ShipVertices() {}

    static boolean hiddenProp(String part, net.minecraft.world.entity.Entity ship, boolean distant) {
        if (!part.startsWith("deck_sample")) return false;
        int choice = ship.getUUID().hashCode() & 1;
        return distant || part.charAt(part.length()-1) != '0' + choice;
    }

    static boolean distant(net.minecraft.world.entity.Entity ship) {
        var client = net.minecraft.client.Minecraft.getInstance();
        return (client.player == null || !client.player.isScoping())
            && client.gameRenderer.getMainCamera().getPosition().distanceToSqr(ship.position()) > ViewOptions.detail * ViewOptions.detail;
    }

    // Small fittings and interior props only. Keep hull, window frames, rigging and ladders.
    static boolean fineDetail(String part) {
        return switch (part) {
            case "trim_line", "trim_gear", "cleats", "sheet_pins", "cabin_detail" -> true;
            default -> false;
        };
    }

    // Entity poses are affine. Submit the complete vertex in one call so BufferBuilder
    // can use its NEW_ENTITY fast path without intermediate vectors or format switches.
    static void emit(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                     float u, float v, float nx, float ny, float nz, float shade, int light) {
        emitColor(out, pose, x, y, z, u, v, nx, ny, nz, shade, shade, shade, light);
    }

    static void emitColor(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                          float u, float v, float nx, float ny, float nz, float r, float g, float b, int light) {
        emitRGBA(out, pose, x, y, z, u, v, nx, ny, nz, r, g, b, 1F, light);
    }

    static void emitRGBA(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
                         float u, float v, float nx, float ny, float nz,
                         float r, float g, float b, float alpha, int light) {
        var m = pose.pose();
        var n = pose.normal();
        out.addVertex(m.m00()*x + m.m10()*y + m.m20()*z + m.m30(),
                   m.m01()*x + m.m11()*y + m.m21()*z + m.m31(),
                   m.m02()*x + m.m12()*y + m.m22()*z + m.m32(),
                   net.minecraft.util.FastColor.ARGB32.colorFromFloat(alpha, r, g, b), u, v, OverlayTexture.NO_OVERLAY, light,
                   n.m00()*nx + n.m10()*ny + n.m20()*nz,
                   n.m01()*nx + n.m11()*ny + n.m21()*nz,
                   n.m02()*nx + n.m12()*ny + n.m22()*nz);
    }

    static void rigid(VertexConsumer out, PoseStack.Pose pose, DrakkarRenderer.Batch batch,
                      float payout, float shade, int light) {
        rigid(out,pose,batch,payout,shade,light,Float.NEGATIVE_INFINITY);
    }

    static float wet(float y,float line) {return 1F-.14F*net.minecraft.util.Mth.clamp((line+2F-y)*.25F,0,1);}

    static void rigid(VertexConsumer out, PoseStack.Pose pose, DrakkarRenderer.Batch batch,
                      float payout, float shade, int light,float waterline) {
        rigid(out, pose, batch, payout, shade, light, waterline, 1F);
    }

    static void rigid(VertexConsumer out, PoseStack.Pose pose, DrakkarRenderer.Batch batch,
                      float payout, float shade, int light, float waterline, float uvScale) {
        float[] v = batch.mesh().vertices();
        float[] normals = batch.normals();

        for (int i = 0, n = 0; i < v.length; i += 20, n += 3) {
            float nx = normals[n], ny = normals[n+1], nz = normals[n+2];
            for (int j = i; j < i+20; j += 5) {
                emit(out, pose, v[j], v[j+1], v[j+2], v[j+3]*uvScale, v[j+4]*uvScale+payout, nx, ny, nz, shade*wet(v[j+1],waterline), light);
            }
        }
    }
}
