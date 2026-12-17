package com.yab1oko.yblkships.drakkar;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;

public record SailDesign(int base, int ink, int motif, String banner) {
    public static final int COUNT = 32;
    public SailDesign(int base, int ink, int motif) { this(base,ink,motif,""); }

    // Preserve the original four motif bits and two group bits in older commands.
    public int command(int group) { return (code()&4095) | group<<12 | (motif>>>4)<<14; }

    private static boolean registered(WoodenShip ship,String banner) {
        var key=net.minecraft.resources.ResourceLocation.tryParse(banner);
        return key!=null && key.toString().equals(banner)
            && ship.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.BANNER_PATTERN).containsKey(key);
    }

    public int code() { return base | ink << 4 | motif << 8; }

    public static final int ALL=0, LOWER=1, UPPER=2, JIB=3;
    private static final String[] KEYS={"Canvas","LowerCanvas","UpperCanvas","JibCanvas"};

    public static SailDesign read(WoodenShip ship) { return read(ship, LOWER); }

    public static SailDesign read(WoodenShip ship, int group) {
        var route=ship.route();
        if (group==ALL) group=LOWER;
        if (route.contains(KEYS[group])) {
            int code=route.getInt(KEYS[group]);
            return new SailDesign(code&15, (code>>4)&15, code>>>8,route.getString(KEYS[group]+"Pattern"));
        }
        int base = ship instanceof Drakkar d ? d.cloth().getId() : ship instanceof Brig b ? b.sail().getId() : ((Coaster) ship).sail().getId();
        int flags = route.getInt("Canvas");
        return new SailDesign(base, flags == 0 ? (base == 14 ? 0 : 14) : flags & 15, flags >>> 4,route.getString("CanvasPattern"));
    }

    public boolean applied(WoodenShip ship,int group) {
        if (group!=ALL) return matches(read(ship,group));
        return matches(read(ship,LOWER)) && matches(read(ship,UPPER)) && matches(read(ship,JIB));
    }

    public boolean matches(SailDesign other) {
        return base == other.base && motif == other.motif && banner.equals(other.banner) && (motif == 0 || ink == other.ink);
    }

    static boolean paint(Player player, WoodenShip ship, int code, String banner, CompoundTag data) {
        int group = code >>> 12 & 3;
        if (ship instanceof Drakkar && group!=ALL) return false;
        code = (code&4095) | (code>>>14)<<12;
        if (code>>>8 > COUNT || (code>>>8 == COUNT ? !registered(ship,banner) : !banner.isEmpty()) || ship instanceof Brig b && b.raider()) return false;
        var style = new SailDesign(code & 15, code >> 4 & 15, code >> 8,banner);
        if (!(player.containerMenu instanceof SailMenu menu) || !menu.ready(style) || style.applied(ship,group)) return false;
        if (!player.getAbilities().instabuild) menu.consume(style);
        if (group == ALL) {
            var dye = DyeColor.byId(style.base);
            if (ship instanceof Brig b) b.setSail(dye);
            else if (ship instanceof Drakkar d) d.setSail(dye);
            else ((Coaster)ship).setSail(dye);
            data.putInt("Canvas", code >> 4);
            for (int i=LOWER;i<=JIB;i++) {
                data.remove(KEYS[i]);
                data.remove(KEYS[i]+"Pattern");
            }
        } else data.putInt(KEYS[group],code);
        if (banner.isEmpty()) data.remove(KEYS[group]+"Pattern");
        else data.putString(KEYS[group]+"Pattern",banner);
        return true;
    }
}
