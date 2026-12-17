package com.yab1oko.yblkships.drakkar;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.phys.Vec3;

final class DeckSeats {
    // Preserve the two existing midship seats and all saved pilot/passenger IDs.
    private static final int[] BRIG_SIDES = {-1, 1, 4, -1, -1, 0, 2, 3, 5};
    private static final int[] COASTER_SIDES = {-1, -1, -1, -1, -1, 0, 1};
    private final int[] sides;
    private final Boat ship;
    private final EntityDataAccessor<CompoundTag> slots;
    private final CabinEntrance[] targets;
    private CabinEntrance sailControl;
    private final CabinEntrance[] foldedMast = new CabinEntrance[2];
    private CabinEntrance jibControl;
    private CabinEntrance netControl;
    private CabinEntrance anchorControl;
    private CabinEntrance bowStation;
    private final CabinEntrance[] stations = new CabinEntrance[4];

    DeckSeats(Boat ship, EntityDataAccessor<CompoundTag> slots, int capacity) {
        this.ship = ship;
        this.slots = slots;
        this.sides = ship instanceof Brig ? BRIG_SIDES : ship instanceof Coaster ? COASTER_SIDES : new int[0];
        this.targets = new CabinEntrance[Math.max(capacity, sides.length)];
    }

    int capacity() {
        return targets.length;
    }

    private Vec3 station(int seat) {
        if (seat < 0 || seat >= sides.length || sides[seat] < 0) return null;
        ShipHardware fittings = ((ShipHardware.Owner)ship).hardware();
        int slot = sides[seat];
        if (!fittings.installed(slot)) return fittings.point(slot);
        Vec3 p = fittings.point(slot);
        double inboard = Math.min(1.04, Math.abs(p.x) - 0.4);
        double x = Math.copySign(Math.abs(p.x) - inboard, p.x);
        return new Vec3(x, floor(p.z) + 0.02, p.z);
    }

    private double floor(double z) {
        return ship instanceof Brig b ? b.deckHeight(z) : ((Coaster)ship).floorHeight(z);
    }

    private Vec3 world(Vec3 point) {
        return ship.position().add(point.yRot((float)-Math.toRadians(ship.getYRot())));
    }

    int crewStation(Entity rider) {
        int seat=assignedSeat(rider);
        return seat>=0 && seat<sides.length ? sides[seat] : -1;
    }

    Vec3 sidePosition(Entity passenger) {
        if (!(passenger instanceof Player)) {
            int gun=crewStation(passenger);
            if (!(ship instanceof Brig) || gun<0 || !((Brig)ship).hardware().installed(gun))return null;
        }
        Vec3 point = station(assignedSeat(passenger));
        if (point == null) return null;
        int slot = sides[assignedSeat(passenger)];
        if (!CrewPost.standing(passenger) && ((ShipHardware.Owner) ship).hardware().installed(slot)) {
            float yaw = ((ShipHardware.Owner) ship).hardware().restYaw(slot);
            passenger.setYBodyRot(yaw);
        }
        return world(point);
    }

    Vec3 exit(LivingEntity passenger) {
        // Vanilla may already have removed the rider from the passenger list.
        if (ship instanceof Brig || ship instanceof Coaster) {
            double roof = ship instanceof Brig ? Brig.ROOF_HEIGHT : Coaster.ROOF_HEIGHT;
            if (assignedSeat(passenger) == 0 || passenger.getY() - ship.getY() > roof - .45) {
                for (double x : new double[]{0, .65, -.65}) {
                    Vec3 helm = world(new Vec3(x, roof + .025, ship instanceof Brig ? -7.55 : -4.5));
                    if (ship.level().noCollision(passenger, passenger.getBoundingBox().move(helm.subtract(passenger.position()))))
                        return helm;
                }
            }
        }
        Vec3 seat = station(assignedSeat(passenger));
        if (seat == null) return null;
        for (double step : new double[]{0, 0.75, -0.75}) {
            double z = seat.z + step;
            Vec3 landing = world(new Vec3(seat.x - Math.copySign(0.55, seat.x), floor(z) + 0.04, z));
            var box = passenger.getBoundingBox().move(landing.subtract(passenger.position()));
            if (ship.level().noCollision(passenger, box)
                && ship.getPassengers().stream().noneMatch(other -> other != passenger && other.getBoundingBox().intersects(box))) {
                return landing;
            }
        }
        return null;
    }

