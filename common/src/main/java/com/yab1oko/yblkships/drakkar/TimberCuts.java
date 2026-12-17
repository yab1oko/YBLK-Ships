package com.yab1oko.yblkships.drakkar;

import java.util.ArrayList;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Dry structural damage in ship coordinates. The renderer and both ray tests
 * subtract the same stepped volumes, including the inner face of a wall. */
public final class TimberCuts {
    private TimberCuts() {}
    private static final String KEY = "Openings";
    private static final int LIMIT = 16;

    // Keep the grate, planking, glass and moving door independent even
    // where two faces of the model are less than one texel apart.
    public static final int PANEL=0, DECK=1, GRATE=2, WINDOW=3, GLASS=4, DOOR=5, HOLD=6;

    public static int layer(String part,String texture) {
        return switch(part) {
            case "net" -> GRATE;
            case "hold" -> HOLD;
            case "clear_pane" -> GLASS;
            case "door" -> DOOR;
            case "lining","window_frame","cabin_lining","cabin_window" -> WINDOW;
            case "floor","cabin_floor" -> DECK;
            default -> texture.endsWith("/deck.png") ? DECK : PANEL;
        };
    }

    public record Opening(Vec3 centre, int axis, int layer, List<AABB> boxes) {
        public boolean matches(int material,double nx,double ny,double nz) {
            double along=axis==1 ? ny : axis==0 ? nx : nz;
            if(along*along<.46*(nx*nx+ny*ny+nz*nz))return false;
            if(material==layer)return true;
            // Lower cabin sides have a separate outer and inner skin.
            return axis!=1 && layer==PANEL && material==WINDOW;
        }
        public boolean contains(Vec3 point) {
            for (AABB box : boxes) if (box.contains(point)) return true;
            return false;
        }
    }

    private record Entry(CompoundTag state, List<Opening> openings) {}
    private static final ThreadLocal<WeakHashMap<WoodenShip,Entry>> CACHE =
        ThreadLocal.withInitial(WeakHashMap::new);

    public static List<Opening> of(Entity ship) {
        if (!(ship instanceof WoodenShip s)) return List.of();
        CompoundTag state=s.hullScars();
        if (!state.contains(KEY,Tag.TAG_LIST)) return List.of();
        var cache=CACHE.get();
        Entry previous=cache.get(s);
        if (previous!=null && previous.state==state) return previous.openings;
        var entries=state.getList(KEY,Tag.TAG_COMPOUND);
        var cuts=new ArrayList<Opening>();
        for(int i=0;i<Math.min(entries.size(),LIMIT);i++) {
            var h=entries.getCompound(i);
            Vec3 centre=new Vec3(h.getInt("X")/16.,h.getInt("Y")/16.,h.getInt("Z")/16.);
            if (centre.lengthSqr()>400) continue;
            int axis=Mth.clamp(h.getInt("Axis"),0,2);
            int layer=h.contains("Skin") ? h.getInt("Skin") : HullSight.skin(s,centre,axis);
            cuts.add(shape(s,centre,axis,layer));
        }
        var result=List.copyOf(cuts);
        if (previous!=null && previous.openings.equals(result)) result=previous.openings;
        cache.put(s,new Entry(state,result));
        return result;
    }

    private static Opening shape(WoodenShip ship, Vec3 p, int axis,int layer) {
        var boxes=new ArrayList<AABB>();
        // Broken board ends run along the grain. Use a smaller chip for glass
        // and for the narrow piers between the cabin windows.
        int[] edges=axis==1 ? new int[]{-5,-4,-2,-1,2,4,5} : new int[]{-5,-3,-2,1,3,4,5};
        int[] left=axis==1 ? new int[]{3,7,5,8,4,2} : new int[]{2,4,3,5,3,1};
        int[] right=axis==1 ? new int[]{2,4,8,5,7,3} : new int[]{1,3,5,4,2,2};
        double x=p.x,y=p.y,z=p.z;
        boolean flip=(((int)Math.round(16*(x+z)))&1)!=0;
        for(int i=0;i<left.length;i++) {
            double a=(flip?right:left)[i]/16., b=(flip?left:right)[i]/16.;
            double c=edges[i]/16., d=edges[i+1]/16.;
            if(layer==WINDOW && axis==0 && ship instanceof Brig && z>=-8.1 && z<=-7.35) {
                // Leave the two narrow jambs on the central pier intact.
                a=Math.min(a,Math.max(1/16.,z+8.0625));
                b=Math.min(b,Math.max(1/16.,-7.375-z));
            }
            if(axis==1) {
                boxes.add(new AABB(x+c,y-.17,z-a,x+d,y+.17,z+b));
            } else if(axis==0) {
                double inside=ship instanceof Brig && Math.abs(x)>2.38 ? 1.94 : Math.abs(x)-.21;
                double outside=Math.abs(x)+.21;
                boxes.add(new AABB(x<0?-outside:inside,y+c,z-a,x<0?-inside:outside,y+d,z+b));
            } else {
                boxes.add(new AABB(x-a,y+c,z-.21,x+b,y+d,z+.21));
            }
        }
        return new Opening(p,axis,layer,List.copyOf(boxes));
    }

    public static boolean passes(List<Opening> cuts,Vec3 local,Vec3 normal,int material) {
        for(var cut:cuts)if(cut.matches(material,normal.x,normal.y,normal.z) && cut.contains(local))return true;
        return false;
    }

    public static boolean unsupported(Entity ship,Vec3 local,double floor) {
        for(var cut:of(ship)) {
            if(cut.axis!=1)continue;
            Vec3 p=new Vec3(local.x,floor,local.z);
            if(cut.contains(p.add(.19,0,0)) && cut.contains(p.add(-.19,0,0))
                    && cut.contains(p.add(0,0,.19)) && cut.contains(p.add(0,0,-.19)))return true;
        }
        return false;
    }

    static boolean strike(WoodenShip ship,Vec3 p,Vec3 normal) {
        boolean roofOrDeck=Math.abs(normal.y)>.68 && p.y>.45;
        boolean cabin=ship instanceof Brig && p.z< -5.95 && p.y>1.86
                || ship instanceof Coaster && p.z< -2.72 && p.y>2.54;
        if(!roofOrDeck && !cabin)return false;
        int axis=roofOrDeck?1:Math.abs(normal.x)>Math.abs(normal.z)?0:2;
        int layer=HullSight.skin(ship,p,axis);
        if(passes(of(ship),p,normal,layer))return true;
        var state=ship.hullScars().copy();
        ListTag cuts=state.getList(KEY,Tag.TAG_COMPOUND);
        if(cuts.size()>=LIMIT)return true;
        var mark=new CompoundTag();
        mark.putInt("X",(int)Math.round(p.x*16));
        mark.putInt("Y",(int)Math.round(p.y*16));
        mark.putInt("Z",(int)Math.round(p.z*16));
        mark.putInt("Axis",axis);
        mark.putInt("Skin",layer);
        cuts.add(mark);
        state.put(KEY,cuts);
        state.remove("Dry");
        ship.hullScars(state);
        return true;
    }

    static void repair(WoodenShip ship,int index) {
        var state=ship.hullScars().copy();
        var list=state.getList(KEY,Tag.TAG_COMPOUND);
        list.remove(index);
        if(list.isEmpty())state.remove(KEY);
        // Keep the dry curing clock even if only upper planking was repaired.
        state.putBoolean("Mended",true);
        ship.hullScars(state);
    }
}
