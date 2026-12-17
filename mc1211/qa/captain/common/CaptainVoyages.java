package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.ai.NpcMovement;
import com.ksorgh.yblknpc.entity.NpcEntity;
import com.ksorgh.yblknpc.role.HireState;
import com.ksorgh.yblknpc.role.RoleTypes;
import com.ksorgh.yblknpc.role.ShipOrders;
import com.mojang.authlib.GameProfile;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import java.util.UUID;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.level.block.Blocks;

public final class CaptainVoyages {
    static void run(GameTestHelper h, Function<GameProfile,ServerPlayer> fake) {
        var sea = h.getLevel();
        Runnable release = WaterCourse.hold(h);
        var outsider = fake.apply(new GameProfile(UUID.randomUUID(),"Other"));
        var drakkar = Drakkar.create(sea);
        drakkar.finish();
        Boat[] boats = {
            (Boat)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.ID).create(sea),
            (Boat)BuiltInRegistries.ENTITY_TYPE.get(YblkRowboat.SLOOP).create(sea),
            (Boat)BuiltInRegistries.ENTITY_TYPE.get(FishingLaunch.ID).create(sea),
            drakkar, (Boat)BuiltInRegistries.ENTITY_TYPE.get(Coaster.ID).create(sea), Brig.create(sea,false)
        };
        for (int i=0;i<boats.length;i++) {
            var origin = h.absolutePos(new BlockPos(4,20+i*20,4));
            var owner = fake.apply(new GameProfile(UUID.randomUUID(),"CaptainQA"+i));
            var boat = boats[i];
            String kind = BuiltInRegistries.ENTITY_TYPE.getKey(boat.getType()).toString();
            for (var p:BlockPos.betweenClosed(origin.offset(-17,-4,-17),origin.offset(17,-1,39))) {
                boolean wall = p.getY()==origin.getY()-4 || Math.abs(p.getX()-origin.getX())==17
                    || p.getZ()==origin.getZ()-17 || p.getZ()==origin.getZ()+39;
                sea.setBlock(p,(wall ? Blocks.STONE : Blocks.WATER).defaultBlockState(),2);
            }
            boat.moveTo(origin.getX()+.5,origin.getY(),origin.getZ()+.5,-28,0);
            sea.addFreshEntity(boat);
            if (boat instanceof YblkRowboat small) small.finishRig("oak",0,0);
            var npc = (NpcEntity)BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_npc","npc")).create(sea);
            npc.moveTo(boat.getX(),boat.getY()+1,boat.getZ());
            npc.role().type = RoleTypes.FOLLOWER;
            npc.setHire(new HireState(owner.getUUID(),"QA",origin));
            npc.setPersistenceRequired();
            sea.addFreshEntity(npc);
            var target = origin.offset(2,0,21);
            // Put a short stone shoal directly across the dinghy's route.
            if (i==0) for (var p:BlockPos.betweenClosed(origin.offset(0,-2,10),origin.offset(2,0,11)))
                sea.setBlock(p,Blocks.STONE.defaultBlockState(),2);
            boolean chart = boat instanceof Brig || boat instanceof Coaster;
            if (chart) ((WoodenShip)boat).setDestination(target);
            owner.moveTo(boat.getX(),boat.getY()+1,boat.getZ());
            h.assertTrue(owner.startRiding(boat,true) && boat.getControllingPassenger()==owner,kind+" player helm");
            var menu = new CompoundTag();
            ShipOrders.menu(owner,npc,menu);
            var request = menu.getCompound("ShipOrders");
            h.assertTrue(request.hasUUID("Ship") && request.getUUID("Ship").equals(boat.getUUID()),kind+" menu "+menu);
            request.putInt("X",target.getX());
            request.putInt("Z",target.getZ());
            outsider.moveTo(owner.getX(),owner.getY(),owner.getZ());
            h.assertTrue("invalid".equals(ShipOrders.command(outsider,npc,"sail",request)),kind+" owner check");
            var invalid = request.copy();
            invalid.putInt("X",Integer.MIN_VALUE);
            h.assertTrue("target".equals(ShipOrders.command(owner,npc,"sail",invalid)),kind+" bounds");
            var stale = request.copy();
            stale.putUUID("Ship",UUID.randomUUID());
            h.assertTrue("invalid".equals(ShipOrders.command(owner,npc,"sail",stale)),kind+" stale ship");
            if (i%2==0) {
                h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"board",request))
                    && boat.getControllingPassenger()==owner && boat.hasPassenger(npc),kind+" passenger");
            }
            String result = ShipOrders.command(owner,npc,chart?"chart":"sail",request);
            h.assertTrue("ok".equals(result) && boat.getControllingPassenger()==npc,kind+" delegation "+result);
            h.assertTrue(!NpcMovement.teleportNear(npc,owner.position()),kind+" follow teleport");
            npc.setHire(HireState.load(npc.hire().save()));
            h.assertTrue(boat.getUUID().equals(npc.hire().captainShip) && npc.hire().captainGoal.getZ()==target.getZ(), kind+" save");
            h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"take",request))
                && boat.getControllingPassenger()==owner && boat.hasPassenger(npc),kind+" direct swap");
            h.assertTrue("ok".equals(ShipOrders.command(owner,npc,chart?"chart":"sail",request)),kind+" repeat helm");
            owner.stopRiding();
            h.runAtTickTime(25,()->{
                CompoundTag save = new CompoundTag();
                h.assertTrue(boat.save(save),kind+" serialize");
                var restored = (Boat)net.minecraft.world.entity.EntityType.loadEntityRecursive(save,sea,e->e);
                h.assertTrue(restored != null && restored.getControllingPassenger() instanceof NpcEntity,
                    kind+" saved pilot "+restored);
                var crew = (NpcEntity)restored.getControllingPassenger();
                h.assertTrue(crew.hire() != null && restored.getUUID().equals(crew.hire().captainShip)
                    && crew.hire().captainGoal != null && crew.hire().captainGoal.getZ()==target.getZ(), kind+" restore order");
                ShipOrders.tick(crew);
                h.assertTrue("sailing".equals(crew.hire().captainState),kind+" resume after loading");
            });
            h.runAtTickTime(65,()->{
                if (boat instanceof Drakkar || boat instanceof FishingLaunch || boat instanceof YblkRowboat b && !b.sloop())
                    h.assertTrue(boat.getPaddleState(0) || boat.getPaddleState(1),kind+" no rowing animation");
                System.out.println("Captain midway "+kind+" "+boat.position()+" status "+npc.hire().captainState+" yaw "+boat.getYRot());
                h.assertTrue(boat.getControllingPassenger()==npc && boat.getZ()>origin.getZ()+1,kind+" no progress "+boat.position()+" "+npc.hire().captainState);
            });
            h.runAtTickTime(68,()->{
                h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"stop",request)),kind+" stop");
            });
            h.runAtTickTime(75,()->{
                h.assertTrue(boat.getDeltaMovement().horizontalDistance()<.02 && npc.hire().captainGoal==null,kind+" stopped");
                h.assertTrue("ok".equals(ShipOrders.command(owner,npc,chart?"chart":"sail",request)),kind+" resume");
            });
            h.runAtTickTime(300,()->{
                String status = npc.hire().captainState;
                double miss = Math.hypot(target.getX()+.5-boat.getX(),target.getZ()+.5-boat.getZ());
                System.out.println("Captain arrival "+kind+" "+status+" error "+miss+" speed "+boat.getDeltaMovement().horizontalDistance());
                h.assertTrue(!boat.getPaddleState(0) && !boat.getPaddleState(1),kind+" still rowing");
                h.assertTrue("arrived".equals(status) && miss < 3.6 && boat.getDeltaMovement().horizontalDistance()<.02,kind+" arrival "+status+" "+miss);
                if (boat instanceof Brig || boat instanceof Coaster || boat instanceof Drakkar || boat instanceof YblkRowboat b && b.sloop())
                    h.assertTrue(((CaptainApi.Vessel)boat).captainAnchor(),kind+" anchor");
                owner.moveTo(boat.getX(),boat.getY()+1,boat.getZ());
                String take = ShipOrders.command(owner,npc,"take",request);
                h.assertTrue(boat.getPassengers().size()==2,kind+" unexpected passenger "+boat.getPassengers());
                h.assertTrue("ok".equals(take) && boat.getControllingPassenger()==owner,kind+" take "+take+" "+boat.getPassengers());
                h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"leave",request)) && !npc.isPassenger(),kind+" disembark");
            });
            h.runAtTickTime(372,()->{
                h.assertTrue(!npc.isPassenger(),kind+" spontaneous reboarding");
                npc.moveTo(boat.getX(),boat.getY()+1,boat.getZ());
                request.putInt("Z",origin.getZ());
                h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"sail",request)),kind+" second voyage");
            });
            h.runAtTickTime(380,()->npc.setHire(null));
            h.runAtTickTime(390,()->{
                h.assertTrue(!npc.isPassenger() && boat.getControllingPassenger()==null
                    && boat.getDeltaMovement().horizontalDistance()<.02,kind+" expired contract");
            });
        }
        h.runAtTickTime(395,()->{release.run();h.succeed();});
    }
}
