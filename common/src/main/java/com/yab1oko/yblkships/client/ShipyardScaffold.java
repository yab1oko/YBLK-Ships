package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.shipyard.LargeShipPlan;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;

enum ShipyardScaffold {
    FISHING_LAUNCH(LargeShipPlan.FISHING_LAUNCH),
    COASTER(LargeShipPlan.COASTER),
    BRIG(LargeShipPlan.BRIG),
    SLOOP(com.yab1oko.yblkships.common.block.SmallShipKeel.SLOOP),
    DRAKKAR;

    private final List<ShipyardScaffold.Frame> frames = new ArrayList<>();
    private ShipyardScaffold(LargeShipPlan plan) {
        for (LargeShipPlan.Piece piece : plan.pieces) {
            if (piece.y() != 0) continue;
            BlockState state = flat();
            if (piece.part() == LargeShipPlan.Part.SIDE) {
                BlockState wooden = plan.state(piece, VanillaWood.OAK, Direction.SOUTH);
                state = angled((Direction)wooden.getValue(AngledBoatFrameBlock.FACING), (StairsShape)wooden.getValue(AngledBoatFrameBlock.SHAPE));
            }

            this.frames.add(new ShipyardScaffold.Frame(piece.x() + plan.offsetX(), piece.z() + plan.offsetZ(), state));
        }
    }

    ShipyardScaffold(com.yab1oko.yblkships.common.block.SmallShipKeel keel) {
        String[] pattern = keel.pattern();
        for (int z=0;z<pattern.length;z++) for (int x=0;x<pattern[z].length();x++) {
            char cell = pattern[z].charAt(x);
            if (cell == ' ') continue;
            BlockState frame = cell == 'f' ? flat() : com.yab1oko.yblkships.common.block.SmallShipKeel.orient(
                angled(Direction.NORTH, StairsShape.STRAIGHT),cell,Direction.NORTH);
            frames.add(new Frame(x-(pattern[z].length()-1)*.5,z-(pattern.length-1)*.5,frame));
        }
    }

    private ShipyardScaffold() {
        for (int row = 0; row < Drakkar.KEEL.size(); row++) {
            String pattern = Drakkar.KEEL.get(row);

            for (int col = 0; col < pattern.length(); col++) {
                char part = pattern.charAt(col);
                if (part != ' ') {
                    int x = 1 - col;
                    int z = row - Drakkar.KEEL.size() / 2;
                    BlockState state = flat();
                    if (part != 'f') {
                        boolean end = row == 0 || row == Drakkar.KEEL.size() - 1;
                        Direction outward = end ? (z < 0 ? Direction.NORTH : Direction.SOUTH) : (x < 0 ? Direction.WEST : Direction.EAST);
                        StairsShape shape = end && x != 0 ? (x < 0 == z < 0 ? StairsShape.INNER_LEFT : StairsShape.INNER_RIGHT) : StairsShape.STRAIGHT;
                        state = angled(outward, shape);
                    }

                    this.frames.add(new ShipyardScaffold.Frame((double)x, (double)z, state));
                }
            }
        }
    }

    private static BlockState flat() {
        return FrameBlocks.get("watercraft_frame_flat").defaultBlockState();
    }

    private static BlockState angled(Direction facing, StairsShape shape) {
        return (BlockState)((BlockState)FrameBlocks.get("watercraft_frame_angled").defaultBlockState().setValue(AngledBoatFrameBlock.FACING, facing))
            .setValue(AngledBoatFrameBlock.SHAPE, shape);
    }

    void draw(PoseStack pose, MultiBufferSource buffers, int light) {
        BlockRenderDispatcher renderer = Minecraft.getInstance().getBlockRenderer();

        for (ShipyardScaffold.Frame frame : this.frames) {
            pose.pushPose();
            pose.translate(frame.x - 0.5, this == DRAKKAR ? -1.25 : -0.8, frame.z - 0.5);
            renderer.renderSingleBlock(frame.state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
            if (frame.state.is(FrameBlocks.get("watercraft_frame_flat")) && Math.abs(frame.x) < 1.0 && Math.round(frame.z) % 3L == 0L) {
                pose.translate(0.0F, -1.0F, 0.0F);
                renderer.renderSingleBlock(FrameBlocks.get("watercraft_frame_full").defaultBlockState(), pose, buffers, light, OverlayTexture.NO_OVERLAY);
            }

            pose.popPose();
        }
    }

    private record Frame(double x, double z, BlockState state) {
    }
}
