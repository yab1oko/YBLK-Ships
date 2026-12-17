package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.yab1oko.yblkships.drakkar.WoodenShip;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;

final class HullCracks {
    private static final ResourceLocation[] STAGES = new ResourceLocation[3];

    // Multiply the three grain values by the actual wood tint.
    private static final int[] TONES={0xff595959,0xff808080,0xffb0b0b0};

    // Pixel-art splinters follow the grain. Later stages extend the same splits.
    private static ResourceLocation mask(int stage) {
        if (STAGES[stage] != null) return STAGES[stage];
        var pixels = new com.mojang.blaze3d.platform.NativeImage(128, 128, true);
        pixels.fillRect(0,0,128,128,0);
        // A split stays one wood texel wide at every stage. New damage extends
        // existing paths and adds new ones between them, without filled centres.
        for(int i=0;i<24+stage*14;i++) {
            // Thin out all three stages evenly without moving the remaining splits.
            if (i%7==3) continue;
            var rng=new java.util.Random(8459L+i*35497);
            int x=(i%6)*21+rng.nextInt(14)+(i/24)*9;
            int y=(i/6)*32+rng.nextInt(24)+(i/24)*14;
            int growth=stage-(i<24?0:i<38?1:2);
            int length=12+rng.nextInt(9)+growth*4;
            int dy=rng.nextBoolean()?1:-1;
            boolean steep=i%4==0;
            var shades=new java.util.Random(6691L*i+572);
            int tone=shades.nextInt(2);
            for(int t=0;t<length;t++) {
                if(t%3==0) tone=shades.nextInt(3);
                pixels.setPixelRGBA(x&127,y&127,TONES[tone]);
                if (t==6 || t==17 && growth>0) {
                    var fork=new java.util.Random(9241L*i+t);
                    int fx=x,fy=y;
                    int reach=4+fork.nextInt(4)+growth;
                    for(int n=0;n<reach;n++) {
                        if (steep || fork.nextBoolean()) fx++;
                        if (!steep || fork.nextBoolean()) fy-=dy;
                        pixels.setPixelRGBA(fx&127,fy&127,TONES[n<2?1:2]);
                    }
                }
                if (t>0 && t%5==0 && rng.nextBoolean()) dy=-dy;
                if (steep || rng.nextInt(5)<2) y+=dy;
                if (!steep || rng.nextBoolean()) x++;
            }
        }
        var texture = new net.minecraft.client.renderer.texture.DynamicTexture(pixels);
        return STAGES[stage] = net.minecraft.client.Minecraft.getInstance().getTextureManager()
            .register("yblk_hull_split_" + stage, texture);
    }

    static void draw(WoodenShip ship, DrakkarRenderer.Batch batch, PoseStack pose, MultiBufferSource buffers, int light) {
        if(!ship.hullScars().isEmpty()) BreachMarks.draw(ship,batch,pose,buffers,light);
        draw(ship.damageFraction(), ship.wood().getSerializedName(), batch, pose, buffers, light);
    }

    static void draw(float damage, String species, DrakkarRenderer.Batch batch, PoseStack pose, MultiBufferSource buffers, int light) {
        String part=batch.mesh().part();
        if (part.equals("door") || part.contains("window") || part.equals("clear_pane") || part.equals("lining") || part.equals("cabin_lining")) return;
        String path = batch.texture().getPath();
        if (batch.mesh().pattern()==null && !path.contains("/wood/") && !path.contains("planks")
                && !path.contains("stripped_")) return;
        if (damage >= .15F) {
            int rgb=ShipWood.grain(species);
            float alpha=Math.min(.94F,.26F+.85F*(damage-.15F));
            float[] vs = batch.mesh().vertices();
            float[] ns = batch.normals();
            var texture = mask(damage < .4F ? 0 : damage < .68F ? 1 : 2);
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucent(texture));
            // Project onto the dominant plane, including transom, deck and cabin.
            // Hull livery covers only the sides and cannot be used as a damage stencil.
            for (int face=0; face<vs.length; face+=20) {
                int n=face/20*3;
                float nx=ns[n], ny=ns[n+1], nz=ns[n+2];
                float ax=Math.abs(nx), ay=Math.abs(ny), az=Math.abs(nz);
                if (ax+ay+az<.5F) continue;
                boolean horizontal=ay>=ax && ay>=az;
                boolean side=!horizontal && ax>=az;
                float sign=side ? Math.signum(vs[face]+vs[face+10]) : Math.signum(nz);
                float ox=side ? sign*.075F : 0;
                float oy=horizontal ? .075F : 0;
                float oz=horizontal || side ? 0 : sign*.075F;
                for (int i = face; i < face + 20; i += 5) {
                    float x = vs[i];
                    float y = vs[i + 1];
                    float z = vs[i + 2];
                    float u = ((side || horizontal ? z : x) + (sign<0 ? 49 : 0)) / 128F;
                    float v = .56F - (horizontal ? x : y) / 128F;
                    ShipVertices.emitRGBA(out, pose.last(), x+ox, y+oy, z+oz, u, v, nx, ny, nz,
                            (rgb>>16)/255F, (rgb>>8&255)/255F, (rgb&255)/255F, alpha, light);
                }
            }
        }
    }
}