    int index(Entity rider) {
        int assigned = assignedSeat(rider);
        return assigned < 0 ? ship.getPassengers().indexOf(rider) : assigned;
    }

    private int assignedSeat(Entity rider) {
        CompoundTag assigned = (CompoundTag)this.ship.getEntityData().get(this.slots);

        for (int i = 0; i < this.targets.length; i++) {
            String key = Integer.toString(i);
            if (assigned.hasUUID(key) && rider.getUUID().equals(assigned.getUUID(key))) {
                return i;
            }
        }

        return -1;
    }

    LivingEntity pilot() {
        for (Entity rider : this.ship.getPassengers()) {
            if (rider instanceof LivingEntity living && this.index(rider) == 0) {
                return living;
            }
        }

        return null;
    }

    boolean occupied(int gun) {
        for (Entity rider : ship.getPassengers()) {
            int seat = assignedSeat(rider);
            if (seat >= 0 && seat < sides.length && sides[seat] == gun) return true;
        }
        return false;
    }

    boolean boardGun(Player player, int gun) {
        for (int seat = 0; seat < this.sides.length; seat++) {
            if (this.sides[seat] == gun) {
                return this.board(player, seat);
            }
        }

        return false;
    }

    boolean swapHelm(LivingEntity next) {
        LivingEntity previous = pilot();
        if (previous == null || next == previous) return false;
        if (!ship.hasPassenger(next)) {
            for (int i=1;i<Math.min(5,capacity());i++) {
                if (ship instanceof Coaster c && !c.weatherDeck().fitting(i-1).isEmpty()) continue;
                if (board(next,i)) break;
            }
        }
        if (!ship.hasPassenger(next)) return false;
        int other = index(next);
        if (other < 1 || other >= 5) return false;
        CompoundTag map = ship.getEntityData().get(slots).copy();
        map.putUUID("0", next.getUUID());
        map.putUUID(Integer.toString(other), previous.getUUID());
        ship.getEntityData().set(slots,map);
        return true;
    }

    boolean seatAnimal(net.minecraft.world.entity.Mob mob) {
        for (int i=1;i<Math.min(5,capacity());i++) {
            if (ship instanceof Coaster c && !c.weatherDeck().fitting(i-1).isEmpty()) continue;
            if (board(mob,i)) return true;
        }
        return false;
    }

    boolean board(LivingEntity player, int slot) {
        if (slot >= 5 && sides.length > 0 && station(slot) == null) return false;
        if (slot >= 0 && slot < this.targets.length && !player.isPassenger() && !player.isSpectator()) {
            for (Entity rider : this.ship.getPassengers()) {
                if (this.index(rider) == slot) {
                    return false;
                }
            }

            CompoundTag updated = new CompoundTag();

            for (Entity riderx : this.ship.getPassengers()) {
                updated.putUUID(Integer.toString(this.index(riderx)), riderx.getUUID());
            }

            if (!player.startRiding(this.ship)) {
                return false;
            } else {
                if (this.ship instanceof Coaster coaster && slot > 0 && slot < 5) {
                    coaster.weatherDeck().unloadFormerStation(slot - 1);
                }

                updated.putUUID(Integer.toString(slot), player.getUUID());
                this.ship.getEntityData().set(this.slots, updated);
                return true;
            }
        } else {
            return false;
        }
    }

