package com.yab1oko.yblkships.client;

// Adapted from Inkbound Trails, ink.Binding. Both the cloth and its hit
// area are evaluated in book coordinates, including the cut on the tip.
final class Binding {
    static int hem(int symbol){
        return switch(symbol){case 1,7,10,13 -> 1;case 3,8 -> 2;case 4,9 -> 3;case 5,11,12 -> 4;default -> 0;};
    }
    static float cut(int symbol,float u){
        float a=Math.min(1,Math.abs(u));
        return switch(symbol){
            case 1 -> .19f*a;
            case 2 -> .36f*Math.max(0,a-.5f);
            case 3 -> .18f*a*a;
            case 4 -> .10f*(1+u);
            default -> .20f*(1-a);
        };
    }
    static final int[] SLOTS={0,10,38,61,83,94,100};
    record Ribbon(int center,int half,int root,int tip,int drift,int dye,int symbol,int hem,boolean full,boolean hover,boolean selected){
        Ribbon(int center,int half,int root,int tip,int drift,int dye,int symbol,boolean full,boolean hover,boolean selected){
            this(center,half,root,tip,drift,dye,symbol,Binding.hem(symbol),full,hover,selected);
        }
        Ribbon(int center,int half,int root,int tip,int drift,int dye,boolean hover,boolean selected){
            this(center,half,root,tip,drift,dye,0,false,hover,selected);
        }
        boolean has(double x,double y){
            double t=(y-root)/(tip-root);
            if(t<0||t>1)return false;
            float u=(float)((x-center-t*drift)/half);
            // The pointer samples pixel centres along the cut.
            return Math.abs(u)<=1&&t<=1-cut(hem,u)+.5/Math.abs(tip-root);
        }
    }

    static int axis(int i) {
        return 15+410*SLOTS[i]/100;
    }
    private Binding() {}
}
