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

    public static void localDeck(Entity ship) {
        localDeck = ship;
    }

    static boolean onDeck(Entity ship) {
        return ship == localDeck;
    }

    private final Map<Integer, DeckAvatars.Contact> contacts = new HashMap<>();

    public void clear() {
        localDeck = null;
        supports.clear();
        this.contacts.clear();
    }

    public void receive(int walkerId, int shipId, Vec3 local, float lift) {
        DeckAvatars.Contact current = this.contacts.get(walkerId);
        if (local == null) {
            if (current != null && current.shipId == shipId) {
                this.contacts.remove(walkerId);
            }
        } else if (current != null && current.shipId == shipId) {
            current.target = local.add(0, lift, 0);
            current.steps = 3;
            current.age = 0;
        } else {
            this.contacts.put(walkerId, new DeckAvatars.Contact(shipId, local.add(0, lift, 0)));
        }
    }

    public void tick(ClientLevel level) {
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
                            float stride = (float)Math.min(1.0, previous.subtract(contact.local).horizontalDistance() * 4.0);
                            avatar.walkAnimation.setSpeed(stride);
                            avatar.walkAnimation.update(stride, 1.0F);
                            return false;
                        }
                    }
                );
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