    void update(ServerLevel sea) {
        if (sides.length > 0) {
            for (Entity rider : java.util.List.copyOf(ship.getPassengers())) {
                int seat = assignedSeat(rider);
                if (seat >= 5 && station(seat) == null) rider.stopRiding();
            }
        }
        if (this.ship instanceof Drakkar drakkar && drakkar.ready()) {
            for (int i = 0; i < this.stations.length; i++) {
                Vec3 mount = Drakkar.stationPoint(i);
                this.stations[i] = CabinEntrance.seat(sea, this.ship, this, this.stations[i], 60 + i, mount);
            }
        }

        if (this.ship instanceof FishingLaunch) {
            this.bowStation = CabinEntrance.seat(sea, this.ship, this, this.bowStation, 8, FishingLaunch.BOW_STATION);
            this.netControl = CabinEntrance.seat(sea, this.ship, this, this.netControl, 6, new Vec3(0.0, 1.54, -2.14));
        }

        if (this.ship instanceof Coaster || this.ship instanceof Brig || this.ship instanceof Drakkar) {
            Vec3 winch = this.ship instanceof Coaster
                ? new Vec3(1.48, 2.1499999523162843, 4.52)
                : (this.ship instanceof Brig ? new Vec3(3.14, 2.59, 4.92) : Drakkar.ANCHOR_LEAD.add(0.0, 0.66, 0.0));
            this.anchorControl = CabinEntrance.seat(sea, this.ship, this, this.anchorControl, 7, winch);
        }

        Vec3 sail;
        if (this.ship instanceof Coaster c) {
            sail = new Vec3(0.0, c.floorHeight(-2.3125) + 0.65, -2.3125);
            this.jibControl = CabinEntrance.seat(sea, this.ship, this, this.jibControl, 9, new Vec3(0.0, c.floorHeight(3.0) + 0.65, 3.0));
        } else if (this.ship instanceof Brig b) {
            sail = new Vec3(0.0, b.deckHeight(-2.75) + 0.65, -2.75);
            this.jibControl = CabinEntrance.seat(sea, this.ship, this, this.jibControl, 9, new Vec3(0.0, b.deckHeight(3.6) + 0.65, 3.6));
        } else if (this.ship instanceof FishingLaunch launch) {
            double lowered = Math.max(0, (launch.fold(1) * 1.35 - .6) / .75);
            sail = new Vec3(.81, 1.24, 1.44 - 1.55 * lowered);
            // Follow the spar along its length without blocking the bow station or the net.
            for (int i = 0; i < foldedMast.length; i++) {
                if (lowered > .78) {
                    double reach = i == 0 ? .53 : 2.57;
                    Vec3 grip = new Vec3(.81, 1.22 + reach * Math.cos(lowered * Math.toRadians(86)),
                        1.44 - reach * Math.sin(lowered * Math.toRadians(86)));
                    foldedMast[i] = CabinEntrance.seat(sea, ship, this, foldedMast[i], 5, grip);
                } else if (foldedMast[i] != null) {
                    foldedMast[i].discard();
                    foldedMast[i] = null;
                }
            }
        } else {
            sail = new Vec3(0.0, 1.30, .469);
        }

        this.sailControl = CabinEntrance.seat(sea, this.ship, this, this.sailControl, 5, sail);

        for (int i = 0; i < this.targets.length; i++) {
            // Mount and passenger share one target, owned by ShipHardware.
            if (i < sides.length && sides[i] >= 0) continue;
            Vec3 point;
            if (this.ship instanceof Coaster coaster) {
                point = i == 0 ? new Vec3(0.0, 5.249999952316284, -3.75) : coaster.weatherDeck().point(i - 1);
            } else if (this.ship instanceof Brig brig) {
                double z = i < 3 ? -0.7 : (i == 3 ? 2.5 : 6.25);
                point = i == 0 ? new Vec3(0.0, 4.55, -6.75) : new Vec3(i == 1 ? -2.4 : (i == 2 ? 2.4 : 0.0), brig.deckHeight(z), z);
            } else if (this.ship instanceof Drakkar drakkar) {
                // Offset only the interaction target. The pilot still sits on the centre line.
                point = drakkar.bench(i).add(i==0 ? .18 : 0,0,0);
            } else {
                point = new Vec3(0.0, 1.02, i == 0 ? -0.31 : -1.16);
            }

            this.targets[i] = CabinEntrance.seat(sea, this.ship, this, this.targets[i], i, point);
        }
    }
}
