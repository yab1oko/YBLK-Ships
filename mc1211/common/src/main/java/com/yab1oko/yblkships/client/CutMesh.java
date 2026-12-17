package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.client.DrakkarRenderer.Batch;
import com.yab1oko.yblkships.client.DrakkarRenderer.Mesh;
import com.yab1oko.yblkships.drakkar.*;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.WeakHashMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.phys.AABB;

/** Per-vessel, cached subtraction from structural quads. Never alter the
 * renderer model, which is also used by every undamaged vessel of that type. */
final class CutMesh {
    private static final WeakHashMap<WoodenShip, CutMesh> CACHE=new WeakHashMap<>();
    private final List<TimberCuts.Opening> cuts;
    private final List<Box> volumes=new ArrayList<>();
    private final IdentityHashMap<Batch,Result> meshes=new IdentityHashMap<>();
    private record Result(Batch batch,float[] rim) {}

    private record Box(float[] bounds,TimberCuts.Opening cut) {
        Box(AABB b,float scale,float lift,TimberCuts.Opening cut) {
            this(new float[]{(float)b.minX*scale,(float)b.maxX*scale,
                ((float)b.minY-lift)*scale,((float)b.maxY-lift)*scale,
                (float)b.minZ*scale,(float)b.maxZ*scale},cut);
        }
        boolean near(float[] v,int q,float expand) {
            for(int i=0;i<3;i++) {
                float a=v[q+i],b=v[q+i+5],c=v[q+i+10],d=v[q+i+15];
                if(Math.max(Math.max(a,b),Math.max(c,d)) < bounds[i*2]-expand ||
                   Math.min(Math.min(a,b),Math.min(c,d)) > bounds[i*2+1]+expand)return false;
            }
            return true;
        }
    }

    private CutMesh(WoodenShip ship,List<TimberCuts.Opening> holes) {
        cuts=holes;
        float scale=ship instanceof Drakkar ? 16F/1.5F : 16F;
        float lift=ship instanceof Coaster ? 1.05F : ship instanceof Drakkar ? .32F : ship instanceof FishingLaunch ? .54F : 0F;
        for(var cut:cuts)for(var box:cut.boxes())volumes.add(new Box(box,scale,lift,cut));
    }

    static Batch apply(WoodenShip ship,Batch batch,PoseStack pose,MultiBufferSource buffers,int light) {
        var cuts=TimberCuts.of(ship);
        if(cuts.isEmpty()) {
            if(!CACHE.isEmpty())CACHE.remove(ship);
            return batch;
        }
        if(ship instanceof FishingLaunch && batch.mesh().part().equals("net"))return batch;
        if(batch.furled()!=null || !switch(batch.mesh().part()) {
            case "fixed","lining","outer_hull","cabin_lining","cabin_window","window_frame",
                 "clear_pane","door","cabin_floor","cabin_trim","paintable_hull","floor","hull",
                 "hold","net","launch_deck","fairing","station_well","stern_trim" -> true;
            default -> false;
        })return batch;
        var model=CACHE.get(ship);
        if(model==null || model.cuts!=cuts) {
            model=new CutMesh(ship,cuts);
            CACHE.put(ship,model);
        }
        var result=model.meshes.computeIfAbsent(batch,model::build);
        float[] rim=result.rim;
        if(rim.length>0) {
            var out=buffers.getBuffer(RenderType.entityCutoutNoCull(ShipWood.planks(ship.wood())));
            for(int i=0;i<rim.length;i+=9) {
                ShipVertices.emitColor(out,pose.last(),rim[i],rim[i+1],rim[i+2],rim[i+3],rim[i+4],
                    rim[i+5],rim[i+6],rim[i+7],rim[i+8],rim[i+8]*.88F,rim[i+8]*.78F,light);
            }
        }
        return result.batch;
    }

    private record V(float x,float y,float z,float u,float v) {
        float at(int axis) {return axis==0?x:axis==1?y:z;}
        V lerp(V p,float t) {
            return new V(x+(p.x-x)*t,y+(p.y-y)*t,z+(p.z-z)*t,u+(p.u-u)*t,v+(p.v-v)*t);
        }
    }

