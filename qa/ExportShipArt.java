import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import javax.imageio.ImageIO;

/** Run from Project with java qa/ExportShipArt.java. Uses the actual HUD glyphs and UV guides. */
class ExportShipArt {
    static final Path main = Path.of("common/src/main");
    static final Path guides = Path.of("qa/hull_patterns");
    static final int GOLD = 0xffffce69, IVORY = 0xfffff6ce, OAK = 0xffc47739, NAVY = 0xff102033;

    static int glyph(String[] rows, int x, int y) {
        if (x < 0 || y < 0 || x >= rows.length || y >= rows.length) return 0;
        return switch (rows[y].charAt(x)) {
            case 'g' -> GOLD;
            case 'b' -> OAK;
            case 'd' -> 0xff794126;
            case 'w', '1' -> IVORY;
            default -> 0;
        };
    }

    static void tile(BufferedImage target, int x, int y, int scale, int color) {
        for (int i = 0; i < scale; i++)
            for (int j = 0; j < scale; j++)
                target.setRGB(x * scale + i, y * scale + j, color);
    }

    static void icons() throws IOException {
        var rows = Files.readAllLines(main.resolve("java/com/yab1oko/yblkships/client/ShipHint.java")).stream()
            .map(String::trim).filter(line -> line.startsWith("\"") && line.contains("/"))
            .map(line -> line.split("\"")[1].split("/")).toList();
        var preview = new BufferedImage(57 * 6, 57 * 6, BufferedImage.TYPE_INT_ARGB);
        int index = 0;
        for (int id : new int[]{0, 1, 4, 14, 9, 10, 11, 12, 13}) {
            var shape = rows.get(id);
            if (shape.length != 9 || Arrays.stream(shape).anyMatch(r -> r.length() != 9)) throw new IOException("Invalid HUD glyph");
            for (int y = 0; y < 19; y++) for (int x = 0; x < 19; x++) {
                int ink = glyph(shape, x - 5, y - 5);
                boolean outline = false;
                for (int dy = -1; dy <= 1; dy++) for (int dx = -1; dx <= 1; dx++)
                    outline |= glyph(shape, x - 5 + dx, y - 5 + dy) != 0;
                tile(preview, x + (index % 3) * 19, y + (index / 3) * 19, 6, ink != 0 ? ink : outline ? 0xff1f1513 : 0xff35566a);
            }
            index++;
        }
        // The mod logo is independent of the in-game hint size.
        ImageIO.write(preview, "png", Path.of("qa/ship_hints.png").toFile());
    }

    static void entry(ZipOutputStream out, String path, byte[] data) throws IOException {
        var file = new ZipEntry(path);
        file.setTime(0);
        out.putNextEntry(file);
        out.write(data);
        out.closeEntry();
    }

    public static void main(String[] args) throws IOException {
        icons();
        if (Arrays.asList(args).contains("--icons-only")) return;
        try (var out = new ZipOutputStream(Files.newOutputStream(guides.resolve("YBLK-Compass.zip")));
             var files = Files.list(guides)) {
            entry(out, "pack.mcmeta", "{\"pack\":{\"pack_format\":15,\"description\":\"YBLK Ships | Compass\"}}".getBytes());
            for (var file : files.filter(f -> f.toString().endsWith(".svg")).sorted().toList()) {
                String[] header = Files.readString(file).split("viewBox=\"0 0 ")[1].split("\"")[0].split(" ");
                int w = Integer.parseInt(header[0]), h = Integer.parseInt(header[1]) / 2;
                var img = new BufferedImage(w, 2 * h, BufferedImage.TYPE_INT_ARGB);
                String name = file.getFileName().toString().replace(".svg", "");
                int center = switch (name) {
                    case "brig", "raider_brig" -> 55;
                    case "coaster" -> 12;
                    case "fishing_launch" -> 23;
                    case "sailing_sloop" -> 19;
                    default -> h / 2;
                };
                int r = Math.min(5, h / 6);
                for (int side = 0; side < 2; side++) for (int x = 0; x < w; x++) {
                    int dx = Math.abs(Math.floorMod(x - w/2 + 4*r, 8*r) - 4*r);
                    for (int y = -r; y <= r; y++) {
                        int d = dx + Math.abs(y);
                        int ink = d == r ? GOLD : d <= 1 ? IVORY : d < r ? NAVY :
                            y == 0 ? GOLD : Math.abs(y) == 1 ? NAVY : 0;
                        img.setRGB(x, center + side * h + y, ink);
                    }
                }
                var png = new ByteArrayOutputStream();
                ImageIO.write(img, "png", png);
                entry(out, "assets/yblk_ships/textures/entity/hull_patterns/" + name + ".png", png.toByteArray());
            }
        }
    }
}
