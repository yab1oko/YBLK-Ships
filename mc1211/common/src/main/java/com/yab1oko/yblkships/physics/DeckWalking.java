package com.yab1oko.yblkships.physics;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.CabinEntrance;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.Mob;

public final class DeckWalking {
    private final Entity ship;
    private final DeckWalking.Sync sync;
    private static final Map<ServerPlayer, WeakReference<DeckWalking>> carriers = new WeakHashMap<>();
    private final Map<UUID, DeckWalking.Contact> walkers = new HashMap<>();
    private final Map<UUID, Long> released = new HashMap<>();

    public DeckWalking(Entity ship, DeckWalking.Sync sync) {
        this.ship = ship;
        this.sync = sync;
    }

    /** Implemented on the server connection. Only the teleport that landed on this deck
     * may follow the ship while its acknowledgement is in flight. */
    public interface BoardingTeleport {
        Vec3 yblkShips$carryLanding(Vec3 previous, Vec3 current);
    }

    public static boolean attached(ServerPlayer player) {
        WeakReference<DeckWalking> ref = carriers.get(player);
        DeckWalking controller = ref == null ? null : ref.get();
        return controller != null && controller.carries(player);
    }

    static boolean attached(ServerPlayer player, Entity vessel) {
        var ref=carriers.get(player);
        var deck=ref==null ? null : ref.get();
        return deck!=null && deck.ship==vessel && deck.carries(player);
    }

    public boolean carries(ServerPlayer player) {
        return this.ship.isAlive()
            && player.level() == this.ship.level()
            && !player.isSleeping()
            && !player.isPassenger()
            && !player.isSpectator()
            && !player.getAbilities().flying
            && player.distanceToSqr(this.ship) <= this.reachSquared()
            && this.walkers.containsKey(player.getUUID());
    }

    public void input(ServerPlayer player, int keys) {
        DeckWalking.Contact contact = this.walkers.get(player.getUUID());
        if (contact != null) {
            contact.keys = keys & 31;
        }
    }

    private double reachSquared() {
        return this.ship instanceof Brig ? 132.0 : (this.ship instanceof Coaster ? 64.0 : 36.0);
    }

    public static double floorOffset(Entity ship) {
        return ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat && boat.sloop() ? 1.375 : ship.getBbHeight();
    }

    public void acquire() {
        long now = this.ship.level().getGameTime();
        this.released.values().removeIf(until -> until <= now);
        double radius = Math.hypot(((HullCollision.Vessel)this.ship).hull().halfLength(), ((HullCollision.Vessel)this.ship).hull().halfWidth());
        AABB candidates = new AABB(
            this.ship.getX() - radius,
            this.ship.getY() + floorOffset(this.ship) - 1.4,
            this.ship.getZ() - radius,
            this.ship.getX() + radius,
            this.ship instanceof Brig
                ? this.ship.getY() + 4.25 + 0.3
                : (this.ship instanceof Coaster ? this.ship.getY() + 4.924999952316284 + 0.3 : this.ship.getY() + floorOffset(this.ship) + 0.2),
            this.ship.getZ() + radius
        );

        for (ServerPlayer p : this.ship.level().getEntitiesOfClass(ServerPlayer.class, candidates)) {
            if (!p.isSleeping()
                && !p.isPassenger()
                && !p.isSpectator()
                && !p.getAbilities().flying
                && !(p.getDeltaMovement().y > 0.08)
                && !this.walkers.containsKey(p.getUUID())
                && !this.released.containsKey(p.getUUID())
                && !attached(p)) {
                Vec3 local = p.position().subtract(this.ship.position()).multiply(1.0, 0.0, 1.0).yRot((float)Math.toRadians(this.ship.getYRot()));
                double floor = this.ship.getY() + floorOffset(this.ship);
                if (this.ship instanceof Coaster coaster) {
                    double base = coaster.floorHeight(local.z);
                    boolean roof = coaster.onCabinRoof(local) && p.getY() > this.ship.getY() + 4.924999952316284 - 0.65;
                    if (!roof && !coaster.onWalkableDeck(local)) {
                        continue;
                    }

                    if (roof) {
                        local = local.add(0.0, 4.924999952316284 - base, 0.0);
                    }

                    floor = this.ship.getY() + base + local.y;
                }

                if (this.ship instanceof Brig brig) {
                    double basex = brig.deckHeight(local.z);
                    boolean roofx = brig.onCabinRoof(local) && p.getY() > this.ship.getY() + 4.25 - 0.65;
                    if (!roofx && !brig.onDeck(local)) {
                        continue;
                    }

                    if (roofx) {
                        local = local.add(0.0, 4.25 - basex, 0.0);
                    }

                    floor = this.ship.getY() + basex + local.y;
                }

                if (!(ship instanceof Brig || ship instanceof Coaster)
                        && !CabinWalls.supported(((HullCollision.Vessel)ship).hull(), local, p.getBbWidth() / 2)) continue;
                if (unsupported(this.ship,local,floor-this.ship.getY())) continue;
                double height = p.getY() - floor;
                if (!(height > 0.2)
                    && height >= -1.4
                    && (!(height < -0.16) || p.yo >= floor - 0.3 || p.yo >= floor - 0.15 + p.getDeltaMovement().y && p.getDeltaMovement().y < -0.35)
                    && !(Math.abs(local.x) > ((HullCollision.Vessel)this.ship).hull().halfWidth())
                    && !(Math.abs(local.z) > ((HullCollision.Vessel)this.ship).hull().halfLength())) {
                    var contact = new Contact(local);
                    contact.landing = p.position();
                    this.walkers.put(p.getUUID(), contact);
                    carriers.put(p, new WeakReference<>(this));
                    this.sync.send(p, this.ship, local, 0);
                }
            }
        }
    }

