package com.yab1oko.yblkships.drakkar;

import com.yab1oko.yblkships.rowboat.RaiderSloop;
import com.yab1oko.yblkships.rowboat.YblkRowboat;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

public record SailOrder(int shipId, boolean jib) {
    public SailOrder(FriendlyByteBuf buf) {
        this(buf.readVarInt(), buf.readBoolean());
    }

    public void write(FriendlyByteBuf buf) {
        buf.writeVarInt(shipId).writeBoolean(jib);
    }

    public static int icon(Entity ship, boolean jib) {
        boolean open;
        if (ship instanceof Coaster c) open = jib ? c.jibOpen() : c.sailOpen();
        else if (ship instanceof Brig b) open = jib ? b.jibOpen() : b.sailOpen();
        else if (!jib && ship instanceof Drakkar d) open = d.raised();
        else if (ship instanceof YblkRowboat r && r.sloop() && !(r instanceof RaiderSloop))
            open = jib ? r.jibSet() : r.sailSet();
        else return -1;
        return open ? 16 : 2;
    }

    public void apply(Player pilot) {
        if (pilot == null || !pilot.isAlive() || pilot.isSpectator()) return;
        Entity ship = pilot.getRootVehicle();
        if (ship.getId() != shipId || ship.getControllingPassenger() != pilot || icon(ship, jib) < 0) return;
        toggle(ship, jib);
    }

    static void toggle(Entity ship, boolean jib) {
        if (ship instanceof Coaster c) {
            if (jib) c.toggleJib(); else c.toggleSail();
        } else if (ship instanceof Brig b) {
            if (jib) b.toggleJib(); else b.toggleSail();
        } else if (ship instanceof Drakkar d) d.toggleSail();
        else if (ship instanceof YblkRowboat r) r.toggleRig(jib);
    }
}
