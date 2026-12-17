package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.role.ShipOrders;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

public final class MixedFleet {
    static void run(GameTestHelper h, Function<GameProfile,ServerPlayer> fake) {
        var sea=h.getLevel();
        var center=h.absolutePos(new BlockPos(4,202,4));
        for (int x=-4;x<=4;x++) for (int z=-5;z<=26;z++)
            sea.setChunkForced((center.getX()>>4)+x,(center.getZ()>>4)+z,true);
        for (var p:BlockPos.betweenClosed(center.offset(-52,-4,-64),center.offset(52,-1,390))) {
            int x=Math.abs(p.getX()-center.getX()), z=p.getZ()-center.getZ();
            boolean shore=x>=7 && z>=90 && z<=118;
            boolean rock=x>=52 || z==-64 || z==390 || p.getY()==center.getY()-4 || shore;
            sea.setBlock(p,(rock?Blocks.STONE:Blocks.WATER).defaultBlockState(),18);
            if(shore && p.getY()==center.getY()-1) sea.setBlock(p.above(),Blocks.STONE.defaultBlockState(),18);
        }
        var owner=fake.apply(new GameProfile(UUID.randomUUID(),"MixedQA"));
        var run=new FleetRun(owner,center,true);
        var menu=run.menu(0);
        h.assertTrue(menu.getInt("FleetSize")==6 && menu.getInt("EffectiveGap")==24,"mixed hull gap "+menu);
        h.assertTrue("limit".equals(ShipOrders.command(owner,run.captains[6],"fleet_join",run.menu(6))),"limit");
        var stranger=fake.apply(new GameProfile(UUID.randomUUID(),"Stranger"));
        stranger.moveTo(owner.getX(),owner.getY(),owner.getZ());
        h.assertTrue("invalid".equals(ShipOrders.command(stranger,run.captains[0],"fleet_disband",menu)),"ownership");
        run.shape("pairs");
        int[] crossed={0};
        for(int i=1;i<=2200;i++) {
            int t=i;
            h.runAtTickTime(i,()->{
                double z=Math.max(0,t-60)*.15;
                run.pilot(0,z,0);
                if (t%150==0) System.out.println("Mixed "+t+" "+run.report());
                for(int j=0;j<6;j++) {
                    if(run.z(j)>94 && run.z(j)<112) {
                        h.assertTrue(Math.abs(run.x(j))<5,"bank "+run.report());
                        crossed[0]|=1<<j;
                    }
                    h.assertTrue(run.captains[j].getVehicle()==run.ships[j],"lost "+j);
                }
            });
        }
        h.runAtTickTime(2202,()->{
            System.out.println("Finish Mixed "+run.report());
            h.assertTrue(crossed[0]==63 && run.menu(0).getInt("FleetSize")==6,"crossing "+crossed[0]+" "+run.report());
            h.assertTrue(run.phase().equals("following") && run.z(5)>178,"recovery "+run.report());
            for (int x=-4;x<=4;x++) for (int z=-5;z<=26;z++)
                sea.setChunkForced((center.getX()>>4)+x,(center.getZ()>>4)+z,false);
            h.succeed();
        });
    }
}
