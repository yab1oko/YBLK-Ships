package com.yab1oko.yblkships.shipyard;

import com.yab1oko.yblkships.common.block.AngledBoatFrameBlock;
import com.yab1oko.yblkships.common.block.AngledWoodenBoatFrameBlock;
import com.yab1oko.yblkships.common.block.BoatFrame;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.common.block.ProcessedBoatFrame;
import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.FishingLaunch;
import com.yab1oko.yblkships.physics.HullCollision;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.StairsShape;

public enum LargeShipPlan {
    FISHING_LAUNCH(3, 3, 3, 3, 3),
    COASTER(4, 4, 4, 6, 6, 6, 6, 6, 6, 4, 4, 2),
    BRIG(3, 3, 3, 5, 5, 5, 7, 7, 7, 7, 7, 7, 7, 5, 5, 5, 3, 3, 3);

    public static final double BUILD_HEIGHT = 0.8;
    public final List<LargeShipPlan.Piece> pieces;
    public final int length;
    public final int width;
    private final int[] widths;

    private LargeShipPlan(int... rowWidths) {
        widths = rowWidths;
        this.width = Arrays.stream(rowWidths).max().orElseThrow();
        this.length = rowWidths.length;
        ArrayList<LargeShipPlan.Piece> list = new ArrayList<>();

        for (int row = 0; row < this.length; row++) {
            int left = -rowWidths[row] / 2;
            int right = left + rowWidths[row] - 1;

            for (int x = left; x <= right; x++) {
                boolean rim = edge(row, x) != 0;
                list.add(new LargeShipPlan.Piece(x, 0, row - this.length / 2, rim ? LargeShipPlan.Part.SIDE : LargeShipPlan.Part.FLAT));
            }
        }

        int[] stations = length == 19 ? new int[]{1, 6, 12, 16}
            : length == 12 ? new int[]{3, 9} : new int[]{1, 3};
        for (int row : stations) {
            int left = -rowWidths[row] / 2;
            for (int x : new int[]{left, left + rowWidths[row] - 1})
                list.add(new Piece(x, 1, row - length / 2, Part.CLEAT));
        }
        this.pieces = List.copyOf(list);
    }

    // At every change of beam an inner and an outer corner share an edge.
    // The second stair faces across the hull so neighbour updates keep the bend.
    private char edge(int row, int x) {
        int left = -widths[row] / 2;
        int right = left + widths[row] - 1;
        if (row == 0) return x == left ? 'a' : x == right ? 'b' : 'n';
        if (row == length-1) return x == left ? 'g' : x == right ? 'h' : 's';
        boolean north = widths[row-1] < widths[row];
        if (north || widths[row+1] < widths[row]) {
            if (x == left) return north ? 'a' : 'g';
            if (x == right) return north ? 'b' : 'h';
            if (x == left+1) return north ? 'c' : 'i';
            if (x == right-1) return north ? 'd' : 'j';
        }
        return x == left ? 'w' : x == right ? 'e' : 0;
    }

    public double offsetX() {
        return this.width % 2 == 0 ? 0.5 : 0.0;
    }

    public double offsetZ() {
        return this.length % 2 == 0 ? 0.5 : 0.0;
    }

    public int count(LargeShipPlan.Part part) {
        return (int)this.pieces.stream().filter(p -> p.part == part).count();
    }

    public BlockState state(LargeShipPlan.Piece p, VanillaWood wood, Direction forward) {
        if (p.part == Part.CLEAT) return FrameBlocks.get("cleat").defaultBlockState()
            .setValue(com.yab1oko.yblkships.common.block.CleatBlock.FACING,
                p.x < 0 ? forward.getClockWise() : forward.getCounterClockWise());
        boolean side = p.part == LargeShipPlan.Part.SIDE;
        var frame = (Block & ProcessedBoatFrame)FrameBlocks.get("wood/watercraft_frame/" + (side ? "angled/" : "flat/") + wood.getSerializedName());
        BlockState state = (BlockState)((Block)frame).defaultBlockState().setValue(frame.getProcessingProperty(), frame.getProcessingLimit());
        return side ? com.yab1oko.yblkships.common.block.SmallShipKeel.orient(
            state, edge(p.z + length/2, p.x), forward.getOpposite()) : state;
    }

    public static BlockPos position(BlockPos center, Direction forward, LargeShipPlan.Piece p) {
        return center.relative(forward, p.z).relative(forward.getCounterClockWise(), p.x).above(p.y);
    }

