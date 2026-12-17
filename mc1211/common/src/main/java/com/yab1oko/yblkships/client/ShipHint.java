package com.yab1oko.yblkships.client;

import net.minecraft.client.gui.GuiGraphics;

public final class ShipHint {
    private static final String[] ICONS = {
        "000010000/010010010/001111100/001010100/111111111/001010100/001111100/010010010/000010000",
        "000000000/011111110/010000010/111111111/000010000/010010010/010000010/011111110/000000000",
        "000010000/000011000/000011100/001011110/011011111/000010000/111111111/011111110/000000000",
        "010000010/011111110/010000010/010000010/011111110/010000010/010000010/011111110/010000010",
        "010000000/010000000/010000000/010000000/011111110/010000010/010000010/010000010/000000000",
        "000000001/000000010/000000100/000001000/000010000/001111000/011110000/111100000/011000000",
        "001111100/000010000/000111000/001010100/000010000/000010000/000000000/011111110/000000000",
        "000000010/000000100/000001000/000110000/001111000/011110000/111100000/001000000/000000000",
        "001110000/011111000/001111100/000101010/000010000/000100000/001000000/010000000/000000000",
        "000111000/000101000/000111000/000010000/001111100/000010000/100010001/010111010/001010100",
        "010000000/011111100/011111110/011111100/010000000/010000000/010000000/010000000/010000000",
        "111111111/101010101/010101010/001010101/000101010/000010100/000001000/000000000/000000000",
        "000000000/000000011/000001111/000111110/011111000/001100000/011111110/001000100/000000000",
        "000010000/000010000/000111000/000111000/001111100/011111110/011111110/001111100/000000000",
        "000000000/100000001/011111110/000101000/000101000/000101000/011111110/000000000/000000000",
        "000010000/000111000/001010100/000010000/000010000/000010000/000010000/011111110/000000000",
        "000010000/000010000/000010000/000010000/0011g11g1/000010000/111111111/011111110/000000000",
        "000111000/000101000/000111000/000010000/001111100/000010000/100010001/010111010/001010100",
        "000010000/000111000/001010100/000010000/000010000/000010000/000010000/011111110/000000000"
    };

    private static final Run[] BELL = bake("000010000/000111000/001000100/001000100/001000100/010000010/111111111/000010000/000000000");
    private static final Run[] WASH = bake("000010000/000010000/000101000/001000100/010000010/010100010/010010010/001000100/000111000");
    private static final Run[] DOOR = bake("001111100/001000100/001010100/001000100/001001100/001000100/001010100/001000100/011111110");
    private static final Run[] CHART = bake("011100011/110111101/101010101/101000101/101010101/101000101/101011101/110110011/011000000");
    private static final Run[][] GLYPHS = java.util.Arrays.stream(ICONS).map(ShipHint::bake).toArray(Run[][]::new);

    public static void draw(GuiGraphics gui, int icon) {
        if (icon != 35 && icon != 34 && icon != 32 && icon != 33 && icon != 31 && (icon < 0 || icon >= ICONS.length)) return;
        prompt(gui, icon, 0);
    }

    public static void prompt(GuiGraphics gui, int icon, int row) {
        if (!ViewOptions.hints) return;
        var font = net.minecraft.client.Minecraft.getInstance().font;
        var text = net.minecraft.network.chat.Component.translatable("ship.yblk_ships.hint." + icon);
        int x = gui.guiWidth()/2, y = gui.guiHeight()/2 + 20 + row*16;
        int left = x - (font.width(text) + 15)/2;
        gui.fill(left-4, y-7, 2*x-left+4, y+7, 0xCE111B23);
        drawAt(gui, icon, left+5, y);
        gui.drawString(font, text, left+15, y-4, 0xFFF8E7C7);
    }

    // Both loaders use the same centered glyph, including Forge's stacked prompts.
    public static void drawAt(GuiGraphics gui, int icon, int centerX, int centerY) {
        for (Run run : icon == 32 || icon == 33 ? DOOR : icon == 31 ? CHART : icon == 34 ? BELL : icon == 35 ? WASH : GLYPHS[icon]) {
            gui.fill(centerX + run.from, centerY + run.row, centerX + run.to, centerY + run.row + 1, run.color);
        }
    }

    private record Run(int from, int to, int row, int color) {}

    private static Run[] bake(String glyph) {
        java.util.List<Run> runs = new java.util.ArrayList<>();
        int size = glyph.indexOf('/');
        int mid = size / 2;
        for (int row = -1; row <= size; row++) {
            int start = -1, color = 0;
            for (int col = -1; col <= size + 1; col++) {
                int next = col > size ? 0 : pixel(glyph, size, col, row);
                if (color != next) {
                    if (color != 0) runs.add(new Run(start - mid, col - mid, row - mid, color));
                    color = next;
                    start = col;
                }
            }
        }
        return runs.toArray(Run[]::new);
    }

    private static int pixel(String glyph, int size, int x, int y) {
        char cell = cell(glyph, size, x, y);
        if (cell != '.') return switch (cell) {
            case 'w' -> 0xFFFFF6CE;
            case 'g' -> 0xFFFFCE69;
            case 'b' -> 0xFFC47739;
            case 'd' -> 0xFF794126;
            default -> 0xFFFFE7AC;
        };
        for (int dy = -1; dy <= 1; dy++)
            for (int dx = -1; dx <= 1; dx++)
                if (cell(glyph, size, x + dx, y + dy) != '.') return 0xF51F1513;
        return 0;
    }

    private static char cell(String glyph, int size, int x, int y) {
        if (x < 0 || y < 0 || x >= size || y >= size) return '.';
        char value = glyph.charAt(y * (size + 1) + x);
        return value == '0' ? '.' : value;
    }
}
