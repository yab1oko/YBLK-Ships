package com.yab1oko.yblkships.shipyard;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Read the same recipe prices as the hull, in interaction order rather than inventory order. */
public final class BuildSteps {
    public record Operation(Component name, ItemStack stack) {}
    private static int cost(int id) {return BuildCosts.count(Minecraft.getInstance().level,id);}
    private static void add(List<Operation> out,String key,Item item,int count) {
        out.add(new Operation(Component.translatable("yard.yblk_ships."+key),new ItemStack(item,count)));
    }
    public static List<Operation> assembly(ShipyardPlan plan) {
        var out=new ArrayList<Operation>();
        var wood=plan.wood();
        Item deck=wood.getDeckItem(), log=wood.getStrippedLog();
        Item anchor=PlanMaterials.item("anchor"),oar=PlanMaterials.item("oar");
        if(plan.sloop()) {
            String[] parts={"keel","deck","bowsprit","mainmast","boom","mainsail","jib","stern_rail","bow_rail","anchor","rigging"};
            Item[] types={log,deck,log,log,log,Items.WHITE_WOOL,Items.WHITE_WOOL,wood.getRailing(),wood.getRailing(),anchor,Items.LEAD};
            for(int i=0;i<parts.length;i++)add(out,parts[i],types[i],cost(i));
        } else if(plan.drakkar()) {
            add(out,"deck",deck,cost(13));
            add(out,"oars",oar,cost(14));
            add(out,"mainmast",log,cost(15));
            add(out,"canvas",Items.WHITE_WOOL,cost(16));
            add(out,"rigging",Items.LEAD,cost(17));
            add(out,"anchor",anchor,cost(19));
        } else if(plan.large()==LargeShipPlan.FISHING_LAUNCH) {
            add(out,"deck",deck,cost(30));
            add(out,"oarlocks",PlanMaterials.item("oarlock"),cost(31));
            add(out,"mainmast",log,cost(32));
            add(out,"canvas",Items.WHITE_WOOL,cost(33));
            add(out,"oars",oar,cost(34));
        } else if(plan.large()!=null) {
            int at=plan.large()==LargeShipPlan.BRIG?25:20;
            add(out,"deck",deck,cost(at));
            add(out,"cabin",PlanMaterials.item("watercraft_frame_full"),cost(at+1));
            int logs=cost(at+2);
            add(out,"foremast",log,Math.max(1,(logs+1)/2));
            add(out,"mainmast",log,Math.max(1,logs/2));
            add(out,"canvas",Items.WHITE_WOOL,cost(at+3));
            add(out,"rigging",Items.LEAD,cost(at+4));
            add(out,"anchor",anchor,cost(35));
            add(out,"helm",PlanMaterials.item("ship_wheel"),cost(36));
        }
        return List.copyOf(out);
    }

    private BuildSteps(){}
}
