package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.role.ShipOrders;
import com.mojang.authlib.GameProfile;
import com.yab1oko.yblkships.commands.RaiderShips;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.*;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.util.Mth;

/** Observe the stock patrol encounter against an occupied ship in a disposable GameTest world. */
public final class EncounterTrial {
    static void run(GameTestHelper h) {
        ServerLevel sea=h.getLevel();
        var pos=h.absolutePos(new BlockPos(4,290,4));
        for(var block:BlockPos.betweenClosed(pos.offset(-46,-4,-46),pos.offset(46,-1,46))) {
            boolean edge=Math.abs(pos.getX()-block.getX())==46||Math.abs(pos.getZ()-block.getZ())==46
                    || block.getY()==pos.getY()-4;
            sea.setBlock(block,(edge?Blocks.STONE:Blocks.WATER).defaultBlockState(),18);
        }
        var owner=new ServerPlayer(sea.getServer(),sea,new GameProfile(UUID.randomUUID(),"ObserverQA"));
        owner.connection=new ServerGamePacketListenerImpl(sea.getServer(),new Connection(PacketFlow.SERVERBOUND),owner);
        // Isolate steering from random damage to the observer. The patrol
        // disengages from a dead pilot, so give this test dummy a health reserve.
        owner.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(80);
        owner.setHealth(80);
        owner.setItemSlot(EquipmentSlot.HEAD, net.minecraft.world.item.Items.IRON_HELMET.getDefaultInstance());
        owner.setItemSlot(EquipmentSlot.CHEST, net.minecraft.world.item.Items.IRON_CHESTPLATE.getDefaultInstance());
        owner.setItemSlot(EquipmentSlot.LEGS, net.minecraft.world.item.Items.IRON_LEGGINGS.getDefaultInstance());
        owner.setItemSlot(EquipmentSlot.FEET, net.minecraft.world.item.Items.IRON_BOOTS.getDefaultInstance());
        var ship=Brig.create(sea,false);
        ship.moveTo(pos.getX()-12.5,pos.getY(),pos.getZ()+.5,0,0);
        sea.addFreshEntity(ship);
        owner.moveTo(ship.position());
        sea.addNewPlayer(owner);
        h.assertTrue(owner.startRiding(ship),"owner");
        var captain=PortTrials.crew(sea,owner,ship);
        var companion=PortTrials.crew(sea,owner,ship);
        var order=new CompoundTag();order.putUUID("Ship",ship.getUUID());
        h.assertTrue("ok".equals(ShipOrders.command(owner,companion,"board",order)),"board escort");
        h.assertTrue("ok".equals(ShipOrders.command(owner,captain,"delegate",order)),"captain");
        var patrol=Brig.create(sea,true);
        patrol.moveTo(pos.getX()+20.5,pos.getY(),pos.getZ()+8.5,0,0);
        h.assertTrue(RaiderShips.launch(sea,patrol),"patrol");
        int start=patrol.getPassengers().size();
        var actors=List.copyOf(patrol.getPassengers());
        h.assertTrue(actors.stream().allMatch(e -> e instanceof Mob mob
                && !mob.getItemBySlot(EquipmentSlot.CHEST).isEmpty()), "brig defenders should spawn equipped");
        h.assertTrue(actors.stream().anyMatch(e -> e.getTags().contains(RaiderShips.CAPTAIN)
                && e instanceof net.minecraft.world.entity.monster.Vindicator guard
                && !guard.getMainHandItem().isEmpty()), "captain must be able to defend the deck");
        Set<Integer> known=new HashSet<>();
        for(Entity e:sea.getAllEntities())known.add(e.getId());
        Map<String,Integer> effects=new TreeMap<>();
        Set<Integer> seen=new HashSet<>();
        Map<String,Integer> activity=new TreeMap<>();
        boolean[] hurt={false,false,false};
        Set<Integer> replies=new HashSet<>();
        int[] lost={0};
        var area=new AABB(pos).inflate(55,20,55);
        // Measure consecutive server poses, including the first turns from rest.
        double[] pose = {patrol.getX(), patrol.getZ(), patrol.getYRot()};
        double[] path = {0, 0, Double.MAX_VALUE};
        for(int i=1;i<=462;i++) {
            int tick=i;
            h.runAtTickTime(i,()->{
                double distance = Math.hypot(patrol.getX() - pose[0], patrol.getZ() - pose[1]);
                double yaw = Math.abs(Mth.wrapDegrees(patrol.getYRot() - pose[2]));
                h.assertTrue(yaw <= 1.051 && yaw <= Math.toDegrees(distance / 17) + .001,
                        "turn without headway on tick " + tick + ": " + yaw + " over " + distance);
                pose[0] = patrol.getX();
                pose[1] = patrol.getZ();
                pose[2] = patrol.getYRot();
                path[0] += distance;
                path[1] += yaw;
                path[2] = Math.min(path[2], ship.distanceTo(patrol));
                h.assertTrue(Math.abs(patrol.getY() - ship.getY()) < 1.0, "impact lifted the brig out of the water");
                if (tick % 40 == 0) System.out.printf(java.util.Locale.ROOT,
                    "PATROL t=%d pos=%.2f,%.2f yaw=%.1f path=%.2f contact=%s hp=%.1f hull=%.2f%n",
                    tick, patrol.getX() - ship.getX(), patrol.getZ() - ship.getZ(), patrol.getYRot(),
                    path[0], owner.getRootVehicle()==ship, owner.getHealth(),ship.damageFraction());
                for(var e:sea.getAllEntities()) {
                    if(!area.contains(e.position()) || !known.add(e.getId()))continue;
                    effects.merge(net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString(),1,Integer::sum);
                }
                for(var e:sea.getEntitiesOfClass(Projectile.class,area)) {
                    if(!seen.add(e.getId()))continue;
                    var shooter=e.getOwner();
                    if (actors.contains(shooter) && e instanceof com.yab1oko.yblkships.physics.HullImpact) {
                        h.assertTrue(!patrol.closingOn(ship) && patrol.distanceToSqr(ship) >= 14 * 14,
                                "patrol kept firing during boarding approach at tick " + tick);
                    }
                    if(tick <= 185 && actors.contains(shooter) && e instanceof com.yab1oko.yblkships.physics.HullImpact
                            && ship.distanceToSqr(patrol)>20*20) replies.add(e.getId());
                    String source=shooter==captain?"captain":shooter==companion?"companion":
                        actors.contains(shooter)||shooter==patrol?"patrol":"other";
                    activity.merge(source,1,Integer::sum);
                }
                if(owner.hurtTime>0)hurt[0]=true;
                if(captain.hurtTime>0)hurt[1]=true;
                if(companion.hurtTime>0)hurt[2]=true;
                if(captain.isAlive() && ship.isAlive() && captain.getVehicle()!=ship)lost[0]++;
                if(tick%120==0)System.out.println("PORT ENCOUNTER t="+tick+" patrol="+start+"/"+patrol.getPassengers().size()
                    +" projectiles="+activity+" hurt="+Arrays.toString(hurt)+" crew="+ship.getPassengers().size()
                    +" retained="+(ship.getControllingPassenger()==captain)+" lostTicks="+lost[0]+" entities="+effects);
            });
        }
        h.runAtTickTime(463,()->{
            h.assertTrue(owner.isAlive(),"observer must remain a valid target");
            sea.removePlayerImmediately(owner,Entity.RemovalReason.DISCARDED);
            h.assertTrue(start==6 && lost[0]==0,"crew continuity");
            h.assertTrue(replies.size()>=2,"expected two return shots before closing, saw "+replies.size());
            h.assertTrue(ship.isAlive(),"brig must survive the first exchange");
            h.assertTrue(path[2] < 14,"patrol should close after passing the bow: "+path[2]);
            h.assertTrue(path[0] > 45 && path[1] > 140, "expected a broad turn, not an idle patrol");
            System.out.println("PATROL TEST travel="+path[0]+" yaw="+path[1]+" closest="+path[2]);
            System.out.println("BRIG TEST long-range replies="+replies.size()+" distance="+ship.distanceTo(patrol)+" damage="+ship.damageFraction());
            h.succeed();
        });
    }
}
