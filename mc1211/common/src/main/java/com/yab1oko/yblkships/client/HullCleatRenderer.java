package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.ShipHardware;
import net.minecraft.util.Mth;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

final class HullCleatRenderer {
    static <T extends Entity & ShipHardware.Owner> void draw(T ship, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(ship instanceof Drakkar d && !d.ready())) {
            if (!(ship instanceof Brig b && b.assembly().stage() < 2)) {
                if (!ship.hardware().cleats().isEmpty()) {
                    StayRenderer.draw(ship,yaw,partial,pose,buffers,light);
                    if (!ShipVertices.distant(ship) && (ship instanceof Drakkar || ship instanceof com.yab1oko.yblkships.drakkar.FishingLaunch)) {
                        for (Vec3 cleat : ship.hardware().cleats()) {
                            Vec3 start = cleat.yRot(-yaw * (float) (Math.PI / 180.0));
                            pose.pushPose();
                            pose.translate(start.x, start.y, start.z);
                            float cant = ship instanceof Drakkar ? 0F : Math.signum((float)cleat.x) * (cleat.z > 0 ? -13F : 2F);
                            pose.mulPose(Axis.YP.rotationDegrees(90.0F - yaw + cant));
                            float size = ship instanceof Drakkar ? 1F : .82F;
                            pose.scale(size, size, size);
                            pose.translate(-0.5, 0.0, -0.1875);
                            Minecraft.getInstance()
                                .getBlockRenderer()
                                .renderSingleBlock(FrameBlocks.get("cleat").defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
                            pose.popPose();
                        }
                    }

                    ShipHardware hardware = ship.hardware();
                    for (ShipHardware.Line line : hardware.lines()) {
                        Vec3 a = hardware.cleats().get(line.index()).yRot(-yaw * Mth.DEG_TO_RAD);
                        Vec3 b = Vec3.atCenterOf(line.dock()).subtract(ship.getPosition(partial));
                        double sag = .06 + Math.min(3, Math.sqrt(Math.max(0, line.length() - a.distanceTo(b)) * line.length()));
                        HempLine.drawCurve(pose, buffers, a, b, .024, sag, light, light,null,ShipWood.of(ship));
                    }
                    if (ShipVertices.distant(ship)) return;
                    Vec3 origin, end;
                    {
                        Player holder = ship.level()
                            .getNearestPlayer(
                                ship.getX(),
                                ship.getY(),
                                ship.getZ(),
                                12.0,
                                p -> p instanceof Player user
                                    && (hardware.selectedCleat(user.getMainHandItem()) >= 0 || hardware.selectedCleat(user.getOffhandItem()) >= 0)
                            );
                        if (holder == null) {
                            return;
                        }

                        int index = hardware.selectedCleat(holder.getMainHandItem());
                        if (index < 0) {
                            index = hardware.selectedCleat(holder.getOffhandItem());
                        }

                        if (index < 0) {
                            return;
                        }

                        origin = hardware.cleats().get(index);
                        end = holder.getRopeHoldPosition(partial);
                    }

                    Vec3 start = origin.yRot(-yaw * (float) (Math.PI / 180.0));
                    HempLine.drawCurve(pose, buffers, start, end.subtract(ship.getPosition(partial)), 0.024, 0.55, light, light,null,ShipWood.of(ship));
                }
            }
        }
    }
}
