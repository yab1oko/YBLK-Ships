package com.yab1oko.yblkships.drakkar;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;

public record ChartCourse(int table, BlockPos destination, Action action, int slot, String name, int revision) {
    public enum Action { PLOT, SAVE, DELETE, SELECT, RENAME, RIG, PAINT, SET_SAIL }
    public ChartCourse(int table, BlockPos destination) {
        this(table, destination, Action.PLOT, -1, "", 0);
    }

    public static net.minecraft.nbt.ListTag points(WoodenShip ship) {
        return ship.route().getList("Points", 10);
    }

    public static int active(WoodenShip ship) { return ship.route().getInt("Active") - 1; }
    public static final int ROLE = 181;

    public ChartCourse(FriendlyByteBuf in) {
        this(in.readVarInt(), in.readBoolean() ? new BlockPos(in.readInt(), 0, in.readInt()) : null, in.readEnum(Action.class), in.readVarInt(), in.readUtf(256), in.readVarInt());
    }

    public void write(FriendlyByteBuf out) {
        out.writeVarInt(table);
        out.writeBoolean(destination != null);
        if (destination != null) out.writeInt(destination.getX()).writeInt(destination.getZ());
        out.writeEnum(action);
        out.writeVarInt(slot);
        out.writeUtf(name, action==Action.PAINT?256:16);
        out.writeVarInt(revision);
    }

    public static boolean accessible(Player player, CabinEntrance desk) {
        return player.isAlive() && !player.isSpectator() && desk.isAlive() && desk.level() == player.level()
            && desk.role() == ROLE && player.distanceToSqr(desk) <= 25
            && desk.hull() instanceof WoodenShip ship && ship.isAlive()
            && (ship instanceof Brig || ship instanceof Coaster || ship instanceof Drakkar d && d.ready());
    }

    public boolean apply(Player player) {
        if (action == Action.RIG && player != null) return Rigging.use(player, player.level().getEntity(table), slot);
        if (player == null || player.level().isClientSide
            || !(player.level().getEntity(table) instanceof CabinEntrance desk)
            || !accessible(player, desk) || !player.mayBuild() || !player.hasLineOfSight(desk)) return false;
        if (destination != null && (!player.level().getWorldBorder().isWithinBounds(destination)
            || Math.abs((long)destination.getX()) >= 30000000 || Math.abs((long)destination.getZ()) >= 30000000)) return false;
        WoodenShip ship = (WoodenShip)desk.hull();
        if (ship instanceof Drakkar && action != Action.PAINT && !(action==Action.SET_SAIL && slot<=1)) return false;
        var data = ship.route().copy();
        if (action != Action.PLOT && revision != data.getInt("Revision")) return false;
        var list = data.getList("Points", 10);
        int active = active(ship);
        String label = net.minecraft.SharedConstants.filterText(name).strip();
        switch (action) {
            case SET_SAIL -> {
                // Absolute setting avoids a second click reversing the first under latency.
                if (slot < 0 || slot > 3 || ship instanceof Brig b && b.raider()) return false;
                boolean jib = (slot & 2)!=0;
                if ((SailOrder.icon(ship,jib)==16) == ((slot&1)!=0)) return false;
                SailOrder.toggle(ship,jib);
                if ((slot&1)!=0) Voyage.award(player,"under_sail");
                return true;
            }
            case PAINT -> {
                if (!(player.containerMenu instanceof SailMenu menu) || menu.desk!=desk
                    || !SailDesign.paint(player, ship, slot, name, data)) return false;
            }
            case PLOT -> {
                ship.setDestination(destination);
                active = -1;
            }
            case RENAME -> {
                if (label.isEmpty() || label.length() > 16) return false;
                ship.setCustomName(net.minecraft.network.chat.Component.literal(label));
            }
            case SAVE -> {
                if (slot < 0 || slot > list.size() || slot >= 24 || destination == null) return false;
                var entry = new net.minecraft.nbt.CompoundTag();
                entry.putString("Name", label);
                entry.putLong("Pos", destination.asLong());
                if (slot == list.size()) list.add(entry);
                else list.set(slot, entry);
                active = slot;
                ship.setDestination(destination);
            }
            case SELECT, DELETE -> {
                if (slot < 0 || slot >= list.size()) return false;
                if (action == Action.SELECT) {
                    BlockPos pos = BlockPos.of(list.getCompound(slot).getLong("Pos"));
                    if (!ship.level().getWorldBorder().isWithinBounds(pos)) return false;
                    active = slot;
                    ship.setDestination(pos);
                } else {
                    list.remove(slot);
                    if (active == slot) {
                        active = -1;
                        ship.setDestination(null);
                    } else if (active > slot) active--;
                }
            }
            default -> { return false; }
        }
        data.put("Points", list);
        data.putInt("Active", active + 1);
        data.putInt("Revision", data.getInt("Revision") + 1);
        ship.setRoute(data);
        if (action == Action.PAINT && (slot & ~0x30ff) != 0) Voyage.award(player, "colours");
        return true;
    }

    public static int bearing(double dx, double dz) {
        return Math.floorMod((int)Math.round(Math.toDegrees(Math.atan2(dx, -dz))), 360);
    }
}