    private static boolean unsupported(Entity ship,Vec3 local,double floor) {
        if(!(ship instanceof com.yab1oko.yblkships.drakkar.WoodenShip hull))return false;
        return com.yab1oko.yblkships.drakkar.HullLeaks.foundering(hull)>=5
            || com.yab1oko.yblkships.drakkar.TimberCuts.unsupported(ship,local,floor);
    }

    static double animalFloor(Entity ship,Vec3 local) {
        if(ship instanceof com.yab1oko.yblkships.drakkar.WoodenShip s
                && com.yab1oko.yblkships.drakkar.DamageControl.leaving(s))return Double.NaN;
        double support=deckFloor(ship,local);
        return unsupported(ship,local,support)?Double.NaN:support;
    }

    private static double deckFloor(Entity ship,Vec3 local) {
        if (ship instanceof Brig b) {
            if (local.y>3.7 && b.onCabinRoof(local)) return 4.25;
            return b.onDeck(local)?b.deckHeight(local.z):Double.NaN;
        }
        if (ship instanceof Coaster c) {
            if (local.y>4.4 && c.onCabinRoof(local)) return 4.925;
            return c.onWalkableDeck(local)?c.floorHeight(local.z):Double.NaN;
        }
        var hull=((HullCollision.Vessel)ship).hull();
        if (Math.abs(local.z)>hull.halfLength()*.82 || Math.abs(local.x)>hull.halfWidth()*.82) return Double.NaN;
        return floorOffset(ship);
    }

    public static boolean putOnDeck(Entity ship,Mob mob,Vec3 near) {
        if (ship instanceof com.yab1oko.yblkships.rowboat.YblkRowboat boat && !boat.sloop()) return false;
        float heading=ship.getYRot()*Mth.DEG_TO_RAD;
        Vec3 local=near.subtract(ship.position()).yRot(heading);
        // Land on the same side as the last airborne frame. When occupied,
        // try the next patch of deck before falling back to the centre.
        double side=Math.copySign(.8,local.x);
        double[] xs=ship instanceof Brig ? new double[]{Math.max(-1.6,Math.min(1.6,local.x)),side,0,-side} : new double[]{side,-side,0};
        for (double z:new double[]{local.z,1,-1,2,-2,0}) for (double x:xs) {
            double floor=animalFloor(ship,new Vec3(x,0,z));
            if (!Double.isFinite(floor)) continue;
            Vec3 feet=ship.position().add(new Vec3(x,floor+.025,z).yRot(-heading));
            if (feet.distanceToSqr(near)>36) continue;
            var box=mob.getBoundingBox().move(feet.subtract(mob.position()));
            if (ship.level().getBlockCollisions(mob,box).iterator().hasNext()
                || !ship.level().getEntities(mob,box,e->e instanceof net.minecraft.world.entity.LivingEntity).isEmpty()) continue;
            mob.getNavigation().stop();
            mob.setPos(feet);
            DeckAnimals.of(ship).track(ship,mob);
            mob.setDeltaMovement(Vec3.ZERO);
            mob.fallDistance=0;
            mob.setOnGround(true);
            return true;
        }
        return false;
    }

    public final DeckAnimals animals=new DeckAnimals();

