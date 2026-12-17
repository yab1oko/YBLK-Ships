package com.yab1oko.yblkships.client;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.util.Mth;

import java.util.Random;

/** Six nested growth masks in hull coordinates. The water meets the brig at y=0.93. */
final class WaterlineMoss {
    private static final RenderType[] STAGES = new RenderType[6];
    private static final int WIDTH = 512, HEIGHT = 80;
    private static final int WATER = 33;
    private static final int[] GREEN = {0x374C2F, 0x4C632D, 0x657934, 0x829444};

    // A mature clump shares a hue, from the submerged base to the sunlit tips.
    private static final int[][] MATURE = {
        {0x273F31, 0x375837, 0x507B43, 0x78A057},
        {0x3B4725, 0x5C692E, 0x86973E, 0xACB953},
        {0x304731, 0x466738, 0x648C3F, 0x8FA84C}
    };
    private static final int CLUMPS_PER_STAGE = 10;
    private static final int EXTRA_CLUMPS = 26;

    private WaterlineMoss() {}

    static RenderType layer(int stage) {
        if (STAGES[stage-1] != null) return STAGES[stage-1];
        NativeImage pixels = new NativeImage(WIDTH, HEIGHT, true);
        // Keep old colonies in place as new ones appear. Leave bare timber between them.
        int count = stage * CLUMPS_PER_STAGE;
        int extra = stage == STAGES.length ? EXTRA_CLUMPS : 0;
        for (int i = 0; i < count + extra; i++) {
            boolean mature = i >= count;
            int[] palette = mature ? MATURE[i % MATURE.length] : GREEN;
            Random rng = new Random(71063L + i * 31469L);
            int center = rng.nextInt(WIDTH);
            int top = mature ? WATER - 3 - rng.nextInt(5) : WATER + rng.nextInt(8) - 5;
            // Taller tips cross the raised wale. Keep the roots down at the water.
            int rise = mature && i % 3 != 1 ? 6 + (i * 7 % 6) : 0;
            int width = 3 + rng.nextInt(9);
            int depth = 4 + rng.nextInt(11);
            int fringe = 0;
            for (int x = -width; x <= width; x++) {
                float edge = Math.abs(x) / (float)width;
                fringe = Mth.clamp(fringe + rng.nextInt(3) - 1, -2, 2);
                int y0 = top + Math.round(edge * edge * 4 - rise * (1 - edge)) + fringe;
                int y1 = top + Math.round(depth * (1 - edge * edge)) + rng.nextInt(4);
                for (int y = y0; y <= y1; y++) {
                    if (rng.nextInt(8) == 0) continue;
                    int tone = Mth.clamp(2 + rng.nextInt(3) - (y-y0)/3 - 1, 0, 3);
                    int rgb = palette[tone];
                    int alpha = (y == y0 || y == y1 ? 110 : 160) + rng.nextInt(36);
                    if (mature) alpha += 30;
                    int u = (center + x) & (WIDTH-1);
                    if (alpha > pixels.getPixelRGBA(u, y) >>> 24)
                        pixels.setPixelRGBA(u, y, (alpha << 24) | (rgb & 255) << 16 | (rgb & 0xFF00) | rgb >> 16);
                }
            }
        }
        var texture = Minecraft.getInstance().getTextureManager()
                .register("yblk_brig_waterline_" + stage, new DynamicTexture(pixels));
        return STAGES[stage-1] = RenderType.entityTranslucent(texture);
    }
}
