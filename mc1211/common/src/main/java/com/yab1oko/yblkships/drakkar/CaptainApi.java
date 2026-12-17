package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.commands.RaiderShips;
import com.yab1oko.yblkships.physics.DeckAnimals;
import com.yab1oko.yblkships.physics.HullCollision;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.vehicle.Boat;

/** Optional server API. The caller authenticates the hire contract. Only the current
 * player pilot may delegate the helm. No client-supplied entity id is resolved here. */
public final class CaptainApi {
    private CaptainApi() {}

    public interface Vessel extends HullEquipment {
        HullCollision.Hull hull();
        ShipHardware hardware();
        CaptainHelm captainHelm();
        boolean swapHelm(LivingEntity next);
        void setCaptainRig(boolean underway, boolean anchor);
        boolean captainAnchor();
    }

    /** Optional render hint. -1 uses the default seat pose, 0 stands on deck,
     * positive values blend toward the airborne pose during a crossing. */
    public static float deckPose(Mob npc,float partial) {
        if (!(npc.getVehicle() instanceof WoodenShip ship)) return -1;
        if (DamageControl.assignment(ship,npc)!=null)return 0;
        if (ship instanceof Brig brig ? brig.raider() : !CrewPost.crossing(ship, npc)) return -1;
        return Boarding.pose(ship,npc,partial);
    }

    /** Restore the old helm only when it is vacant. Never displace a player. */
    public static boolean restoreSeat(Mob npc,Entity ship,boolean helm) {
        if(ship instanceof WoodenShip sinking && DamageControl.leaving(sinking))return false;
        if(!usable(ship) || npc.level()!=ship.level() || npc.isPassenger() || npc.distanceToSqr(ship)>144)return false;
        if(helm && ship instanceof WoodenShip wood && wood.getControllingPassenger()==null && wood.restorePilot(npc))return true;
        return ((Vessel)ship).seatAnimal(npc) || com.yab1oko.yblkships.physics.DeckWalking.putOnDeck(ship,npc,ship.position());
    }

    public static boolean onDuty(Mob npc,UUID vessel) {
        return npc.level() instanceof ServerLevel sea && sea.getEntity(vessel) instanceof WoodenShip ship
                && ship.battle!=null && ship.battle.onDuty(npc,ship);
    }

    private static boolean usable(Entity ship) {
        return ship instanceof Boat && ship instanceof Vessel && ship.isAlive()
            && HullEquipment.ready(ship) && !RaiderShips.isRaid(ship);
    }

