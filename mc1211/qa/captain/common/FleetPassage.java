package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.role.ShipOrders;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;

public final class FleetPassage {
    static void run(GameTestHelper h, Function<GameProfile,ServerPlayer> fake) {
        var sea=h.getLevel();
        var center=h.absolutePos(new BlockPos(4,148,4));
        for (int x=-4;x<=4;x++) for (int z=-4;z<=34;z++) sea.setChunkForced((center.getX()>>4)+x,(center.getZ()>>4)+z,true);
        for (var p:BlockPos.betweenClosed(center.offset(-56,-4,-48),center.offset(56,-1,536))) {
            int x=Math.abs(p.getX()-center.getX()), z=p.getZ()-center.getZ();
            boolean coast=x>=6 && z>=58 && z<=78;
            boolean rock=x>=56 || z==-48 || z==536 || p.getY()==center.getY()-4 || coast;
            sea.setBlock(p,(rock?Blocks.STONE:Blocks.WATER).defaultBlockState(),18);
            if(coast && p.getY()==center.getY()-1) sea.setBlock(p.above(),Blocks.STONE.defaultBlockState(),18);
        }
        var owner=fake.apply(new GameProfile(UUID.randomUUID(),"FlagQA"));
        var run=new FleetRun(owner,center);
        h.assertTrue(run.menu(0).getInt("FleetSize")==4,"fleet size "+run.menu(0));
        var forged=run.menu(0);
        forged.putUUID("Flagship",UUID.randomUUID());
        h.assertTrue("invalid".equals(ShipOrders.command(owner,run.captains[0],"fleet_disband",forged)),"spoofed flagship");
        int[] crossed={0};
        boolean[] phases=new boolean[4];
        for (int i=1;i<=1280;i++) {
            int t=i;
            h.runAtTickTime(i,()->{
                double z=Math.min(208,Math.max(0,t-40)*.18);
                double x=z<158?0:4*(1-Math.cos((z-158)*.07));
                float yaw=z<158 ? 0 : (float)-Math.toDegrees(Math.atan(.28*Math.sin((z-158)*.07)));
                run.pilot(x,z,yaw);
                String phase=run.phase();
                if (t%80==0) System.out.println("Tick "+t+" "+run.report());
                if (phase.equals("following") && z<19 && Math.abs(run.x(2))>20) phases[0]=true;
                if (phase.equals("merging")) phases[1]=true;
                if (phase.equals("narrow")) phases[2]=true;
                if (phase.equals("opening")) {
                    phases[3]=true;
                    h.assertTrue(run.z(3)>78,"reopened before tail "+run.report());
                }
                for (int j=0;j<4;j++) {
                    if (run.z(j)>=62 && run.z(j)<=73) {
                        h.assertTrue(Math.abs(run.x(j))<5,"bank "+run.report());
                        crossed[0]|=1<<j;
                    }
                    h.assertTrue(run.ships[j].getControllingPassenger()==run.captains[j],"lost crew "+j);
                }
            });
        }
        h.runAtTickTime(1282,()->{
            System.out.println("Finish "+run.report());
            h.assertTrue(crossed[0]==15 && phases[0] && phases[1] && phases[2] && phases[3],"passage "+crossed[0]+" "+java.util.Arrays.toString(phases)+" "+run.report());
            h.assertTrue(run.x(3)-run.x(2)>32 && run.z(2)>150 && run.z(3)>150,"restore wedge "+run.report());
            var badGap=run.menu(0);
            badGap.putInt("Spacing",Integer.MAX_VALUE);
            h.assertTrue("invalid".equals(ShipOrders.command(owner,run.captains[0],"fleet_shape",badGap)),"gap validation");
            run.shape("pairs");
        });
        for (int i=1283;i<=2780;i++) {
            int t=i;
            h.runAtTickTime(i,()->{
                double z=208+(t-1282)*.18;
                run.pilot(7.75,z,0);
                if (t%100==0) System.out.println("Tick "+t+" "+run.report());
                if (t==1670 || t==2050 || t==2630) {
                    String shape=t==1670?"pairs":t==2050?"line":"column";
                    h.assertTrue(shape.equals(run.menu(0).getString("Formation")),"shape "+shape);
                    for (int j=0;j<4;j++) {
                        int row=j/2+1;
                        double side=(j%2==0?-1:1)*(t==1670?9.3:t==2050?row*15:0);
                        double aft=t==1670?row*15:t==2050?0:(j+1)*15;
                        h.assertTrue(Math.abs(run.x(j)-7.75-side)<3 && Math.abs(run.z(j)-z+aft)<4,
                            shape+" station "+j+" "+run.report());
                    }
                    if(t==1670)run.shape("line");
                    if(t==2050)run.shape("column");
                }
            });
        }
        h.runAtTickTime(2671,()->{
            var gap=run.menu(0);
            gap.putInt("Spacing",22);
            h.assertTrue("ok".equals(ShipOrders.command(owner,run.captains[0],"fleet_shape",gap)),"gap");
        });
        h.runAtTickTime(2795,()->{
            h.assertTrue(run.menu(3).getInt("EffectiveGap")==22,"spacing");
            h.assertTrue(owner.distanceToSqr(run.captains[3])>64*64,"remote range "+run.report());
            run.command(3,"fleet_pause");
        });
        h.runAtTickTime(2805,()->{
            for (var ship:run.ships) h.assertTrue(ship.getDeltaMovement().horizontalDistance()<.02,"pause");
            run.command(0,"fleet_resume");
        });
        h.runAtTickTime(2815,()->{
            h.assertTrue(run.phase().equals("following"),"resume "+run.report());
            owner.stopRiding();
        });
        h.runAtTickTime(2821,()->{
            h.assertTrue(run.phase().equals("waiting"),"lost helm "+run.report());
            owner.startRiding(run.flag,true);
        });
        h.runAtTickTime(2830,()->{
            run.command(1,"fleet_leave");
            h.assertTrue(run.menu(0).getInt("FleetSize")==3,"leave");
            run.command(0,"fleet_disband");
            h.assertTrue(run.menu(0).getInt("FleetSize")==0,"disband");
            // Move the player's helm to the middle of the stopped convoy for a local regroup.
            run.pilot(7.75,run.z(2)+6,0);
            run.command(0,"fleet_all");
            h.assertTrue(run.menu(0).getInt("FleetSize")==4,"regroup "+run.menu(0));
            run.captains[3].discard();
            h.assertTrue(run.menu(0).getInt("FleetSize")==3,"removed captain");
            for (int x=-4;x<=4;x++) for (int z=-4;z<=34;z++) sea.setChunkForced((center.getX()>>4)+x,(center.getZ()>>4)+z,false);
            h.succeed();
        });
    }
}
