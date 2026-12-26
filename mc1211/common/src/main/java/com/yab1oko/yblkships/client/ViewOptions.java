package com.yab1oko.yblkships.client;

import java.nio.file.Files;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;

final class ViewOptions {
    private static final Properties options = new Properties();
    static {
        var file = Minecraft.getInstance().gameDirectory.toPath().resolve("config/yblk-ships-view.properties");
        try {
            if (Files.exists(file)) {
                try (var reader = Files.newBufferedReader(file)) { options.load(reader); }
            } else {
                Files.createDirectories(file.getParent());
                Files.writeString(file, """
                    x=7
                    y=7
                    scale=1
                    opacity=1
                    wind=true
                    speed=true
                    route=true
                    hints=true
                    water=1
                    wakeMode=auto
                    foam=true
                    rigging=true
                    sails=true
                    lanterns=true
                    detailDistance=48
                    """);
            }
        } catch (java.io.IOException | IllegalArgumentException error) {
            com.mojang.logging.LogUtils.getLogger().warn("YBLK Ships client settings", error);
        }
    }

    static final String wakeMode = options.getProperty("wakeMode","auto").trim().toLowerCase(java.util.Locale.ROOT);
    static boolean foam=!"particles".equals(wakeMode) && enabled("foam");
     static int corner=(int)value("corner",0,0,3);
    static boolean lights=enabled("lights");
    static final String[] KEYS={"x","y","scale","opacity","water","detailDistance","wind","speed","route","hints","rigging","sails","lanterns","lights","foam"};
    static void apply(Properties p) throws java.io.IOException {
        var file = Minecraft.getInstance().gameDirectory.toPath().resolve("config/yblk-ships-view.properties");
        var merged = new Properties();
        merged.putAll(options);
        merged.putAll(p);
        if ("particles".equalsIgnoreCase(merged.getProperty("wakeMode","").trim())
                && Boolean.parseBoolean(p.getProperty("foam"))) merged.setProperty("wakeMode","auto");
        var temp = Files.createTempFile(file.getParent(),"yblk-ships-view",".tmp");
        try {
            try (var writer=Files.newBufferedWriter(temp)) { merged.store(writer,"YBLK Ships"); }
            Files.move(temp,file,java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
        options.putAll(merged);
        foam=enabled("foam");
        if (!foam || value("water",1,0,2)==0) SurfaceWake.clear();
        corner=(int)value("corner",0,0,3);
        x=value("x",7,0,8192); y=value("y",7,0,8192); scale=value("scale",1,.5F,2);
        opacity=value("opacity",1,0,1); water=value("water",1,0,2); detail=value("detailDistance",48,24,160);
        wind=enabled("wind"); speed=enabled("speed"); route=enabled("route"); hints=enabled("hints");
        rigging=enabled("rigging"); sails=enabled("sails"); lanterns=enabled("lanterns"); lights=enabled("lights");
    }
    static String setting(String k) {
        if ("foam".equals(k)) return String.valueOf(foam);
         return options.getProperty(k,switch(k) {
            case "x","y" -> "7"; case "scale","opacity","water" -> "1"; case "detailDistance" -> "48"; default -> "true";
        });
    }
    static boolean enabled(String key) { return Boolean.parseBoolean(options.getProperty(key,"true")); }
    static float value(String key,float fallback,float min,float max) {
        try {
            float v = Float.parseFloat(options.getProperty(key,Float.toString(fallback)));
            if (Float.isFinite(v)) return Mth.clamp(v,min,max);
        } catch (NumberFormatException invalid) {
            com.mojang.logging.LogUtils.getLogger().warn("Invalid YBLK Ships setting {}",key);
        }
        return fallback;
    }
    static boolean rigging=enabled("rigging"), lanterns=enabled("lanterns"), sails=enabled("sails"),
        hints=enabled("hints"), wind=enabled("wind"), speed=enabled("speed"), route=enabled("route");
    static float detail=value("detailDistance",48,24,160), water=value("water",1,0,2),
        x=value("x",7,0,8192), y=value("y",7,0,8192), scale=value("scale",1,.5F,2), opacity=value("opacity",1,0,1);
}