    /** The 'Assigned' marker and 'Ship' UUID must be reconstructed from server state. */
    public static String order(ServerPlayer player, Mob npc, String action, CompoundTag data) {
        if (!player.isAlive() || player.isSpectator() || !npc.isAlive() || npc.level() != player.level()
                || player.distanceToSqr(npc) > (action.equals("inspect") ? 256*256 : 64*64)) return "invalid";
        boolean assigned = data.getBoolean("Assigned");
        Entity ship = assigned || npc.isPassenger() ? npc.getVehicle() : player.getVehicle();
        if (!usable(ship)) return "invalid";
        Vessel vessel = (Vessel) ship;
        boolean pilot = ship.getControllingPassenger() == player;
        boolean captain = assigned && ship.getControllingPassenger() == npc;
        if (assigned && (!captain || !data.hasUUID("Ship") || !ship.getUUID().equals(data.getUUID("Ship"))))
            return "invalid";
        if (action.equals("inspect")) {
            if (!pilot && !captain && npc.getVehicle() != ship) return "invalid";
            data.putUUID("Ship", ship.getUUID());
            data.putString("VesselName", ship.getDisplayName().getString());
            data.putBoolean("Delegate", pilot);
            data.putInt("OnBoard",ship.getPassengers().size());
            data.putInt("Capacity",ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat small
                ? small.seatCount() : ship instanceof Brig ? 9 : ship instanceof Coaster ? 7 : ship instanceof Drakkar ? 5 : 2);
            data.putInt("HullGap", (int)Math.ceil(vessel.hull().halfLength()*2+4));
            if (captain && player.getVehicle() instanceof Boat flag && flag != ship
                    && flag.getControllingPassenger() == player && usable(flag)) {
                data.putUUID("Flagship",flag.getUUID());
                data.putString("FlagName",flag.getDisplayName().getString());
                data.putInt("FlagGap",(int)Math.ceil(((Vessel)flag).hull().halfLength()*2+4));
            }
            data.putBoolean("Aboard", npc.getVehicle() == ship);
            if(pilot && ship instanceof Brig brig && npc.getVehicle()==ship && !brig.raider()) {
                data.putBoolean("Boarding",true);
                int station=brig.crewStation(npc);
                if(brig.hardware().cannonSlot(station))data.putBoolean("CrewShot",true);
            }
            if ((ship instanceof Brig || ship instanceof Coaster) && ship instanceof WoodenShip wood && wood.destination() != null)
                data.putLong("Chart", wood.destination().asLong());
            return "ok";
        }
        if (!data.hasUUID("Ship") || !ship.getUUID().equals(data.getUUID("Ship"))) return "invalid";
        if(action.equals("crew_shot") || action.equals("boarding")) {
            if(!pilot || !(ship instanceof Brig brig) || brig.raider() || npc.getVehicle()!=ship
                    || !player.mayBuild() || npc.isNoAi() || CrewPost.crossing(brig,npc))return "invalid";
            if(action.equals("boarding"))return Boarding.begin(brig,npc)?"ok":"no_raid";
            return brig.hardware().crewShot(brig.crewStation(npc),npc)?"ok":"empty_station";
        }
        if (action.equals("leave") && npc.getVehicle() == ship && !captain) {
            npc.stopRiding();
            return "ok";
        }
        if (action.equals("take") && captain) {
            if (player.getVehicle() != ship && (player.isPassenger() || player.distanceToSqr(ship) > 144))
                return "near";
            if (!vessel.swapHelm(player)) return "full";
            vessel.captainHelm().release((Boat)ship);
            return "ok";
        }
        if (action.equals("stop") && captain) {
            vessel.captainHelm().accept(npc, null);
            return "ok";
        }
        if (!pilot && !captain) return "invalid";
        boolean delegate = action.equals("delegate");
        if (delegate && !pilot) return "invalid";
        if (action.equals("chart")) {
            if (!(ship instanceof Brig || ship instanceof Coaster) || !(ship instanceof WoodenShip wood)
                    || wood.destination() == null) return "target";
            data.putLong("Goal", wood.destination().asLong());
        } else if (!delegate && !action.equals("sail") && !action.equals("board")) return "invalid";
        BlockPos target = BlockPos.of(data.getLong("Goal"));
        if (!delegate && !action.equals("board")) {
            if (!data.contains("Goal", 4) || !ship.level().getWorldBorder().isWithinBounds(target)
                    || Math.abs(target.getX()) >= 30000000 || Math.abs(target.getZ()) >= 30000000) return "target";
            if (vessel.hardware().post().isPresent()) return "moored";
        }
        if (npc.getVehicle() != ship) {
            if (!pilot || npc.isPassenger() || npc.isLeashed() || npc.distanceToSqr(ship) > 144
                    || (!DeckAnimals.of(ship).walking(npc) && !player.hasLineOfSight(npc))) return "near";
            if (!DeckAnimals.of(ship).board(npc, vessel)) return "full";
        }
        if (action.equals("board")) return "ok";
        if (!captain && !vessel.swapHelm(npc)) return "full";
        vessel.captainHelm().accept(npc, delegate ? null : target);
        return "ok";
    }

    /** Re-check both ends on each renewal, including the player actually steering the flagship. */
    public static String follow(Mob npc, UUID owner, UUID flagship, int slot, int count, String shape, int spacing) {
        Entity ship = npc.getVehicle();
        if (!(npc.level() instanceof ServerLevel sea) || !usable(ship)
                || ship.getControllingPassenger() != npc || !npc.isAlive()) return "lost";
        var helm = ((Vessel)ship).captainHelm();
        Entity leader = sea.getEntity(flagship);
        if (!usable(leader) || ship == leader || !(leader.getControllingPassenger() instanceof ServerPlayer player)
                || !player.isAlive() || player.isSpectator() || !player.getUUID().equals(owner)
                || ship.distanceToSqr(leader) > 256*256 || slot < 1 || slot > count || count > 6) {
            helm.accept(npc,null);
            return "waiting";
        }
        var route = ((Vessel)leader).captainHelm().route();
        var target = route.target(sea,(Boat)leader,(Boat)ship,slot,count,shape,Math.max(12,Math.min(28,spacing)));
        return helm.track(npc,target);
    }

    /** A one-tick lease, renewed only by the currently hired pilot. */
    public static String navigate(Mob npc, BlockPos target) {
        Entity ship = npc.getVehicle();
        if (!usable(ship) || ship.getControllingPassenger() != npc || !npc.isAlive()) return "lost";
        return ((Vessel)ship).captainHelm().accept(npc, target);
    }
}
