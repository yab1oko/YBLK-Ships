package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.yab1oko.yblkships.drakkar.Coaster;
import com.yab1oko.yblkships.drakkar.Drakkar;
import com.yab1oko.yblkships.drakkar.HullLeaks;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import com.yab1oko.yblkships.util.VanillaWood;
import java.util.EnumMap;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

/** Project the mask on the actual curved side planks. The transparent gutter
 * around the sprite prevents repeats on long quads. */
final class BreachMarks {
    // Each character is a sixteenth of a block. Splits run along the grain.
    // The broken ends at the lower edge catch light from above.
    private static final String[] SPLIT = {
        "             a    a",
        "          a ab   ba    a",
        "      aa  b bac ab   ab",
        "   aabbbbaccbcbacbbbaabaaa",
        "       abbcccddcccbbba     ba",
        " aabbbbcccdcddddddcccccbbba",
        "       abdhgcdeeedddchbaa",
        "    aabbccdfdeeeeeeddhggba",
        "bbccchhhdddeeeeeeeeddcccbbbbbaaa",
        "    abbhgcddeeeeeeeeeddcba",
        "     abchfddeeeeeeeeddfhggbbbaa",
        "  abccccdddeeeeeeeedddccb",
        "     abgcdddeeeeeedddcccbba",
        " aabbccdhccdddeddchhbbba",
        "     aabbggchhddccggcccbbbba",
        "  aabbabaccbbcchgbbbba",
        "       aa bbaabcbbab bba",
        "         ba   ab   a   a",
        "         a     a",
        ""
    };
    private static final String[] REPAIR = {
        "   llllllllllllllll",
        "   lppppppppooppool",
        "   lommooonooommool",
        "   loqnoonnnnooqnol",
        "   lnnnnnmmmnnnnnml",
        "  lllllllllllllllllll",
        "  lppooppopppppoooppl",
        "  lnoonmmnnnnoooonool",
        "  loqoonnoooooonnoqol",
        "  lnnnnnoooonnnnnmmml",
        "  lllllllllllllllllll",
        "    lopppppooopppppl",
        "    loooonnoooonnool",
        "    loqnooommnoonqnl",
        "    lnnnmmnnnnnnnnml",
        "    llllllllllllllll"
    };
    // Keep the coal, nail heads and water distinct from the wood. Blend the
    // broken fibres with the same base grain as the hull's crack overlay.
    private static int mix(int a, int b, int percent) {
        int result = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = a >> shift & 255, to = b >> shift & 255;
            result |= ((from * (100 - percent) + to * percent) / 100) << shift;
        }
        return result;
    }

    private static int[] palette(VanillaWood wood, boolean cured) {
        int base = ShipWood.grain(wood.getSerializedName());
        int plank = mix(base, 0xfff2d8, cured ? 4 : 15);
        return new int[] {
            mix(base, 0x291e1c, 21), mix(base, 0x21181a, 51), mix(base, 0x21191e, 78),
            0x20191e, 0x0d0e16, mix(base, 0xfff2d0, 60), mix(base, 0xffe6bc, 37),
            mix(base, 0x91472a, 30), 0x24526a, 0x408fb4, 0x96edff,
            mix(base, 0x170f14, cured ? 34 : 62), mix(plank, 0x201819, 28),
            mix(plank, 0x201819, 13), plank, mix(plank, 0xfff7de, 19), 0x454047
        };
    }

    private static final String[][] SEEP = {
        {"  iiiii  ", "ijjjiiiii", " jkkjjii ", "   ji  i ", "   j     ", "         "},
        {"   iiii  ", " iijjjiii", "ijjjkkji ", "   iijj  ", "   i  j  ", "      i  "},
        {"   iii   ", " iijjjii ", " ijkjjii ", "  ji  j  ", "  i   i  ", "  i      "}
    };
    private static final EnumMap<VanillaWood, ResourceLocation[]> MASKS = new EnumMap<>(VanillaWood.class);

    private static void paint(com.mojang.blaze3d.platform.NativeImage image, int[] colors, String[] rows, int x, int y) {
        for (int j = 0; j < rows.length; j++) {
            for (int i = 0; i < rows[j].length(); i++) {
                char key = rows[j].charAt(i);
                if (key == ' ') continue;
                int rgb = colors[key - 'a'];
                int abgr = 0xff000000 | (rgb >> 16) | ((rgb & 255) << 16) | (rgb & 0xff00);
                image.setPixelRGBA(x + i, y + j, abgr);
                if (key == 'q') image.setPixelRGBA(x + i, y + j - 1, 0xffa4bbbf);
            }
        }
    }

    // Extend the fracture along the grain in whole texels. Overlapping
    // silhouettes keep the charred centre continuous as the edges break away.
    private static void fracture(com.mojang.blaze3d.platform.NativeImage image, int[] colors, int size) {
        if (size > 1) {
            int n = (size-1)*5;
            paint(image, colors, SPLIT, 240-n, 118-(size-1));
            paint(image, colors, SPLIT, 240+n, 118+(size-1));
            for (int j=-3;j<=3;j++) {
                int half=n+3-Math.abs(j)/2;
                image.fillRect(256-half,128+j,2*half,1,0xff160e0d);
            }
        } else paint(image, colors, SPLIT, 240, 118);
    }

    private static void boards(com.mojang.blaze3d.platform.NativeImage image, int[] colors, int size, int fitted) {
        if (size==1) {
            paint(image, colors, REPAIR, 245, 120);
            return;
        }
        // Build from the upper edge down so the water stays visible until sealed.
        int height = size==2 ? 8 : 6;
        for(int i=0;i<fitted;i++) {
            int width = 12 + size*6 - (i==1?0:2);
            int y = 128 - size*height/2 + i*height;
            int x = 256 - width/2 + (i%2);
            for (int row=0; row<=height; row++) {
                StringBuilder plank=new StringBuilder(width);
                for (int k=0;k<width;k++) {
                    int grain=(k/3+row*7+i*19+k/7)%11;
                    char key=grain<2?'o':grain<4?'n':'p';
                    if (row==height-1) key='m';
                    if (row==1) key='p';
                    if (k==0 || k==width-1 || row==0 || row==height) key='l';
                    if (row==height/2 && (k==3 || k==width-4)) key='q';
                    plank.append(key);
                }
                paint(image,colors,new String[]{plank.toString()},x,y+row);
            }
        }
    }

    private static ResourceLocation mask(VanillaWood wood, int type, int size, int fitted) {
        // Each size has four animation states per unsealed course, plus two cured states.
        int key = (size-1)*(size*2+2) + (type>=4 ? size*4+type-4 : fitted*4+type);
        var masks = MASKS.computeIfAbsent(wood, material -> new ResourceLocation[30]);
        if (masks[key] != null) return masks[key];
        var pixels = new com.mojang.blaze3d.platform.NativeImage(512, 256, true);
        pixels.fillRect(0, 0, 512, 256, 0);
        var colors = palette(wood, type == 5);
        if (type < 5) fracture(pixels,colors,size);
        if (type > 0 && type < 4) {
            int jets=size-fitted;
            for (int i=0;i<jets;i++) {
                int x=252+4*(2*i-jets+1);
                int y=128+Math.max(0,2*fitted-1);
                paint(pixels,colors,SEEP[(type-1+i)%SEEP.length],x,y);
            }
        }
        if (fitted>0) boards(pixels,colors,size,fitted);
        var texture = new net.minecraft.client.renderer.texture.DynamicTexture(pixels);
        return masks[key] = net.minecraft.client.Minecraft.getInstance().getTextureManager()
                .register("yblk_breach_" + wood.getSerializedName() + "_" + key, texture);
    }

    static void draw(WoodenShip ship,DrakkarRenderer.Batch batch,PoseStack pose,MultiBufferSource buffers,int light) {
        float unit=ship instanceof Drakkar?1.5F:1;
        float lift=ship instanceof Coaster?16.8F:ship instanceof Drakkar?5.12F:0;
        float[] v=batch.mesh().vertices(), ns=batch.normals();
        for(int hole=0;hole<HullLeaks.LIMIT;hole++) {
            var h=HullLeaks.scar(ship,hole);
            if(h==null)continue;
            int side=h.getInt("Side");
            float z=h.getFloat("Z")*16,y=HullLeaks.markY(ship,h)*16-lift;
            boolean patched = h.getBoolean("Patch");
            int size=HullLeaks.size(h);
            int fitted=size-HullLeaks.needed(h);
            int halfWidth=16+(size-1)*5;
            int type = patched ? (HullLeaks.weathered(ship) ? 5 : 4) : ship.isInWater() || HullLeaks.water(ship) > 0
                    ? 1 + (ship.tickCount / 5 + hole) % SEEP.length : 0;
            float mirror = ((Math.round(z) + hole + (side < 0 ? 1 : 0)) & 1) == 0 ? 1 : -1;
            // Keep overlapping splinters and nearby repairs off the same depth plane.
            float offset = side * ((patched ? .36F : .18F) + .025F * hole) / unit;
            for(int i=0;i<v.length;i+=20) {
                int n=i/20*3;
                if(Math.abs(ns[n])<.43 || side*(v[i]+v[i+10])<12)continue;
                int outZ=0,outY=0;
                for(int j=i;j<i+20;j+=5) {
                    float dz=v[j+2]*unit-z,dy=v[j+1]*unit-y;
                    outZ+=dz>halfWidth?1:dz< -halfWidth?-1:0;
                    outY+=dy>12?1:dy< -12?-1:0;
                }
                if(Math.abs(outZ)==4 || Math.abs(outY)==4)continue;
                var out=buffers.getBuffer(RenderType.entityCutoutNoCull(mask(ship.wood(), type, size, fitted)));
                for(int j=i;j<i+20;j+=5) {
                    float u=.5F+mirror*(v[j+2]*unit-z)/512, tv=.5F-(v[j+1]*unit-y)/256;
                    ShipVertices.emitColor(out,pose.last(),v[j]+offset,v[j+1],v[j+2],u,tv,
                            ns[n],ns[n+1],ns[n+2],1,1,1,light);
                }
            }
        }
    }
}
