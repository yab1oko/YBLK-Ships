package com.yab1oko.yblkships.shipyard;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import com.yab1oko.yblkships.shipyard.ShipyardPlan.Piece;

public final class PlanMaterials {
    public static Item item(String name) {
        return (Item)BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships", name));
    }
    public static Item[] supplies(ShipyardPlan p) {
        if (p.large() == LargeShipPlan.FISHING_LAUNCH) {
            return new Item[]{
                item("watercraft_frame_flat"),
                item("watercraft_frame_angled"),
                p.wood().getDeckItem(),
                p.wood().getStrippedLog(),
                item("oarlock"),
                Items.WHITE_WOOL,
                item("oar"), item("cleat")
            };
        } else if (p.large() != null) {
            return new Item[]{
                item("watercraft_frame_flat"),
                item("watercraft_frame_angled"),
                p.wood().getDeckItem(),
                p.wood().getStrippedLog(),
                item("watercraft_frame_full"),
                Items.WHITE_WOOL,
                Items.LEAD,
                item("anchor"),
                item("ship_wheel"), item("cleat")
            };
        } else if (p.drakkar()) {
            return new Item[]{
                item("watercraft_frame_flat"),
                item("watercraft_frame_angled"),
                item("oarlock"),
                p.wood().getDeckItem(),
                p.wood().getStrippedLog(),
                item("oar"),
                Items.WHITE_WOOL,
                Items.LEAD,
                item("anchor")
            };
        } else {
            return p.sloop()
                ? new Item[]{
                    item("watercraft_frame_angled"),
                    item("watercraft_frame_flat"),
                    item("cleat"),
                    p.wood().getDeckItem(),
                    p.wood().getStrippedLog(),
                    Items.WHITE_WOOL,
                    p.wood().getRailing(),
                    item("anchor"),
                    Items.LEAD
                }
                : new Item[]{item("watercraft_frame_angled"), item("watercraft_frame_flat"), item("oarlock"), p.wood().getDeckItem()};
        }
    }

    private static int cost(int stage) {
        return BuildCosts.count(Minecraft.getInstance().level, stage);
    }

    public static int[] quantities(ShipyardPlan p) {
        LayoutCounts layout = layoutCounts.computeIfAbsent(p, plan -> {
            int flat = 0, sides = 0, fittings = 0;
            for (Piece part : plan.pieces()) {
                if (part.y() != 0) fittings++;
                else if (part.state().hasProperty(com.yab1oko.yblkships.common.block.AngledBoatFrameBlock.FACING)) sides++;
                else flat++;
            }
            return new LayoutCounts(flat, sides, fittings);
        });
        int planks = 4 * (layout.flat * cost(12) + layout.sides * cost(11));
        if (p.drakkar()) {
            return new int[]{layout.flat, layout.sides, layout.fittings, planks + cost(13),
                cost(15), cost(14), cost(16), cost(17), cost(19)};
        }
        if (p.sloop()) {
            return new int[]{layout.sides, layout.flat, layout.fittings, planks + cost(1),
                cost(0) + cost(2) + cost(3) + cost(4), cost(5) + cost(6), cost(7) + cost(8), cost(9), cost(10)};
        }
        if (p.large() == null) return new int[]{layout.sides, layout.flat, layout.fittings, planks};
        if (p.large() == LargeShipPlan.FISHING_LAUNCH) {
            return new int[]{layout.flat, layout.sides, planks + cost(30), cost(32), cost(31), cost(33), cost(34), layout.fittings};
        }
        int start = p.large() == LargeShipPlan.BRIG ? 25 : 20;
        return new int[]{layout.flat, layout.sides, planks + cost(start), Math.max(2, cost(start+2)),
            cost(start+1), cost(start+3), cost(start+4), cost(35), cost(36), layout.fittings};
    }

    private record LayoutCounts(int flat, int sides, int fittings) {}
    private static final Map<ShipyardPlan, LayoutCounts> layoutCounts = new HashMap<>();
}
