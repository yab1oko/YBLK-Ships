package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.commands.RaiderShips;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.AbstractIllager;

/** One encounter per friendly brig. UUIDs stay on the server, including while
 * the fighters change vehicles or leave their posts to walk on deck. */
public final class CrewRoll {
    private final Set<UUID> crew = new HashSet<>(), raiders = new HashSet<>();
    private Brig patrol;
    private int finished = -1;

    public record Counts(int friends, int company, int foes, int patrol) {
        public static Counts read(int data) {
            return new Counts(data & 255, data >>> 8 & 255, data >>> 16 & 255, data >>> 24);
        }

        int encode() {
            return friends | company << 8 | foes << 16 | patrol << 24;
        }
    }

    private void reset(Brig ship) {
        crew.clear();
        raiders.clear();
        patrol = null;
        finished = -1;
        ship.crewRoll(0);
    }

    private static boolean companion(Entity rider) {
        return rider instanceof Mob && rider.isAlive()
                && BuiltInRegistries.ENTITY_TYPE.getKey(rider.getType()).getNamespace().equals("yblk_npc");
    }

    private static int living(ServerLevel sea, Set<UUID> members) {
        int n = 0;
        for (UUID id : members) {
            if (sea.getEntity(id) instanceof Mob mob && mob.isAlive()) n++;
        }
        return n;
    }

    void tick(Brig ship, ServerLevel sea) {
        if (finished >= 0) {
            if (ship.tickCount - finished >= 100) reset(ship);
            return;
        }
        if (patrol != null && (!patrol.isAlive() || ship.distanceToSqr(patrol) > 52 * 52
                || !RaiderShips.isRaid(patrol))) reset(ship);
        if (ship.transfer().contains("Lines")
                && sea.getEntity(ship.transfer().getInt("Target")) instanceof Brig target && target != patrol) {
            // An explicit crossing takes precedence over another nearby patrol.
            reset(ship);
            patrol = target;
        }
        if (patrol == null) {
            if (ship.tickCount % 5 != 0 || ship.getPassengers().stream().noneMatch(r -> r instanceof ServerPlayer && r.isAlive())
                    || ship.getPassengers().stream().noneMatch(CrewRoll::companion)) return;
            patrol = sea.getEntitiesOfClass(Brig.class, ship.getBoundingBox().inflate(40, 6, 40),
                    b -> b.raider() && b.isAlive() && RaiderShips.isRaid(b)
                            && ship.distanceToSqr(b) <= 40 * 40
                            && b.getPassengers().stream().anyMatch(e -> e instanceof AbstractIllager && e.isAlive()))
                    .stream().min(Comparator.comparingDouble(b -> ship.distanceToSqr(b))).orElse(null);
            if (patrol == null) return;
        }
        for (Entity rider : ship.getPassengers())
            if (companion(rider)) crew.add(rider.getUUID());
        for (Entity guard : patrol.getPassengers())
            if (guard instanceof AbstractIllager && guard.isAlive()) raiders.add(guard.getUUID());
        if (crew.isEmpty() || raiders.isEmpty()) {
            reset(ship);
            return;
        }
        int allies = living(sea, crew), enemies = living(sea, raiders);
        ship.crewRoll(new Counts(allies, crew.size(), enemies, raiders.size()).encode());
        if (allies == 0 || enemies == 0) finished = ship.tickCount;
    }
}