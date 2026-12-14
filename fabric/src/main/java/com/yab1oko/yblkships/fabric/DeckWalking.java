package com.yab1oko.yblkships.fabric;

import com.yab1oko.yblkships.physics.HullCollision;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.Map.Entry;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class DeckWalking {
    private static final Map<ServerPlayer, WeakReference<SailingShip>> carriers = new WeakHashMap<>();
    final Map<UUID, DeckWalking.Contact> walkers = new HashMap<>();

    public static boolean attached(ServerPlayer player) {
        WeakReference<SailingShip> ref = carriers.get(player);
        SailingShip ship = ref == null ? null : ref.get();
        return ship != null
            && ship.isAlive()
            && player.level() == ship.level()
            && !player.isPassenger()
            && !player.isSpectator()
            && !player.getAbilities().flying
            && player.distanceToSqr(ship) <= 36.0
            && ship.deck.carries(player);
    }

    void acquire(SailingShip ship) {
        AABB deck = ship.getBoundingBox();
        double radius = Math.hypot(ship.hull().halfLength(), ship.hull().halfWidth());
        AABB candidates = new AABB(ship.getX() - radius, deck.maxY - 0.65, ship.getZ() - radius, ship.getX() + radius, deck.maxY + 0.2, ship.getZ() + radius);

        for (ServerPlayer p : ship.level().getEntitiesOfClass(ServerPlayer.class, candidates)) {
            if (!p.isPassenger() && !p.isSpectator() && !p.getAbilities().flying && !(p.getDeltaMovement().y > 0.08) && !this.walkers.containsKey(p.getUUID())) {
                double height = p.getY() - deck.maxY;
                if (!(height > 0.2) && !(height < -0.65) && (!(height < -0.16) || !(p.yo < deck.maxY - 0.3))) {
                    Vec3 local = p.position().subtract(ship.position()).multiply(1.0, 0.0, 1.0).yRot((float)Math.toRadians(ship.getYRot()));
                    if (!(Math.abs(local.x) > ship.hull().halfWidth()) && !(Math.abs(local.z) > ship.hull().halfLength())) {
                        this.walkers.put(p.getUUID(), new DeckWalking.Contact(local));
                        carriers.put(p, new WeakReference<>(ship));
                        sync(p, ship, local);
                    }
                }
            }
        }
    }

    void advance(SailingShip ship) {
        Iterator<Entry<UUID, DeckWalking.Contact>> iterator = this.walkers.entrySet().iterator();

        while (iterator.hasNext()) {
            Entry<UUID, DeckWalking.Contact> entry = iterator.next();
            Player p = ship.level().getPlayerByUUID(entry.getKey());
            DeckWalking.Contact contact = entry.getValue();
            if (p instanceof ServerPlayer player
                && !p.isPassenger()
                && !p.isSpectator()
                && !p.getAbilities().flying
                && !(p.distanceToSqr(ship) > 36.0)
                && step(p, ship, contact)) {
                if (ship.tickCount % 10 == 0) {
                    sync(player, ship, contact.local);
                }
            } else {
                if (p instanceof ServerPlayer playerx) {
                    WeakReference<SailingShip> ref = carriers.get(playerx);
                    if (ref != null && ref.get() == ship) {
                        carriers.remove(playerx);
                    }

                    sync(playerx, ship, null);
                }

                iterator.remove();
            }
        }
    }

    static boolean step(Player player, SailingShip ship, DeckWalking.Contact contact) {
        if ((contact.keys & 16) != 0) {
            return false;
        } else {
            double x = ((contact.keys & 4) != 0 ? 1 : 0) - ((contact.keys & 8) != 0 ? 1 : 0);
            double z = ((contact.keys & 1) != 0 ? 1 : 0) - ((contact.keys & 2) != 0 ? 1 : 0);
            Vec3 delta = new Vec3(x, 0.0, z)
                .normalize()
                .scale(player.isShiftKeyDown() ? 0.06 : 0.12)
                .yRot((float)Math.toRadians(ship.getYRot() - player.getYRot()));
            Vec3 local = contact.local.add(delta);
            HullCollision.Hull hull = ship.hull();
            if (!(Math.abs(local.x) > hull.halfWidth()) && !(Math.abs(local.z) > hull.halfLength())) {
                contact.local = local;
                Vec3 feet = ship.position().add(local.yRot((float)(-Math.toRadians(ship.getYRot()))));
                player.setPos(feet.x, ship.getBoundingBox().maxY, feet.z);
                player.setOnGround(true);
                player.fallDistance = 0.0F;
                player.setDeltaMovement(Vec3.ZERO);
                return true;
            } else {
                return false;
            }
        }
    }

    private static void sync(ServerPlayer player, SailingShip ship, Vec3 local) {
        FriendlyByteBuf buf = PacketByteBufs.create();
        buf.writeVarInt(ship.getId());
        buf.writeBoolean(local != null);
        if (local != null) {
            buf.writeDouble(local.x);
            buf.writeDouble(local.z);
        }

        ServerPlayNetworking.send(player, FabricShips.DECK, buf);
    }

    static final class Contact {
        Vec3 local;
        int keys;

        Contact(Vec3 local) {
            this.local = local;
        }
    }
}