    public static boolean launchSupply(ItemStack stack) {
        return stack.is(Items.LEAD) || stack.is(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", "anchor")));
    }

    public static InteractionResult launch(Level level, BlockPos center, Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !ShipAssembly.hasHammer(player)) {
            return ShipAssembly.missingTools(player);
        }
        var supplies = player.getOffhandItem();
        boolean launch = supplies.is(Items.LEAD);
        if (!launchSupply(supplies)) {
            return InteractionResult.PASS;
        } else if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        } else if (level instanceof ServerLevel sea && player.mayBuild() && BoatFrame.fromBlockstate(level.getBlockState(center)) instanceof VanillaWood wood) {
            for (LargeShipPlan plan : values()) {
                if (launch == (plan == FISHING_LAUNCH)) {
                    for (Direction forward : Plane.HORIZONTAL) {
                        InteractionResult result = plan.assemble(sea, center, forward, wood, player);
                        if (result != InteractionResult.PASS) {
                            if (result.consumesAction() && !player.getAbilities().instabuild) {
                                supplies.shrink(1);
                            }

                            return result;
                        }
                    }
                }
            }

            player.displayClientMessage(Component.translatable(launch ? "ship.yblk_ships.launch_keel_hint" : "ship.yblk_ships.large_keel_hint"), true);
            return InteractionResult.FAIL;
        } else {
            return InteractionResult.FAIL;
        }
    }

    public static InteractionResult finishFrame(Level level, BlockPos last, Player player) {
        if (level instanceof ServerLevel sea && player.mayBuild()) {
            BlockState lastState = level.getBlockState(last);
            if (BoatFrame.fromBlockstate(lastState) instanceof VanillaWood wood && ProcessedBoatFrame.isFullyProcessed(lastState)) {
                boolean angled = lastState.getBlock() instanceof AngledWoodenBoatFrameBlock;

                for (LargeShipPlan plan : values()) {
                    for (Direction forward : Plane.HORIZONTAL) {
                        for (LargeShipPlan.Piece piece : plan.pieces) {
                            if (piece.y == 0 && angled == (piece.part == LargeShipPlan.Part.SIDE)) {
                                BlockPos center = last.relative(forward, -piece.z).relative(forward.getCounterClockWise(), -piece.x);
                                InteractionResult result = plan.assemble(sea, center, forward, wood, player);
                                if (result != InteractionResult.PASS) {
                                    return result;
                                }
                            }
                        }
                    }
                }

                return Drakkar.layKeel(level, last, player);
            } else {
                return InteractionResult.PASS;
            }
        } else {
            return InteractionResult.PASS;
        }
    }

    private InteractionResult assemble(ServerLevel level, BlockPos center, Direction forward, VanillaWood wood, Player player) {
        LinkedHashMap<BlockPos, BlockState> original = new LinkedHashMap<>();

        for (LargeShipPlan.Piece p : this.pieces) {
            BlockPos pos = position(center, forward, p);
            if (!level.hasChunkAt(pos) || !level.mayInteract(player, pos)) {
                break;
            }

            BlockState placed = level.getBlockState(pos);
            BlockState expected = this.state(p, wood, forward);
            if (p.part == Part.CLEAT) {
                if (!placed.is(expected.getBlock()) || placed.getValue(com.yab1oko.yblkships.common.block.CleatBlock.FACING)
                        != expected.getValue(com.yab1oko.yblkships.common.block.CleatBlock.FACING)) break;
                original.put(pos, placed);
                continue;
            }
            if (!placed.is(expected.getBlock()) || !ProcessedBoatFrame.isFullyProcessed(placed)) {
                break;
            }

            if (p.part == Part.SIDE && !com.yab1oko.yblkships.common.block.FrameTimber.joins(placed,expected)) break;

            original.put(pos, placed);
        }

        if (original.size() != this.pieces.size()) {
            return InteractionResult.PASS;
        } else {
            Entity ship;
            if (this == FISHING_LAUNCH) {
                FishingLaunch boat = (FishingLaunch)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(FishingLaunch.ID)).create(level);
                boat.setWood(wood);
                boat.assembly().begin();
                ship = boat;
            } else if (this == BRIG) {
                Brig b = Brig.create(level, false);
                b.setWood(wood);
                b.assembly().begin();
                ship = b;
            } else {
                Coaster c = (Coaster)((EntityType)BuiltInRegistries.ENTITY_TYPE.get(Coaster.ID)).create(level);
                c.setWood(wood);
                c.assembly().begin();
                ship = c;
            }

            Direction across = forward.getCounterClockWise();
            ship.moveTo(
                center.getX() + 0.5 - this.offsetX() * across.getStepX() - this.offsetZ() * forward.getStepX(),
                center.getY() + 0.8,
                center.getZ() + 0.5 - this.offsetX() * across.getStepZ() - this.offsetZ() * forward.getStepZ(),
                forward.toYRot(),
                0.0F
            );
            boolean added = false;

            try {
                // Remove the cleats first. Updating a support while its fitting
                // is still present makes Minecraft break and refund that fitting.
                for (int layer = 1; layer >= 0; layer--) {
                    for (var entry : original.entrySet()) {
                        if (entry.getKey().getY() == center.getY() + layer)
                            level.setBlock(entry.getKey(), entry.getValue().getFluidState().createLegacyBlock(), Block.UPDATE_CLIENTS);
                    }
                }
                added = !(ship instanceof HullCollision.Vessel vessel && !HullCollision.fitsAtCurrentPose(ship, vessel.hull()))
                    && level.noCollision(ship)
                    && level.addFreshEntity(ship);
            } finally {
                if (!added) {
                    original.forEach((posx, st) -> level.setBlock(posx, st, 2));
                }

                for (BlockPos posx : original.keySet()) {
                    level.updateNeighborsAt(posx, level.getBlockState(posx).getBlock());
                }
            }

            if (!added) {
                player.displayClientMessage(Component.translatable("ship.yblk_ships.keel_blocked"), true);
                return InteractionResult.FAIL;
            } else {
                ((ShipAssembly.Hull)ship).assembly().hint(player);
                return InteractionResult.CONSUME;
            }
        }
    }

    public static enum Part {
        FLAT,
        SIDE, CLEAT;
    }

    public record Piece(int x, int y, int z, LargeShipPlan.Part part) {
    }
}