    public void advance() {
        if (!ship.level().isClientSide) animals.advance(ship, sync);
        Iterator<Entry<UUID, DeckWalking.Contact>> iterator = this.walkers.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry<UUID, DeckWalking.Contact> entry = iterator.next();
            Player p = this.ship.level().getPlayerByUUID(entry.getKey());
            DeckWalking.Contact contact = entry.getValue();
            if (p instanceof ServerPlayer player
                && !p.isSleeping()
                && !p.isPassenger()
                && !p.isSpectator()
                && !p.getAbilities().flying
                && !(p.distanceToSqr(this.ship) > this.reachSquared())
                && step(p, this.ship, contact)) {
                // Vanilla reapplies the pending world position on confirmation. Advance
                // that target only after a supported step, never after leaving the deck.
                if (contact.landing != null && player.connection instanceof BoardingTeleport connection) {
                    contact.landing = connection.yblkShips$carryLanding(contact.landing, player.position());
                }
                boolean moving = contact.keys != 0 || contact.lift > 0;
                if (moving != contact.moving || this.ship.tickCount % (moving ? 3 : 10) == 0) {
                    contact.moving = moving;
                    this.sync.send(player, this.ship, contact.local, (float)contact.lift);
                }
            } else {
                if (p instanceof ServerPlayer playerx) {
                    WeakReference<DeckWalking> ref = carriers.get(playerx);
                    if (ref != null && ref.get() == this) {
                        carriers.remove(playerx);
                    }

                    this.released.put(playerx.getUUID(), this.ship.level().getGameTime() + 3L);
                    this.sync.send(playerx, this.ship, null, 0);
                }

                iterator.remove();
            }
        }
    }

    public static boolean step(Player player, Entity ship, DeckWalking.Contact contact) {
        if (!player.isSleeping()
            && !player.isPassenger()
            && !player.isSpectator()
            && !player.getAbilities().flying
            && ship.isAlive()
            && player.level() == ship.level()) {
            Vec3 expected = ship.position().add(contact.local.yRot((float)(-Math.toRadians(ship.getYRot()))));
            double dx = player.getX() - expected.x;
            double dz = player.getZ() - expected.z;
            double deckFloor = ship instanceof Coaster coaster
                ? coaster.floorHeight(contact.local.z)
                : (ship instanceof Brig brig ? brig.deckHeight(contact.local.z) : floorOffset(ship));
            boolean followingMenu = ship.level().isClientSide() && player.containerMenu != player.inventoryMenu;
            if (followingMenu
                || !(Math.abs(player.getY() - expected.y - contact.lift - deckFloor) > 1.25)
                    && !(dx * dx + dz * dz > 4.0)
                    && !(player.getY() < ship.getY() - 1.0)
                    && !(player.getY() > ship.getY() + ship.getBbHeight() + 5.0)) {
                if ((contact.keys & 17) != 0 && contact.local.y < 1.0 && contact.lift == 0) {
                    CabinEntrance ladder = CabinEntrance.ladderAt(player, ship);
                    boolean descending = ladder != null
                        && ladder.role() == 120
                        && (contact.keys & 17) != 0
                        && Math.signum(contact.local.x) * player.getLookAngle().yRot(ship.getYRot() * (float) (Math.PI / 180.0)).x > 0.25;
                    if (ladder != null && !descending && ladder.climb(player)) {
                        return false;
                    }
                }

                boolean jumping = (contact.keys & 16) != 0;
                if (jumping && !contact.held && contact.lift == 0
                    && !(ship instanceof Coaster && contact.local.z < -2.6 && contact.local.y < 1.0)) {
                    contact.vertical = 0.42;
                }
                contact.held = jumping;
                double previousLift = contact.lift;
                contact.lift = Math.max(0, contact.lift + contact.vertical);
                contact.vertical = contact.lift == 0 ? 0 : (contact.vertical - 0.08) * 0.98;
                {
                    double x = ((contact.keys & 4) != 0 ? 1 : 0) - ((contact.keys & 8) != 0 ? 1 : 0);
                    double z = ((contact.keys & 1) != 0 ? 1 : 0) - ((contact.keys & 2) != 0 ? 1 : 0);
                    double speed = player.getAttributeValue(Attributes.MOVEMENT_SPEED) * 0.98 / 0.45399999999999996;
                    if (player.isCrouching()) {
                        speed *= player.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.SNEAKING_SPEED);
                    }

                    Vec3 delta = new Vec3(x, 0.0, z).normalize().scale(speed).yRot((float)Math.toRadians(ship.getYRot() - player.getYRot()));
                    if (player.level().isClientSide) {
                        Vec3 adjustment = contact.correction.scale(.18);
                        contact.correction = contact.correction.subtract(adjustment);
                        delta = delta.add(adjustment);
                    }
                    CabinWalls walls = CabinWalls.forShip(ship);
                    boolean open = ship instanceof Brig b && b.doorOpen() || ship instanceof Coaster c && c.doorOpen();
                    if (walls != null && (delta.lengthSqr() > 0 || contact.lift != previousLift)) {
                        Vec3 start = contact.local.add(0, deckFloor + previousLift, 0);
                        Vec3 sweep = walls.walk(start, player, delta.add(0, contact.lift - previousLift, 0), open);
                        if (sweep.y < contact.lift - previousLift) {
                            contact.lift = Math.max(0, previousLift + sweep.y);
                            contact.vertical = 0;
                        }
                        delta = new Vec3(sweep.x, 0, sweep.z);
                    }
                    Vec3 local = contact.local.add(delta);
                    HullCollision.Hull hull = ((HullCollision.Vessel)ship).hull();
                    // Leave the moving coordinate system before walk() clamps to the rail.
                    boolean roofLevel = contact.local.y > 1;
                    boolean overEdge = ship instanceof Brig b ? !(roofLevel ? b.onCabinRoof(local) : b.onDeck(local))
                        : ship instanceof Coaster co ? !(roofLevel ? co.onCabinRoof(local) : co.onWalkableDeck(local))
                        : !CabinWalls.supported(hull, local, player.getBbWidth() / 2);
                    if (overEdge && contact.lift >= 0.72 && !player.isCrouching()
                        && !(ship instanceof Brig && local.z < -6.15 && contact.local.y < 1)
                        && !(ship instanceof Coaster && local.z < -2.65 && contact.local.y < 1)) {
                        float yaw = (float)-Math.toRadians(ship.getYRot());
                        Vec3 start = ship.position().add(local.yRot(yaw)).add(0, deckFloor + contact.lift, 0);
                        if (player.level().noCollision(player, player.getBoundingBox().move(start.subtract(player.position())))) {
                            player.setPos(start);
                            player.setOnGround(false);
                            player.setDeltaMovement(ship.getDeltaMovement().multiply(1, 0, 1)
                                .add(delta.yRot(yaw)).add(0, contact.vertical, 0));
                            player.hurtMarked = !player.level().isClientSide;
                            return false;
                        }
                    }
                    if (overEdge
                        && !(ship instanceof Brig)
                        && !(ship instanceof Coaster)) {
                        if (hull.equals(HullCollision.Hull.ROWBOAT) && !player.isCrouching()) {
                            local = new Vec3(
                                Mth.clamp(local.x, -hull.halfWidth(), hull.halfWidth()), local.y, Mth.clamp(local.z, -hull.halfLength(), hull.halfLength())
                            );
                            if (!CabinWalls.supported(hull, local, player.getBbWidth() / 2)) local = contact.local;
                        } else {
                            if (!(ship instanceof Drakkar)) {
                                return false;
                            }

                            local = contact.local;
                        }
                    }

                    double floor = ship.getY() + floorOffset(ship);
                    if (ship instanceof Coaster coasterx) {
                        if (contact.lift == 0 && contact.local.y < 1.0 && Math.signum(contact.local.x) * delta.x > 0.0 && Math.abs(contact.local.x + delta.x) >= 2.08) {
                            for (Vec3 foot : coasterx.hardware().ladders()) {
                                if (Math.signum(foot.x) == Math.signum(contact.local.x)
                                    && !(foot.y > 1.0)
                                    && !(Math.abs(contact.local.z - foot.z) > 0.85 + player.getBbWidth() / 2.0F)) {
                                    Vec3 outward = new Vec3(foot.x, coasterx.floorHeight(foot.z) - 0.1, foot.z)
                                        .yRot(-ship.getYRot() * (float) (Math.PI / 180.0));
                                    player.setPos(ship.position().add(outward));
                                    player.setOnGround(false);
                                    player.setDeltaMovement(ship.getDeltaMovement().x, -0.12, ship.getDeltaMovement().z);
                                    player.fallDistance = 0.0F;
                                    return false;
                                }
                            }
                        }

                        local = coasterx.walk(contact.local, delta);
                        boolean roof = contact.local.y > 1.0;
                        if (roof && delta.z > 0.0 && local.z > -2.75 && Math.abs(local.x + 1.53125) < 0.42) {
                            Vec3 rung = new Vec3(-1.53125, 4.834999952316284, -2.37).yRot((float)(-Math.toRadians(ship.getYRot()))).add(ship.position());
                            player.setPos(rung);
                            player.setOnGround(false);
                            player.setDeltaMovement(ship.getDeltaMovement().x, -0.12, ship.getDeltaMovement().z);
                            player.fallDistance = 0.0F;
                            return false;
                        }

                        if (roof ? !coasterx.onCabinRoof(local) : !coasterx.onWalkableDeck(local)) {
                            return false;
                        }

                        double base = coasterx.floorHeight(local.z);
                        local = new Vec3(local.x, roof ? 4.924999952316284 - base : 0.0, local.z);
                        floor = ship.getY() + base + local.y;
                    }

                    if (ship instanceof Brig brigx) {
                        boolean roofx = contact.local.y > 1.0;
                        if (!roofx) {
                            if (contact.lift==0 && Math.abs(local.x)>=3.04 && Math.signum(contact.local.x)*delta.x>0) {
                                for (Vec3 foot:brigx.hardware().ladders()) {
                                    if (foot.y>1.0) continue;
                                    if (Math.signum(foot.x)!=Math.signum(local.x) || Math.abs(local.z-foot.z)>.85) continue;
                                    Vec3 rung=new Vec3(foot.x,brigx.deckHeight(foot.z)-.12,foot.z).yRot(-ship.getYRot()*Mth.DEG_TO_RAD);
                                    player.setPos(ship.position().add(rung));
                                    player.setOnGround(false);
                                    player.setDeltaMovement(0,-.15,0);
                                    player.fallDistance=0;
                                    return false;
                                }
                            }
                            local = brigx.walk(contact.local, local);
                        }

                        if (roofx ? !brigx.onCabinRoof(local) : !brigx.onDeck(local)) {
                            return false;
                        }

                        double base = brigx.deckHeight(local.z);
                        local = new Vec3(local.x, roofx ? 4.25 - base : 0.0, local.z);
                        floor = ship.getY() + base + local.y;
                    }

                    if (walls != null && !roofLevel && floor > ship.getY() + deckFloor + 1e-6) {
                        double rise = floor - ship.getY() - deckFloor;
                        double allowed = walls.rise(local.add(0, deckFloor + contact.lift, 0), player, rise, open);
                        if (allowed < rise) {
                            contact.lift = Math.max(0, contact.lift - (rise - allowed));
                            contact.vertical = Math.min(0, contact.vertical);
                        }
                    }
                    if (player.level().isClientSide) {
                        float stride = (float)Math.min(.34, local.subtract(contact.local).horizontalDistance());
                        // Vanilla sees world motion before this controller moves the player.
                        // Use the accepted step, so turns, blocked input and jumping in place stay still.
                        float pace = contact.lift == 0 && stride >= .02F ? Math.min(1F, stride * 4F) : 0F;
                        player.walkAnimation.update(pace, .48F);
                        player.walkDist = player.walkDistO + stride * .6F;
                        float targetBob = contact.lift == 0 ? Math.min(.085F, stride * .4F) : 0F;
                        player.bob = Mth.lerp(.32F, player.oBob, targetBob);
                    }
                    if(contact.lift<=0 && unsupported(ship,local,floor-ship.getY()))return false;
                    contact.local = local;
                    Vec3 feet = ship.position().add(local.yRot((float)(-Math.toRadians(ship.getYRot()))));
                    player.setPos(feet.x, floor + contact.lift, feet.z);
                    player.setOnGround(contact.lift == 0);
                    player.fallDistance = 0.0F;
                    player.setDeltaMovement(Vec3.ZERO);
                    return true;
                }
            } else {
                return false;
            }
        } else {
            return false;
        }
    }

    public static final class Contact {
        Vec3 local;
        private Vec3 landing;
        public int keys;
        private Vec3 correction = Vec3.ZERO;
        private double lift, vertical;
        private boolean held, moving;

        public void correct(Vec3 server) {
            double d = local.distanceToSqr(server);
            if (d > 4 || Math.abs(local.y - server.y) > .35) {
                local = server;
                correction = Vec3.ZERO;
            } else {
                // While walking, snapshots trail prediction by the network round trip.
                double tolerance = (keys & 15) != 0 ? .48 : .025;
                correction = d > tolerance*tolerance ? server.subtract(local).multiply(1,0,1) : Vec3.ZERO;
            }
        }

        public Contact(Vec3 local) {
            this.local = local;
        }
    }

    public interface Sync {
        void send(Entity player, Entity ship, Vec3 local, float lift);
    }
}