    // Split a convex polygon into the outside pieces and the remaining core.
    // The core is either discarded (aperture), or used once for the burned lip.
    private static List<V> split(List<V> core, Box box, float pad,List<List<V>> outside) {
        for(int edge=0;edge<6;edge++) {
            int axis=edge>>1, sign=(edge&1)==0?1:-1;
            float plane=box.bounds[edge]-(axis==box.cut.axis()?0:sign*pad);
            boolean out=false,in=false;
            for(var p:core) {
                float delta=(p.at(axis)-plane)*sign;
                if(delta<0)out=true;
                if(delta>0)in=true;
            }
            if(!out)continue;
            if(!in) {
                outside.add(core);
                return List.of();
            }
            var inside=new ArrayList<V>(6);
            var piece=new ArrayList<V>(6);
            var a=core.get(core.size()-1);
            float da=(a.at(axis)-plane)*sign;
            for(var b:core) {
                float db=(b.at(axis)-plane)*sign;
                if(da*db<0) {
                    var p=a.lerp(b,da/(da-db));
                    inside.add(p);
                    piece.add(p);
                }
                if(db>=0)inside.add(b);
                if(db<=0)piece.add(b);
                a=b;da=db;
            }
            if(piece.size()>=3)outside.add(piece);
            if(inside.size()<3)return List.of();
            core=inside;
        }
        return core;
    }

    private static void write(FloatArrayList vertices,V p) {
        vertices.add(p.x);vertices.add(p.y);vertices.add(p.z);vertices.add(p.u);vertices.add(p.v);
    }

    private static void emit(FloatArrayList vertices,FloatArrayList normals,List<V> poly,float[] n,int offset) {
        for(int j=1;j<poly.size()-1;j+=2) {
            write(vertices,poly.get(0));
            write(vertices,poly.get(j));
            write(vertices,poly.get(j+1));
            write(vertices,poly.get(Math.min(j+2,poly.size()-1)));
            normals.addElements(normals.size(),n,offset,3);
        }
    }

    // Burned pixels replace the original face at the cut. No extra plane,
    // polygon offset, or second copy behind it (also visible from below).
    private static void trim(FloatArrayList rim,List<V> poly,float[] n,int offset,float shade) {
        float nx=n[offset],ny=n[offset+1],nz=n[offset+2];
        for(int j=1;j<poly.size()-1;j+=2) {
            for(int k=0;k<4;k++) {
                var p=poly.get(k==0?0:Math.min(j+k-1,poly.size()-1));
                rim.add(p.x);rim.add(p.y);rim.add(p.z);
                rim.add((Math.abs(nx)>.6F?p.z:p.x)/16F);
                rim.add((Math.abs(ny)>.6F?p.z:p.y)/16F);
                rim.add(nx);rim.add(ny);rim.add(nz);
                rim.add(shade);
            }
        }
    }

    // Split each exposed edge where the neighbouring board changes length.
    // Only extrude from the visible skin, toward the inner cabin lining.
    private void thickness(FloatArrayList rim,List<V> poly,int axis,int layer) {
        V a=poly.get(poly.size()-1);
        for(V b:poly) {
            int u=(axis+1)%3,v=(axis+2)%3;
            if(Math.abs(b.at(u)-a.at(u))<.001F){int tmp=u;u=v;v=tmp;}
            float length=b.at(u)-a.at(u);
            if(Math.abs(length)>.005F && Math.abs(b.at(v)-a.at(v))<.001F) {
                var stops=new FloatArrayList();
                stops.add(0);stops.add(1);
                for(var box:volumes) {
                    if(box.cut.axis()!=axis || box.cut.layer()!=layer)continue;
                    for(int i=0;i<2;i++) {
                        float t=(box.bounds[2*u+i]-a.at(u))/length;
                        if(t>0 && t<1)stops.add(t);
                    }
                }
                stops.sort((it.unimi.dsi.fastutil.floats.FloatComparator)null);
                for(int j=1;j<stops.size();j++) {
                    float lo=stops.getFloat(j-1),hi=stops.getFloat(j);
                    if((hi-lo)*Math.abs(length)<.001F)continue;
                    V mid=a.lerp(b,(lo+hi)*.5F);
                    boolean plus=removed(mid,v,.01F,axis,layer);
                    if(plus==removed(mid,v,-.01F,axis,layer))continue;
                    float sign=plus?1:-1;
                    float depth=axis==1?-2F:axis==0?-Math.signum(a.x)*1.84F:(a.z< -120?1.84F:-1.84F);
                    for(int i=0;i<4;i++) {
                        V p=a.lerp(b,i==0 || i==3?lo:hi);
                        float recess=i>=2?depth:0;
                        rim.add(p.x+(axis==0?recess:0));rim.add(p.y+(axis==1?recess:0));rim.add(p.z+(axis==2?recess:0));
                        rim.add(p.at(u)/16);rim.add((4+Math.abs(recess))/16);
                        rim.add(v==0?sign:0);rim.add(v==1?sign:0);rim.add(v==2?sign:0);
                        rim.add(i>=2?.33F:.20F);
                    }
                }
            }
            a=b;
        }
    }

