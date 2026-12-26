package com.yab1oko.yblkships.gametest;

import com.yab1oko.yblkships.drakkar.*;
import com.yab1oko.yblkships.physics.CabinWalls;
import com.yab1oko.yblkships.physics.DeckWalking;
import com.yab1oko.yblkships.rowboat.RaiderSloop;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public final class DeckCollisionCheck {
    public static void run(GameTestHelper h) {
        var player = h.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        var ship = new net.minecraft.world.entity.vehicle.Boat(h.getLevel(), 10, 70, -5);
        var decks = new CabinWalls[]{CabinWalls.ROWBOAT, CabinWalls.LAUNCH, CabinWalls.SLOOP,
            CabinWalls.DRAKKAR, CabinWalls.COASTER, CabinWalls.BRIG};
        double[] floors = {.65, .95, 1.375, 1.05, 1.925, 1.25};
        for (int i=0; i<decks.length; i++) {
            for (float yaw : new float[]{0, 37, 90, 173}) {
                ship.setYRot(yaw);
                var offset = new Vec3(.48, floors[i]+.5, 0).yRot(-yaw * net.minecraft.util.Mth.DEG_TO_RAD);
                player.setPos(ship.position().add(offset));
                var fall = decks[i].clip(player, ship, new Vec3(0,-2,0), false);
                h.assertTrue(Math.abs(fall.y+.5)<.00001, "Deck " + i + " yaw " + yaw + " fall " + fall);
            }
        }
        for (var deck : new CabinWalls[]{CabinWalls.BRIG, CabinWalls.COASTER}) {
            boolean brig = deck == CabinWalls.BRIG;
            var at = new Vec3(brig ? 1.25 : .875, brig ? 1.75 : 2.425, brig ? -5.6 : -2.3);
            var enter = new Vec3(0,0,-1.5);
            h.assertTrue(deck.walk(at,player,enter,false).z > -.5, "Shut cabin door");
            h.assertTrue(deck.walk(at,player,enter,true).z == enter.z, "Open cabin door");
            var inside = at.add(enter);
            h.assertTrue(deck.walk(inside,player,new Vec3(3,0,0),true).x < 1.2, "Side wall");
            h.assertTrue(deck.walk(inside,player,new Vec3(0,1.2,0),true).y < 1, "Cabin ceiling");
        }
        h.assertTrue(CabinWalls.SLOOP.walk(new Vec3(-1,1.375,1.5),player,new Vec3(2,0,0),true).x<1, "Sloop mast");
        h.assertTrue(CabinWalls.DRAKKAR.walk(new Vec3(-1,1.05,.15),player,new Vec3(2,0,0),true).x<1, "Drakkar mast");
        worldMovement(h, player);
        h.succeed();
    }

    // Exercise Entity.move and the loader's actual collision injection away from vanilla boat boxes.
    private static void worldMovement(GameTestHelper h, Player player) {
        var ids = new ResourceLocation[]{YblkRowboat.ID, FishingLaunch.ID, YblkRowboat.SLOOP,
            Drakkar.ID, Coaster.ID, Brig.ID, RaiderSloop.RAID_ID, Brig.RAIDER_ID};
        double[] floors = {.65, .95, 1.375, 1.05, 1.925, 1.25, 1.375, 1.25};
        double[] longitudinal = {1.5, 1.65, -2.7, 3.2, 4, 2, -2.7, 2};
        var origin = Vec3.atCenterOf(h.absolutePos(BlockPos.ZERO)).add(0, 20, 0);
        player.getAbilities().flying = false;
        for (int i=0; i<ids.length; i++) {
            var boat = BuiltInRegistries.ENTITY_TYPE.get(ids[i]).create(h.getLevel());
            if (boat instanceof Drakkar drakkar) drakkar.finish();
            boat.setPos(origin);
            h.assertTrue(h.getLevel().addFreshEntity(boat), "Spawn " + ids[i]);
            try {
                for (float yaw : new float[]{0, 37, 90, 173}) {
                    boat.setYRot(yaw);
                    var local = new Vec3(.12, 0, longitudinal[i]);
                    var position = origin.add(local.yRot(-yaw * Mth.DEG_TO_RAD));
                    player.setPos(position.add(0, floors[i]+.7, 0));
                    player.move(MoverType.SELF, new Vec3(0, -2, 0));
                    double height = player.getY()-origin.y;
                    h.assertTrue(Math.abs(height-floors[i]) < .0001, ids[i]+" yaw="+yaw+" landed at "+height);
                }
                var local = new Vec3(.55, 0, -1.2);
                var contact = new DeckWalking.Contact(local);
                player.setPos(origin.add(local.yRot(-boat.getYRot()*Mth.DEG_TO_RAD)).add(0, floors[i], 0));
                for (int tick=0; tick<80; tick++) {
                    boat.setYRot(boat.getYRot()+2);
                    boat.setPos(boat.position().add(.16, .01*Math.sin(tick), .11));
                    contact.keys = tick==10 ? 16 : 0;
                    h.assertTrue(DeckWalking.step(player,boat,contact), ids[i]+" lost deck on turn "+tick);
                    var expected = boat.position().add(local.yRot(-boat.getYRot()*Mth.DEG_TO_RAD)).add(0,floors[i],0);
                    var error = player.position().subtract(expected);
                    h.assertTrue(error.horizontalDistanceSqr()<.000001 && error.y>=-.0001
                        && (tick<30 || Math.abs(error.y)<.0001), ids[i]+" slipped at "+tick+" "+error);
                }
            } finally {
                boat.discard();
            }
        }
    }
}
