package com.yab1oko.yblkships.drakkar;

import com.ksorgh.yblknpc.role.ShipOrders;
import com.mojang.authlib.GameProfile;
import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.physics.DeckAnimals;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;

public final class DeckOrdersTrial {
    static void run(GameTestHelper h) {
        var sea=h.getLevel();
        Runnable release = WaterCourse.hold(h);
        var pos=h.absolutePos(new BlockPos(4,170,4));
        for(var block:BlockPos.betweenClosed(pos.offset(-24,-4,-27),pos.offset(24,-1,27)))
            sea.setBlock(block,(block.getY()==pos.getY()-4 || Math.abs(block.getX()-pos.getX())==24
                || Math.abs(block.getZ()-pos.getZ())==27 ? Blocks.STONE : Blocks.WATER).defaultBlockState(),18);
        var owner=new ServerPlayer(sea.getServer(),sea,new GameProfile(UUID.randomUUID(),"DeckTester"),net.minecraft.server.level.ClientInformation.createDefault());
        owner.connection = new TrialConnection(owner);
        var ship=Brig.create(sea,false);
        ship.moveTo(pos.getX()+4.5,pos.getY(),pos.getZ()+.5,0,0);
        sea.addFreshEntity(ship);
        owner.moveTo(ship.position());
        sea.addNewPlayer(owner);
        for(String id:new String[]{"cannon","cannonball"}) {
            owner.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("yblk_ships",id))));
            ship.hardware().use(1,owner,InteractionHand.MAIN_HAND);
        }
        h.assertTrue(ship.hardware().loaded(1),"fixture");
        h.assertTrue(owner.startRiding(ship),"helm");
        var npc=PortTrials.crew(sea,owner,ship);
        var order=new CompoundTag();
        order.putUUID("Ship",ship.getUUID());
        h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"board",order)),"board");
        var spoof=new CompoundTag();
        spoof.putUUID("Ship",UUID.randomUUID());
        h.assertTrue("invalid".equals(ShipOrders.command(owner,npc,"crew_shot",spoof)),"wrong vessel");
        h.assertTrue("no_raid".equals(ShipOrders.command(owner,npc,"boarding",order)),"no adjacent brig");
        h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"crew_shot",order)),"crew action");
        h.assertTrue(!"ok".equals(ShipOrders.command(owner,npc,"crew_shot",order)),"duplicate action");
        var patrol=Brig.create(sea,true);
        h.assertTrue(patrol.maxHull()==100 && ship.maxHull()==40,"brig balance");
        var blocked=Brig.create(sea,true);
        for(int i=0;i<25;i++){
            blocked.tickCount++;
            blocked.clipMotion(new net.minecraft.world.phys.Vec3(0,0,.4),0);
        }
        h.assertTrue(blocked.isAlive() && blocked.damageFraction()>.06 && blocked.damageFraction()<.08,
            "sustained contact must not drain hull every tick");
        blocked.tickCount+=8;
        blocked.clipMotion(new net.minecraft.world.phys.Vec3(0,0,.4),0);
        h.assertTrue(blocked.damageFraction()>.13,"new impact after separation");
        blocked.discard();
        var type=BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.fromNamespaceAndPath("yblk_ships","cannonball"));
        var round=(Projectile)type.create(sea);
        ((com.yab1oko.yblkships.physics.HullImpact)round).launchedFrom(ship);
        round.setOwner(npc);
        CompoundTag stored=round.saveWithoutId(new CompoundTag());
        var copy=(Projectile)type.create(sea);
        copy.load(stored);
        h.assertTrue(((com.yab1oko.yblkships.physics.HullImpact)copy).fromSameShip(npc),"seat after reload");
        var wall=ship.blockPosition().offset(4,1,0);
        sea.setBlock(wall,Blocks.OBSIDIAN.defaultBlockState(),18);
        copy.setPos(wall.getX()-1,wall.getY()+.5,wall.getZ()+.5);
        copy.setDeltaMovement(3,0,0);
        sea.addFreshEntity(copy);
        var previous=ship.getDeltaMovement();
        copy.tick();
        h.assertTrue(copy.isRemoved() && ship.damageFraction()==0 && ship.getDeltaMovement().equals(previous),
            "nearby blast cannot damage or push firing vessel");
        sea.removeBlock(wall,false);
        // Repeat the near-deck hit with a moving target. Vanilla blast lift
        // used to send a brig above the encounter's water-level tolerance.
        var victim=Brig.create(sea,false);
        victim.moveTo(pos.getX()-13.5,pos.getY(),pos.getZ()+.5,0,0);
        sea.addFreshEntity(victim);
        var drift=new net.minecraft.world.phys.Vec3(.1,0,.03);
        victim.setDeltaMovement(drift);
        var incoming=(Projectile)type.create(sea);
        ((com.yab1oko.yblkships.physics.HullImpact)incoming).launchedFrom(patrol);
        incoming.setPos(victim.getX()+4.1,victim.getY()+.6,victim.getZ());
        incoming.setDeltaMovement(-2,0,0);
        sea.addFreshEntity(incoming);
        incoming.tick();
        var push=victim.getDeltaMovement().subtract(drift);
        h.assertTrue(incoming.isRemoved() && victim.damageFraction()>.24 && victim.damageFraction()<.26,
                "enemy impact must still damage the hull");
        h.assertTrue(Math.abs(push.y)<=.061 && push.horizontalDistance()<=.121, "excessive impulse "+push);
        System.out.println("BRIG IMPACT damage="+victim.damageFraction()+" added velocity="+push);
        victim.discard();
        var strength=Brig.create(sea,true);
        strength.moveTo(pos.getX()-18,pos.getY(),pos.getZ()+15,0,0);
        for (int i=1;i<=5;i++){
            var hit=(Projectile)type.create(sea);
            ((com.yab1oko.yblkships.physics.HullImpact)hit).launchedFrom(ship);
            strength.hurt(sea.damageSources().explosion(hit,npc),10000.0F);
            h.assertTrue(strength.isRemoved()==(i==5),"unexpected raider durability at "+i);
        }
        var playerBrig=Brig.create(sea,false);
        playerBrig.moveTo(pos.getX()-18,pos.getY(),pos.getZ()-15,0,0);
        for (int i=1;i<=3;i++) {
            var hit=(Projectile)type.create(sea);
            ((com.yab1oko.yblkships.physics.HullImpact)hit).launchedFrom(patrol);
            playerBrig.hurt(sea.damageSources().explosion(hit,null),10000.0F);
            h.assertTrue(playerBrig.isAlive() && Math.abs(playerBrig.damageFraction()-i*.25)<.001,
                    "patrol damage at "+i);
        }
        playerBrig.discard();
        System.out.println("HULL TEST collision rearm, origin persistence, splash and raider durability OK");
        boolean[] seen={false};
        for(int i=1;i<=26;i++)h.runAtTickTime(i,()->{
            for(Entity e:sea.getAllEntities())if(e instanceof Projectile a && a.getOwner()==npc)seen[0]=true;
        });
        h.runAtTickTime(28,()->{
            h.assertTrue(ship.crewRoll()==0,"no patrol, no crew panel");
            npc.yBodyRot = 32;
            h.assertTrue(ship.isSidePassenger(npc) && npc.yBodyRot==32, "station lookup must not overwrite crew facing");
            h.assertTrue(seen[0] && !ship.hardware().loaded(1),"projectile owned by crew");
            patrol.moveTo(ship.getX()-8.8,ship.getY(),ship.getZ()-.4,0,0);
            h.assertTrue(RaiderShips.launch(sea,patrol),"raiders");
            h.assertTrue("ok".equals(ShipOrders.command(owner,npc,"boarding",order)),"crossing");
        });
        h.runAtTickTime(40,()->{
            h.assertTrue(npc.getVehicle()==ship && npc.getX()<ship.getX()-3.3,"midair");
            h.assertTrue(CrewPost.swingSide(ship) == -1 && CrewPost.crossing(ship,npc), "wrong rigging side");
            h.assertTrue(ShipOrders.deckPose(npc,.5F)>.8F,"airborne pose");
            for (var guard:patrol.getPassengers()) {
                var spot=guard.position().subtract(patrol.position());
                double z=spot.yRot(patrol.getYRot()*net.minecraft.util.Mth.DEG_TO_RAD).z;
                double floor=guard.getTags().contains(RaiderShips.CAPTAIN) ? Brig.ROOF_HEIGHT : patrol.deckHeight(z);
                h.assertTrue(Math.abs(spot.y-floor)<.08,"standing feet must rest on the deck "+spot);
            }
            h.assertTrue(CrewRoll.Counts.read(ship.crewRoll()).equals(new CrewRoll.Counts(1,1,6,6)), "crew totals in midair");
            // Yaw limits apply at departure. A turning deck is still reachable.
            patrol.setYRot(ship.getYRot()+45);
        });
        h.runAtTickTime(55,()->{
            h.assertTrue(!npc.isPassenger() && DeckAnimals.of(patrol).walking(npc),"arrival on second deck "+npc.position());
            h.assertTrue(CrewPost.swingSide(ship) == 0, "line remained after landing");
            h.assertTrue(ship.getControllingPassenger()==owner,"helm retained");
            h.assertTrue(patrol.getPassengers().size()<6 && npc.getTarget()!=null,"guards must engage the boarder");
            var roll=CrewRoll.Counts.read(ship.crewRoll());
            h.assertTrue(roll.friends()==1 && roll.company()==1 && roll.patrol()==6, "a walking sailor still counts");
            var guard=patrol.getPassengers().stream().filter(e->e.isAlive()).findFirst().orElseThrow();
            h.assertTrue(roll.foes()==6,"guards leaving their stations still count");
            guard.kill();
        });
        h.runAtTickTime(58,()->{
            var roll=CrewRoll.Counts.read(ship.crewRoll());
            h.assertTrue(roll.foes()==5 && roll.patrol()==6,"death should update the tally once");
            System.out.println("CREW PANEL 1/1 vs 6/6 in flight and on deck, then 5/6");
            npc.kill();
        });
        h.runAtTickTime(65,()->{
            var roll=CrewRoll.Counts.read(ship.crewRoll());
            h.assertTrue(roll.friends()==0 && roll.company()==1 && roll.foes()==5 && roll.patrol()==6, "final tally");
        });
        h.runAtTickTime(165,()->{
            h.assertTrue(ship.crewRoll()==0, "panel should clear after the result");
            h.assertTrue(patrol.getPassengers().stream().filter(Entity::isAlive).count()==5,"guards return to their posts, tick=" + patrol.tickCount + ", aboard=" + patrol.getPassengers());
            System.out.println("DECK ORDERS crew projectile, crossing, target deck, return and panel timeout OK");
            sea.removePlayerImmediately(owner,Entity.RemovalReason.DISCARDED);
            release.run();
            h.succeed();
        });
    }
}
