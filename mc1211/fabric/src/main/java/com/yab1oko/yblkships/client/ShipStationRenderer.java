package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

final class ShipStationRenderer {
    private static final ShipStationRenderer.Lid CHEST = new ShipStationRenderer.Lid();

    static void draw(WoodenShip ship, int slot, BlockItem block, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        draw(block, ship.stationFacing(slot), ship.stationLit(slot), ship.lid(slot, partial), pose, buffers, light);
    }

    static void draw(BlockItem block, int facing, boolean burning, float lid, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.translate(0.5, 0.0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-90 * facing));
        pose.translate(-0.5, 0.0, -0.5);
        Minecraft mc = Minecraft.getInstance();
        if (block.getBlock() == Blocks.CHEST) {
            CHEST.angle = lid;
            mc.getBlockEntityRenderDispatcher().renderItem(CHEST, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        } else {
            BlockState state = block.getBlock().defaultBlockState();
            BooleanProperty lit = BlockStateProperties.LIT;
            if (state.hasProperty(lit)) {
                state = (BlockState)state.setValue(lit, burning);
            }

            if (state.is(Blocks.BARREL)) {
                state = (BlockState)state.setValue(BarrelBlock.FACING, Direction.UP);
            }

            mc.getBlockRenderer().renderSingleBlock(state, pose, buffers, light, OverlayTexture.NO_OVERLAY);
        }
    }

    private static final class Lid extends ChestBlockEntity {
        private float angle;

        Lid() {
            super(BlockPos.ZERO, Blocks.CHEST.defaultBlockState());
        }

        public float getOpenNess(float partialTicks) {
            return this.angle;
        }
    }
}
