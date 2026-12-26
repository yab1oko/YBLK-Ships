package com.yab1oko.yblkships.client;

import com.yab1oko.yblkships.drakkar.Brig;
import com.yab1oko.yblkships.drakkar.Coaster;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

public final class DeckAvatars {
    private static Entity localDeck;
    private static final java.util.WeakHashMap<Entity,Integer> supports=new java.util.WeakHashMap<>();

    static Entity support(Entity viewer) {
        if (viewer==net.minecraft.client.Minecraft.getInstance().player) return localDeck;
        Integer id=supports.get(viewer);
        return id==null ? null : viewer.level().getEntity(id);
    }

    /** Deck walkers animate once per tick from displacement relative to the hull. */
    public static boolean controlsStride(Entity entity) {
        if (entity instanceof net.minecraft.world.entity.player.Player) return support(entity) != null;
        return entity instanceof net.minecraft.world.entity.Mob mob && supports.containsKey(mob)
                && CrewFacing.sailor(mob);
    }

    public static void localDeck(Entity ship) {
        localDeck = ship;
    }

    static boolean onDeck(Entity ship) {
        return ship == localDeck;
    }

    private final CrewFacing crew = new CrewFacing();
    private final Map<Integer, DeckAvatars.Contact> contacts = new HashMap<>();

    public void clear() {
        localDeck = null;
        supports.clear();
        this.contacts.clear();
        crew.clear();
    }

    public void receive(int walkerId, int shipId, Vec3 local, float lift) {
        DeckAvatars.Contact current = this.contacts.get(walkerId);
        if (local == null) {
            if (current != null && current.shipId == shipId) {
                this.contacts.remove(walkerId);
            }
        } else if (current != null && current.shipId == shipId) {
            current.target = local.add(0, lift, 0);
            current.steps = Math.max(3, current.steps);
            current.age = 0;
        } else {
            this.contacts.put(walkerId, new DeckAvatars.Contact(shipId, local.add(0, lift, 0)));
        }
    }

    public void tick(ClientLevel level) {
        HammerPose.tick(level);
        if (level == null) {
            this.clear();
        } else {
            supports.clear();
            this.contacts
                .entrySet()
                .removeIf(
                    entry -> {
                        DeckAvatars.Contact contact = entry.getValue();
                        Entity ship = level.getEntity(contact.shipId);
                        if (++contact.age > 45) {
                            return true;
                        } else if (!(level.getEntity(entry.getKey()) instanceof net.minecraft.world.entity.LivingEntity avatar
                                && (avatar instanceof RemotePlayer || avatar instanceof net.minecraft.world.entity.Mob) && ship != null)) {
                            return false;
                        } else if (avatar.isPassenger() || avatar instanceof net.minecraft.world.entity.Mob mob && (mob.isLeashed() || mob.distanceToSqr(ship)>256)) {
                            return true;
                        } else {
                            supports.put(avatar,contact.shipId);
                            if (avatar instanceof net.minecraft.world.entity.Mob mob) {
                                Vec3 post = crew.lastPost(mob);
                                if (post != null && post.distanceToSqr(mob.position()) < 36) {
                                    // Blend the dismount onto the first walking contact, even
                                    // when the receiving vessel is facing the other way.
                                    contact.local = post.subtract(ship.xo,ship.yo,ship.zo)
                                            .yRot(ship.yRotO * net.minecraft.util.Mth.DEG_TO_RAD);
                                    contact.steps = Math.abs(contact.local.y - contact.target.y) > 1 ? 8 : 4;
                                }
                            }
                            Vec3 previous = contact.local;
                            if (contact.steps > 0) {
                                contact.local = previous.lerp(contact.target, 1.0 / contact.steps--);
                            }

                            Vec3 offset = contact.local.yRot((float)(-Math.toRadians(ship.getYRot())));
                            Vec3 old = previous.yRot((float)(-Math.toRadians(ship.yRotO)));
                            double height = avatar instanceof RemotePlayer ? floor(ship, contact.local.z) : 0;
                            double oldHeight = avatar instanceof RemotePlayer ? floor(ship, previous.z) : 0;
                            avatar.setPos(ship.getX() + offset.x, ship.getY() + height + offset.y, ship.getZ() + offset.z);
                            avatar.xo = ship.xo + old.x;
                            avatar.yo = ship.yo + oldHeight + old.y;
                            avatar.zo = ship.zo + old.z;
                            avatar.xOld = ship.xOld + old.x;
                            avatar.yOld = ship.yOld + oldHeight + old.y;
                            avatar.zOld = ship.zOld + old.z;
                            if (avatar instanceof net.minecraft.world.entity.Mob mob)
                                crew.walk(mob, ship, contact.local.subtract(previous).yRot(-ship.getYRot() * net.minecraft.util.Mth.DEG_TO_RAD));
                            float stride = (float)Math.min(1.0, previous.subtract(contact.local).horizontalDistance() * 4.0);
                            if (controlsStride(avatar)) {
                                // Ignore small corrections and ease into a stride, without
                                // letting knockback create a sprint in place.
                                avatar.walkAnimation.update(stride < .08F ? 0 : Math.min(.82F, stride), .48F);
                            } else {
                                avatar.walkAnimation.setSpeed(stride);
                                avatar.walkAnimation.update(stride, 1.0F);
                            }
                            return false;
                        }
                    }
                );
            crew.tick(level);
        }
    }

    private static double floor(Entity ship, double z) {
        if (ship instanceof Coaster coaster) return coaster.floorHeight(z);
        if (ship instanceof Brig brig) return brig.deckHeight(z);
        return com.yab1oko.yblkships.physics.DeckWalking.floorOffset(ship);
    }

    private static final class Contact {
        final int shipId;
        Vec3 local;
        Vec3 target;
        int steps;
        int age;

        Contact(int shipId, Vec3 local) {
            this.shipId = shipId;
            this.local = this.target = local;
        }
    }
}
