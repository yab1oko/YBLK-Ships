package com.yab1oko.yblkships.fabric.client;

import java.io.BufferedReader;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.LoggerFactory;

public final class ShipClientOptions {
    public static boolean authenticRowerCamera;

    public static void load() {
        Path path = FabricLoader.getInstance().getConfigDir().resolve("yblk_ships-client.properties");
        Properties options = new Properties();

        try {
            if (Files.exists(path)) {
                try (BufferedReader reader = Files.newBufferedReader(path)) {
                    options.load(reader);
                }
            } else {
                Files.writeString(path, "authenticRowerCamera=false\n");
            }

            authenticRowerCamera = Boolean.parseBoolean(options.getProperty("authenticRowerCamera", "false"));
        } catch (IOException var7) {
            LoggerFactory.getLogger("YBLK Ships").warn("Could not load client camera options", var7);
        }
    }
}
