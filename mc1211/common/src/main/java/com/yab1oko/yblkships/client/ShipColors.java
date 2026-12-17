package com.yab1oko.yblkships.client;

import net.minecraft.world.item.DyeColor;

public final class ShipColors {
    private static final float[][] values = new float[DyeColor.values().length][];
    static {
        for (DyeColor dye : DyeColor.values()) {
            int c = dye.getTextureDiffuseColor();
            values[dye.getId()] = new float[]{(c >> 16 & 255) / 255f, (c >> 8 & 255) / 255f, (c & 255) / 255f};
        }
    }
    private ShipColors() {}
    public static float[] tint(DyeColor dye) { return values[dye.getId()]; }
}
