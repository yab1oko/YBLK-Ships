package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.commands.RaiderShips;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Transient crew assignments, shared by both loaders. */
public final class CrewPost {
    private CrewPost() {}

    public static boolean standing(net.minecraft.world.entity.Entity rider) {
        return rider instanceof net.minecraft.world.entity.monster.AbstractIllager
                || (rider instanceof Mob && net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE
                        .getKey(rider.getType()).getNamespace().equals("yblk_npc"));
    }

    public static boolean crossing(WoodenShip ship, Mob crew) {
        return !(ship instanceof Brig brig && brig.raider()) && Boarding.line(ship,crew)!=null;
    }

    public static float approachStep(WoodenShip ship, Mob crew, float partial) {
        var path = Boarding.line(ship,crew);
        if (path==null) return 0;
        int run = path.getInt("Run");
        if (run == 0) return 0;
        float tick = ship.level().getGameTime() - path.getLong("Start") - 1 + partial + run;
        if (tick <= 0 || tick >= run) return 0;
        return Mth.sin(tick * .58F) * Math.min(1, Math.min(tick,run - tick) / 3F);
    }

    public static int timeToLand(WoodenShip ship, Mob crew) {
        var path=Boarding.line(ship,crew);
        return path==null ? 0 : (int)(path.getLong("Start") + Boarding.TICKS - ship.level().getGameTime());
    }

    public static float progress(WoodenShip ship, Mob crew, float partial) {
        var path=Boarding.line(ship,crew);
        return path==null ? -1 : Boarding.progress(ship, path, partial);
    }

    public static int swingSide(WoodenShip ship) {
        return ship.transfer().getInt("Side");
    }

    public static int ropeSlot(WoodenShip ship, Mob crew) {
        var path=Boarding.line(ship,crew);
        return path==null ? 0 : path.getInt("Slot");
    }

    /** World heading of the assigned post, or the line to the landing point. */
    public static float stationYaw(WoodenShip ship, Mob crew) {
        float course = ship.getYRot();
        CompoundTag tag = ship.transfer();
        if (ship instanceof Brig brig && brig.raider()) {
            if (tag.hasUUID(RaiderShips.PORT) && tag.getUUID(RaiderShips.PORT).equals(crew.getUUID())) return course + 90;
            if (tag.hasUUID(RaiderShips.STARBOARD) && tag.getUUID(RaiderShips.STARBOARD).equals(crew.getUUID())) return course - 90;
            return course;
        }
        var path=Boarding.line(ship,crew);
        if (path!=null
                && ship.level().getEntity(tag.getInt("Target")) instanceof WoodenShip other) {
            var start = new Vec3(path.getDouble("X"), 0, path.getDouble("Z"))
                    .yRot(-course * Mth.DEG_TO_RAD).add(ship.position());
            var end = new Vec3(path.getDouble("DeckX"), 0, path.getDouble("DeckZ"))
                    .yRot(-other.getYRot() * Mth.DEG_TO_RAD).add(other.position());
            return (float)Math.toDegrees(Math.atan2(start.x - end.x, end.z - start.z));
        }
        if (!(ship instanceof Brig brig)) return course;
        int slot = brig.crewStation(crew);
        return slot >= 0 && brig.hardware().installed(slot) ? brig.hardware().restYaw(slot) : course;
    }

    // Use the existing crew data on the raider. Only send a change of focus,
    // never a stream of per-frame rotations. No entity ids enter the save.
    public static void focus(Brig brig, CompoundTag next) {
        CompoundTag current = brig.transfer();
        if (next.equals(current.getCompound("Opponents"))) return;
        CompoundTag updated = current.copy();
        if (next.isEmpty()) updated.remove("Opponents");
        else updated.put("Opponents", next);
        brig.transfer(updated);
    }

    public static Mob opponent(Brig brig, Mob crew) {
        CompoundTag targets = brig.transfer().getCompound("Opponents");
        String key = Integer.toString(crew.getId());
        return targets.contains(key) && brig.level().getEntity(targets.getInt(key)) instanceof Mob target
                && target.isAlive() && target.distanceToSqr(brig) < 225 ? target : null;
    }
}