    private boolean removed(V p,int cross,float step,int axis,int layer) {
        boxes: for(var box:volumes) {
            if(box.cut.axis()!=axis || box.cut.layer()!=layer)continue;
            for(int i=0;i<3;i++) {
                float value=p.at(i)+(i==cross?step:0);
                if(value<box.bounds[2*i] || value>=box.bounds[2*i+1])continue boxes;
            }
            return true;
        }
        return false;
    }

    private Result build(Batch source) {
        Mesh m=source.mesh();
        int layer=TimberCuts.layer(m.part(),m.texture());
        float[] v=m.vertices(),n=source.normals();
        var vertices=new FloatArrayList(v.length);
        var normals=new FloatArrayList(n.length);
        var rim=new FloatArrayList();
        var pattern=m.pattern();
        int[] index=pattern==null ? null : new int[v.length/20+1];
        for(int i=0;i<v.length;i+=20) {
            int normal=i/20*3;
            if(index!=null)index[i/20]=vertices.size()/20;
            List<List<V>> faces=null;
            for(Box box:volumes) {
                if(!box.near(v,i,3) || !box.cut.matches(layer,n[normal],n[normal+1],n[normal+2]))continue;
                if(faces==null) {
                    var quad=new ArrayList<V>(4);
                    for(int j=i;j<i+20;j+=5)quad.add(new V(v[j],v[j+1],v[j+2],v[j+3],v[j+4]));
                    faces=List.of(quad);
                }
                var remainder=new ArrayList<List<V>>();
                for(var face:faces)split(face,box,0,remainder);
                faces=remainder;
                if(faces.isEmpty())break;
            }
            if(faces==null) {
                vertices.addElements(vertices.size(),v,i,20);
                normals.addElements(normals.size(),n,normal,3);
                continue;
            }
            if(layer!=TimberCuts.GRATE && layer!=TimberCuts.GLASS) {
                int axis=Math.abs(n[normal+1])>.98F?1:Math.abs(n[normal])>.98F?0:2;
                if(axis==1 && layer==TimberCuts.DECK || axis==0 && m.part().equals("window_frame")
                        || axis==2 && layer==TimberCuts.DOOR) {
                    for(var face:faces)thickness(rim,face,axis,layer);
                }
                // Subtract the union of each course before the next, so two
                // neighbouring shots share one continuous charcoal outline.
                for(int band=1;band<=3 && !faces.isEmpty();band++) {
                    for(Box box:volumes) {
                        if(!box.near(v,i,band) || !box.cut.matches(layer,n[normal],n[normal+1],n[normal+2]))continue;
                        var rest=new ArrayList<List<V>>();
                        float shade=band==1?.18F:band==2?.39F:.70F;
                        for(var face:faces)trim(rim,split(face,box,band,rest),n,normal,shade);
                        faces=rest;
                    }
                }
            }
            for(var face:faces)emit(vertices,normals,face,n,normal);
        }
        if(index!=null) {
            index[index.length-1]=vertices.size()/20;
            var slots=new IntArrayList();
            for(int face:pattern.faces()) {
                int q=Math.abs(face)-1;
                if(q<0 || q+1>=index.length)continue;
                for(int i=index[q];i<index[q+1];i++)slots.add((i+1)*Integer.signum(face));
            }
            pattern=new HullPattern.Layout(pattern.name(),pattern.width(),pattern.height(),pattern.left(),pattern.top(),slots.toIntArray());
        }
        Mesh clipped=new Mesh(m.stage(),m.buildStep(),m.part(),m.pivot(),m.texture(),vertices.toFloatArray(),pattern,m.bakedGrain());
        var paint=source.pattern()==null?null:new HullPattern(source.pattern().layer(),pattern);
        return new Result(new Batch(clipped,source.texture(),normals.toFloatArray(),null,paint),rim.toFloatArray());
    }
}
