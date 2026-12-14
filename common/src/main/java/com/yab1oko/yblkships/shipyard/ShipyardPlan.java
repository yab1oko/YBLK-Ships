package com.yab1oko.yblkships.shipyard;

import com.yab1oko.yblkships.common.block.SmallShipKeel;
import com.yab1oko.yblkships.common.block.CleatBlock;
import com.yab1oko.yblkships.common.block.FrameBlocks;
import com.yab1oko.yblkships.common.block.OarlockBlock;
import com.yab1oko.yblkships.common.block.ProcessedBoatFrame;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public record ShipyardPlan(boolean sloop, VanillaWood wood, boolean drakkar, LargeShipPlan large) {
    public int width() { return large != null ? large.width : drakkar ? 3 : sloop ? 4 : 3; }
    public int length() { return large != null ? large.length : drakkar ? Drakkar.KEEL.size() : sloop ? 8 : 3; }
    public int column(int x) { return large == null ? x : width()-1-(x+width()/2); }
    public int row(int z) { return large == null ? z : length()-1-(z+length()/2); }

    public static final List<ShipyardPlan> GUIDES = List.of(
        new ShipyardPlan(false, VanillaWood.OAK, false, null),
        new ShipyardPlan(true, VanillaWood.OAK, false, null),
        new ShipyardPlan(false, VanillaWood.SPRUCE, true, null),
        new ShipyardPlan(false, VanillaWood.OAK, false, LargeShipPlan.COASTER),
        new ShipyardPlan(false, VanillaWood.OAK, false, LargeShipPlan.BRIG),
        new ShipyardPlan(false, VanillaWood.OAK, false, LargeShipPlan.FISHING_LAUNCH)
    );

    public record Piece(int x, int y, int z, BlockState state) {}

    public List<Piece> pieces() {
        if (large != null) {
            return large
                .pieces
                .stream()
                .map(p -> new Piece(p.x(), p.y(), p.z(), large.state(p, wood, Direction.SOUTH)))
                .toList();
        } else {
            String[] rows = drakkar
                ? Drakkar.KEEL.toArray(String[]::new)
                : (sloop ? SmallShipKeel.SLOOP.pattern() : SmallShipKeel.ROWBOAT.pattern());
            ArrayList<Piece> pieces = new ArrayList<>();

            for (int z = 0; z < rows.length; z++) {
                for (int x = 0; x < rows[z].length(); x++) {
                    char c = rows[z].charAt(x);
                    if (c != ' ') {
                        String kind = c == 'f' ? "flat" : "angled";
                        Block block = FrameBlocks.get("wood/watercraft_frame/" + kind + "/" + wood.getSerializedName());
                        ProcessedBoatFrame frame = (ProcessedBoatFrame)block;
                        BlockState state = (BlockState)block.defaultBlockState().setValue(frame.getProcessingProperty(), frame.getProcessingLimit());
                        if (c != 'f') {
                            state = SmallShipKeel.orient(state, c, Direction.NORTH);
                        }

                        pieces.add(new Piece(x, 0, z, state));
                        if (drakkar ? Drakkar.needsOarlock(z, x) : (sloop ? SmallShipKeel.SLOOP : SmallShipKeel.ROWBOAT).needsFitting(z, x)) {
                            BlockState fitting = (BlockState)FrameBlocks.get(sloop ? "cleat" : "oarlock")
                                .defaultBlockState()
                                .setValue(sloop ? CleatBlock.FACING : OarlockBlock.FACING, x == 0 ? Direction.WEST : Direction.EAST);
                            pieces.add(new Piece(x, 1, z, fitting));
                        }
                    }
                }
            }

            return pieces;
        }
    }
}
