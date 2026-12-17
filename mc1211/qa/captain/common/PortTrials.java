package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.role.*;
import com.ksorgh.yblknpc.spawn.*;
import com.ksorgh.yblknpc.script.*;
import com.ksorgh.yblknpc.action.Actions;
import com.ksorgh.yblknpc.data.GlobalVariables;
import com.ksorgh.yblknpc.quest.*;
import com.mojang.authlib.GameProfile;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.*;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.*;

public final class PortTrials {
    static NpcEntity crew(ServerLevel sea,ServerPlayer owner,Boat boat) {
        var npc=(NpcEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc")).create(sea);
        npc.moveTo(boat.getX(),boat.getY()+1,boat.getZ());
        npc.role().type=RoleTypes.FOLLOWER;
        npc.setHire(new HireState(owner.getUUID(),"Crew",boat.blockPosition()));
        npc.setPersistenceRequired();
        sea.addFreshEntity(npc);
        return npc;
    }

    static void seats(GameTestHelper h,Function<GameProfile,ServerPlayer> fake) {
        var sea=h.getLevel();
        var drakkar=Drakkar.create(sea);drakkar.finish();
        Boat[] hulls={
            (Boat)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.ID).create(sea),
            (Boat)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.SLOOP).create(sea),
            (Boat)BuiltInRegistries.ENTITY_TYPE.get(FishingLaunch.ID).create(sea),
            drakkar,(Boat)BuiltInRegistries.ENTITY_TYPE.get(Coaster.ID).create(sea),Brig.create(sea,false)
        };
        int[] limits={3,9,2,5,7,9}, withCrew={3,9,2,5,5,5};
        for(int i=0;i<6;i++) {
            var boat=hulls[i];
            var pos=h.absolutePos(new BlockPos(4,20+i*20,4));
            boat.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5);
            if(boat instanceof YblkRowboat b)b.finishRig("spruce",0,0);
            sea.addFreshEntity(boat);
            String kind=BuiltInRegistries.ENTITY_TYPE.getKey(boat.getType()).toString();
            int capacity=0;
            for(int j=0;j<=12;j++) {
                var player=fake.apply(new GameProfile(UUID.randomUUID(),"Seat"+i+"_"+j));
                player.moveTo(boat.position());
                if(!player.startRiding(boat))break;
                capacity++;
            }
            boat.ejectPassengers();
            var owner=fake.apply(new GameProfile(UUID.randomUUID(),"CrewQA"+i));
            owner.moveTo(boat.position());
            h.assertTrue(owner.startRiding(boat),"helm "+kind);
            for(int j=0;j<=12;j++) {
                var npc=crew(sea,owner,boat);
                var request=new CompoundTag();request.putUUID("Ship",boat.getUUID());
                if(!"ok".equals(ShipOrders.command(owner,npc,"board",request))){npc.discard();break;}
            }
            System.out.println("PORT SEATS "+kind+" riders="+capacity+" helmWithNPC="+boat.getPassengers().size());
            h.assertTrue(capacity==limits[i] && boat.getPassengers().size()==withCrew[i],"capacity "+kind);
            for(var rider:java.util.List.copyOf(boat.getPassengers()))if(rider instanceof NpcEntity)rider.discard();
            owner.stopRiding();
            boat.discard();
        }
        h.succeed();
    }

    static void escort(GameTestHelper h) {
        ServerLevel sea=h.getLevel();
        Runnable release = WaterCourse.hold(h);
        var pos=h.absolutePos(new BlockPos(4,240,4));
        for(var block:BlockPos.betweenClosed(pos.offset(-16,-4,-12),pos.offset(16,-1,66))) {
            int z=block.getZ()-pos.getZ();
            boolean shore=z>=49||z==-12||Math.abs(block.getX()-pos.getX())==16||block.getY()==pos.getY()-4;
            sea.setBlock(block,(shore?Blocks.STONE:Blocks.WATER).defaultBlockState(),18);
        }
        var owner=new ServerPlayer(sea.getServer(),sea,new GameProfile(UUID.randomUUID(),"FollowQA"),net.minecraft.server.level.ClientInformation.createDefault());
        owner.connection = new TrialConnection(owner);
        var boat=(YblkRowboat)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.ID).create(sea);
        boat.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        boat.finishRig("oak",0,0);
        sea.addFreshEntity(boat);
        owner.moveTo(boat.position());
        sea.addNewPlayer(owner);
        owner.startRiding(boat);
        var n=crew(sea,owner,boat);
        var data=new CompoundTag();data.putUUID("Ship",boat.getUUID());
        h.assertTrue(ShipOrders.command(owner,n,"delegate",data).equals("ok"),"captain");
        owner.stopRiding();
        owner.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+24);
        h.assertTrue(ShipOrders.command(owner,n,"escort",data).equals("ok"),"escort");
        h.assertTrue(HireState.load(n.hire().save()).followOwner,"saved follow");
        for(int i=1;i<=360;i++) {
            int t=i;
            h.runAtTickTime(i,()->owner.moveTo(pos.getX()+.5,pos.getY()+.1,pos.getZ()+Math.min(51,24+t*.14)));
        }
        h.runAtTickTime(365,()->{
            double progress=boat.getZ()-pos.getZ();
            System.out.println("PORT FOLLOW progress="+progress+" status="+n.hire().captainState);
            h.assertTrue(progress>35 && progress<49 && n.isPassenger() && boat.isInWater(),"shore follow");
            h.assertTrue(ShipOrders.command(owner,n,"stop",data).equals("ok") && !n.hire().followOwner,"cancel follow");
            sea.removePlayerImmediately(owner,net.minecraft.world.entity.Entity.RemovalReason.DISCARDED);
            release.run();
            h.succeed();
        });
    }

    static void watch(NpcEntity n,ScriptEventType event) {
        ScriptRule rule=new ScriptRule();
        rule.event=event;
        var cfg=Actions.create(Actions.get("global_var"));
        cfg.putString("Name","trial_"+event.id());
        cfg.putString("Operation","set");
        cfg.putDouble("Value",1);
        rule.actions.add(cfg);
        n.scripts().rules.add(rule);
    }

    static void port(GameTestHelper h,Function<GameProfile,ServerPlayer> fake) {
        ServerLevel sea=h.getLevel();
        Runnable release = WaterCourse.hold(h);
        var pos=h.absolutePos(new BlockPos(4,266,4));
        for(var block:BlockPos.betweenClosed(pos.offset(-18,-4,-15),pos.offset(18,-1,35))) {
            int z=block.getZ()-pos.getZ();
            boolean shore=z>=25||z==-15||Math.abs(block.getX()-pos.getX())==18||block.getY()==pos.getY()-4;
            sea.setBlock(block,(shore?Blocks.STONE:Blocks.WATER).defaultBlockState(),18);
        }
        var owner=fake.apply(new GameProfile(UUID.randomUUID(),"PortQA"));
        var boat=(YblkRowboat)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.ID).create(sea);
        boat.moveTo(pos.getX()+.5,pos.getY(),pos.getZ()+.5,0,0);
        boat.finishRig("oak",0,0);
        sea.addFreshEntity(boat);
        owner.moveTo(boat.position());
        h.assertTrue(owner.startRiding(boat),"board");
        var captain=crew(sea,owner,boat);
        watch(captain,ScriptEventType.SHIP_ORDER);
        watch(captain,ScriptEventType.SHIP_ARRIVE);
        watch(captain,ScriptEventType.SHIP_LANDED);
        var source=crew(sea,owner,boat);
        watch(source,ScriptEventType.SPAWN_POINT);
        var template=NpcTemplates.get(sea.getServer()).add(source,"Port clerk","Port");
        source.discard();
        var spawn=pos.offset(7,0,29);
        sea.setBlock(spawn,BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc_spawner")).defaultBlockState(),18);
        var spawner=(NpcSpawnerBlockEntity)sea.getBlockEntity(spawn);
        CompoundTag config=new CompoundTag();
        config.putString("Template",template.id);config.putInt("Radius",0);config.putInt("MaxAlive",1);
        config.putInt("ActivationRange",0);config.putInt("Delay",1);
        spawner.applyConfig(config);
        var order=new CompoundTag();order.putUUID("Ship",boat.getUUID());
        h.assertTrue("ok".equals(ShipOrders.command(owner,captain,"delegate",order)),"delegate");
        owner.stopRiding();
        var board=pos.offset(11,0,0);
        var block=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","notice_board"));
        sea.setBlock(board,block.defaultBlockState(),18);
        owner.moveTo(board.getX()+.5,board.getY()+1,board.getZ()+.5);
        var marker=BuiltInRegistries.BLOCK.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","route_marker"));
        var dock=pos.offset(0,0,25);
        var state=marker.defaultBlockState().setValue(HorizontalDirectionalBlock.FACING,Direction.NORTH);
        sea.setBlock(dock,state,18);
        owner.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        marker.setPlacedBy(sea,dock,state,owner,new ItemStack(marker));
        var survey=PortOffice.menu(owner,board).getList("Quests",10).getCompound(0);
        h.assertTrue(survey.getString("Id").startsWith("port_visit_"),"survey marker "+survey);
        survey.putString("Op","accept");
        h.assertTrue("accepted".equals(PortOffice.act(owner,board,survey)),"survey accept");
        owner.moveTo(dock.getX()+.5,dock.getY()+1,dock.getZ()+.5);
        owner.tickCount=7;
        QuestService.onPlayerTick(owner);
        owner.setShiftKeyDown(true);
        state.useWithoutItem(sea,owner,
            new net.minecraft.world.phys.BlockHitResult(owner.position(),Direction.UP,dock,false));
        owner.setShiftKeyDown(false);
        owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        owner.moveTo(board.getX()+.5,board.getY()+1,board.getZ()+.5);
        survey.putString("Op","turn_in");
        h.assertTrue("reward".equals(PortOffice.act(owner,board,survey)),"survey turn in after change");
        var menu=PortOffice.fleetMenu(owner);
        var notices=PortOffice.menu(owner,board);
        h.assertTrue(!notices.contains("Ships") && !notices.contains("Ports") && !menu.contains("Quests"),
            "orders and notice board must be independent");
        h.assertTrue(menu.getList("Ports",10).size()==1,"dock toggle");
        System.out.println("PORT SURVEY accepted, visited, turned in after marker change");
        h.assertTrue(menu.getList("Ships",10).size()==1,"captain menu");
        var row=menu.getList("Ships",10).getCompound(0);
        row.putString("Op","land");
        h.assertTrue("invalid".equals(PortOffice.act(owner,board,row)), "old board dispatch must be rejected");
        h.assertTrue("unsafe".equals(PortOffice.dispatch(owner,row)) && captain.isPassenger(),"no dry ground");
        var other=fake.apply(new GameProfile(UUID.randomUUID(),"OtherQA"));
        other.moveTo(owner.position());
        row.putString("Op","stop");
        h.assertTrue("invalid".equals(PortOffice.dispatch(other,row)),"foreign captain");
        var quests=notices.getList("Quests",10);
        h.assertTrue(quests.size()>=3,"rotating offers");
        var q=quests.getCompound(0);
        q.putString("Op","accept");
        var forged=q.copy();forged.putString("Id","not_offered");
        h.assertTrue("invalid".equals(PortOffice.act(owner,board,forged)),"spoofed quest");
        h.assertTrue("accepted".equals(PortOffice.act(owner,board,q)),"accept");
        h.assertTrue(!"accepted".equals(PortOffice.act(owner,board,q)),"duplicate");
        var quest=QuestManager.get(owner.server).quest(q.getString("Id"));
        var goal=quest.objectives.get(0);
        q.putString("Op","turn_in");
        h.assertTrue("unfinished".equals(PortOffice.act(owner,board,q)),"early reward");
        owner.getInventory().add(new ItemStack(goal.item.getItem(),goal.count));
        h.assertTrue("reward".equals(PortOffice.act(owner,board,q)),"turn in");
        h.assertTrue(QuestService.completions(owner,quest.id)==1 && !"reward".equals(PortOffice.act(owner,board,q)),"double reward");
        System.out.println("PORT QUEST "+quest.id+" accepted, collected, rewarded once");
        row.putString("Op","sail");
        row.putLong("Port",dock.asLong());row.putBoolean("Land",true);
        h.assertTrue("sent".equals(PortOffice.dispatch(owner,row)),"dispatch");
        h.assertTrue(HireState.load(captain.hire().save()).landOnArrival,"landing persistence");
        h.assertTrue(com.ksorgh.yblknpc.action.Actions.get("ship_sail")!=null &&
                com.ksorgh.yblknpc.action.Actions.get("ship_stop")!=null &&
                com.ksorgh.yblknpc.action.Actions.get("ship_land")!=null,"missing script actions");
        h.runAtTickTime(65,()->{
            float diff=boat.getRowingTime(0,1)-boat.getRowingTime(0,0);
            System.out.println("PORT STROKE radiansPerTick="+diff+" period="+(Math.PI*2/diff));
            h.assertTrue(Math.abs(diff-Math.PI/16)<.001,"NPC rowing cadence");
        });
        h.runAtTickTime(315,()->{
            System.out.println("PORT ASHORE "+captain.position()+" boat="+boat.position()+" "+captain.hire().captainState);
            h.assertTrue(!captain.isPassenger() && captain.getZ()>=pos.getZ()+25 && captain.hire().order==HireState.Order.STAY,"shore leave");
            h.assertTrue(boat.getDeltaMovement().horizontalDistance()<.02,"stopped");
            h.assertTrue(spawner.spawned().size()==1,"spawner cap "+spawner.spawned().size());
            for(var key:java.util.List.of("spawn_point","ship_order","ship_arrive","ship_landed"))
                h.assertTrue(GlobalVariables.get(sea.getServer()).get("trial_"+key)==1,"script "+key);
            System.out.println("PORT SCRIPTS spawn_point, ship_order, ship_arrive, ship_landed fired");
            release.run();
            h.succeed();
        });
    }
}
