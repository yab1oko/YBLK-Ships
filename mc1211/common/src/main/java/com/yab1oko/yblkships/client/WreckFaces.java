package com.yab1oko.yblkships.client;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.joml.Vector3f;

/**
 * Subtract only the area already covered by an opaque, coplanar board.
 * Shared edges are left alone. All UVs, normals and stains on the new edges
 * are interpolated from the original vertices. Runs once per hull bake.
 */
final class WreckFaces {
    private static final float EPS=.0005F;
    // Opposite faces at the keel in exported models are separated by up to
    // 0.00076 texels. Treat this subpixel gap as the same board.
    private static final float PLANE_EPS=.001F;
    private static final int STRIDE=9;
    private record Direction(int x,int y,int z) {}
    private record Patch(float[][] vertices,int axis,float sign,float left,float top,float right,float bottom) {}
    private final Map<Direction,List<Patch>> planes=new HashMap<>();

    private static float side(float[] a,float[] b,float[] p,int axis) {
        int u=(axis+1)%3,v=(axis+2)%3;
        return (b[u]-a[u])*(p[v]-a[v])-(b[v]-a[v])*(p[u]-a[u]);
    }

    private static float[] interpolate(float[] a,float[] b,float t) {
        float[] p=new float[STRIDE];
        for(int i=0;i<STRIDE;i++)p[i]=a[i]+t*(b[i]-a[i]);
        return p;
    }

    private static float area(List<float[]> points,int axis) {
        float sum=0;
        for(int i=2;i<points.size();i++)sum+=side(points.get(0),points.get(i-1),points.get(i),axis);
        return Math.abs(sum);
    }

    private static void subtract(List<float[]> face,Patch cover,List<List<float[]>> result) {
        var core=face;
        int original=result.size();
        for(int i=0;i<4;i++) {
            var a=cover.vertices[i];
            var b=cover.vertices[(i+1)%4];
            var inside=new ArrayList<float[]>(6);
            var outside=new ArrayList<float[]>(6);
            var prev=core.get(core.size()-1);
            float d=side(a,b,prev,cover.axis)*cover.sign;
            for(var point:core) {
                float e=side(a,b,point,cover.axis)*cover.sign;
                if((d<0)!=(e<0)) {
                    var cut=interpolate(prev,point,d/(d-e));
                    inside.add(cut);outside.add(cut);
                }
                (e>=0?inside:outside).add(point);
                prev=point;d=e;
            }
            if(area(inside,cover.axis)<EPS) {
                // No common interior. Undo intermediate splits.
                result.subList(original,result.size()).clear();
                result.add(face);
                return;
            }
            if(area(outside,cover.axis)>=EPS)result.add(outside);
            core=inside;
        }
    }

    void filter(WreckMesh.Packed data) {
        float[] source=data.data;
        int size=data.size;
        data.data=new float[Math.max(36,size)];
        data.size=0;
        for(int start=0;start<size;start+=4*STRIDE) {
            var p=new float[4][];
            for(int j=0;j<4;j++)p[j]=Arrays.copyOfRange(source,start+j*STRIDE,start+(j+1)*STRIDE);
            var n=new Vector3f(p[1]).sub(new Vector3f(p[0])).cross(new Vector3f(p[2]).sub(new Vector3f(p[0])));
            if(n.lengthSquared()<EPS*EPS) {
                // Some original triangles are encoded as a quad with a repeated vertex.
                if(new Vector3f(p[2]).sub(new Vector3f(p[0])).cross(new Vector3f(p[3]).sub(new Vector3f(p[0]))).lengthSquared()>EPS*EPS)
                    emit(data,p[0],p[1],p[2],p[3]);
                continue;
            }
            n.normalize();
            int axis=n.maxComponent(),u=(axis+1)%3,v=(axis+2)%3;
            float sign=Math.signum(n.get(axis));
            n.mul(sign);
            float offset=n.dot(p[0][0],p[0][1],p[0][2]);
            boolean convex=Math.abs(n.dot(p[3][0],p[3][1],p[3][2])-offset)<EPS;
            float l=p[0][u],r=l,t=p[0][v],b=t;
            for(int j=0;j<4;j++) {
                if(side(p[j],p[(j+1)%4],p[(j+2)%4],axis)*sign<-EPS)convex=false;
                l=Math.min(l,p[j][u]);r=Math.max(r,p[j][u]);
                t=Math.min(t,p[j][v]);b=Math.max(b,p[j][v]);
            }
            if(!convex){emit(data,p[0],p[1],p[2],p[3]);continue;}
            // Group by direction only. Two pieces of the same angled strake
            // can fall on opposite sides of a rounding boundary for the offset.
            var direction=new Direction(Math.round(n.x*1000),Math.round(n.y*1000),Math.round(n.z*1000));
            var others=planes.computeIfAbsent(direction,k->new ArrayList<>());
            List<List<float[]>> pieces=List.of(Arrays.asList(p));
            covers: for(var existing:others){
                if(existing.right<=l+EPS||existing.left>=r-EPS||existing.bottom<=t+EPS||existing.top>=b-EPS)continue;
                for(var corner:existing.vertices) {
                    if(Math.abs(n.dot(corner[0],corner[1],corner[2])-offset)>PLANE_EPS)continue covers;
                }
                var next=new ArrayList<List<float[]>>();
                for(var piece:pieces)subtract(piece,existing,next);
                pieces=next;
                if(pieces.isEmpty())break;
            }
            if(pieces.isEmpty())continue;
            others.add(new Patch(p,axis,sign,l,t,r,b));
            for(var face:pieces) {
                if(face.size()==4)emit(data,face.get(0),face.get(1),face.get(2),face.get(3));
                else for(int i=2;i<face.size();i++) {
                    if(Math.abs(side(face.get(0),face.get(i-1),face.get(i),axis))>=EPS)
                        emit(data,face.get(0),face.get(i-1),face.get(i),face.get(i));
                }
            }
        }
    }

    private static void emit(WreckMesh.Packed out,float[]... corners) {
        for(var p:corners)out.vertex(p[0],p[1],p[2],p[3],p[4],p[5],p[6],p[7],p[8]);
    }
}
