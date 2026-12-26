package com.yab1oko.yblkships.physics;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.PriorityQueue;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

/** Short detours in deck coordinates. The block navigator cannot see a moving floor. */
final class DeckRoute {
    private static final double STEP = .25;
    private static final int[][] DIRECTIONS = {{1,0},{-1,0},{0,1},{0,-1}};
    private record Node(int x, int z, Vec3 point, Node parent, int cost, double score)
            implements Comparable<Node> {
        public int compareTo(Node other) { return Double.compare(score, other.score); }
    }

    private final ArrayDeque<Vec3> path = new ArrayDeque<>();
    private Vec3 goal;
    private int retry;

    Vec3 step(Entity ship, Mob mob, CabinWalls walls, boolean open, Vec3 from, Vec3 target,
              double speed, double stop) {
        if (goal == null || goal.distanceToSqr(target) > .25) {
            path.clear();
            goal = target;
            retry = 0;
        }
        Vec3 toward = target.subtract(from).multiply(1,0,1);
        double distance = toward.length();
        if (distance <= stop) {
            path.clear();
            return Vec3.ZERO;
        }
        while (!path.isEmpty() && path.peek().subtract(from).horizontalDistanceSqr() < .001)
            path.remove();
        if (path.isEmpty()) {
            Vec3 direct = toward.scale(Math.min(speed, distance-stop)/distance);
            if (test(ship, mob, walls, open, from, direct) != null) return direct;
            if (ship.tickCount < retry) return Vec3.ZERO;
            retry = ship.tickCount + 12;
            search(ship, mob, walls, open, from, target);
        }
        if (path.isEmpty()) return Vec3.ZERO;
        Vec3 to = path.peek().subtract(from).multiply(1,0,1);
        Vec3 move = to.normalize().scale(Math.min(speed, to.length()));
        if (test(ship, mob, walls, open, from, move) != null) return move;
        path.clear();
        return Vec3.ZERO;
    }

    private void search(Entity ship, Mob mob, CabinWalls walls, boolean open, Vec3 start, Vec3 target) {
        var queue = new PriorityQueue<Node>();
        var seen = new HashSet<Integer>();
        queue.add(new Node(0,0,start,null,0,0));
        // Bound work even for unreachable targets behind a closed cabin door.
        while (!queue.isEmpty() && seen.size() < 384) {
            Node n = queue.remove();
            if (!seen.add((n.x << 16) | (n.z & 65535))) continue;
            if (n.point.distanceToSqr(target) < .0625) {
                for (; n.parent != null; n = n.parent) path.addFirst(n.point);
                return;
            }
            for (int[] dir : DIRECTIONS) {
                int x = n.x + dir[0], z = n.z + dir[1];
                if (seen.contains((x << 16) | (z & 65535))) continue;
                Vec3 end = test(ship, mob, walls, open, n.point, new Vec3(dir[0]*STEP,0,dir[1]*STEP));
                if (end != null) queue.add(new Node(x,z,end,n,n.cost+1,
                        n.cost+1+end.distanceTo(target)/STEP));
            }
        }
    }

    private static Vec3 test(Entity ship, Mob mob, CabinWalls walls, boolean open, Vec3 from, Vec3 move) {
        Vec3 end = from.add(move);
        double floor = DeckWalking.animalFloor(ship,end);
        if (!Double.isFinite(floor) || Math.abs(floor-from.y) > .6) return null;
        if (walls != null && (walls.walk(from,mob,move,open).distanceToSqr(move) > 1e-10
                || floor > from.y && walls.rise(end,mob,floor-from.y,open) < floor-from.y-1e-7)) return null;
        return new Vec3(end.x,floor,end.z);
    }
}
