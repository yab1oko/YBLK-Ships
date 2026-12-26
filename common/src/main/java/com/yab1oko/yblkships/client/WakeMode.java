package com.yab1oko.yblkships.client;

import java.util.function.Predicate;

/** Let another wake renderer own the surface, or use vanilla particles on displaced water. */
enum WakeMode {
    FOAM, PARTICLES, EXTERNAL;

    private static WakeMode preferred;
    // Shader packs can replace the vertex format and the active draw pipeline.
    static boolean shaderPipeline;

    static WakeMode current(Predicate<String> installed) {
        boolean first=preferred==null;
        if (first) {
            shaderPipeline = installed.test("iris") || installed.test("oculus");
            preferred = switch (ViewOptions.wakeMode) {
                case "foam" -> FOAM;
                case "external" -> EXTERNAL;
                default -> automatic(installed);
            };
        }
        WakeMode mode=preferred == FOAM && !ViewOptions.foam ? PARTICLES : preferred;
        if (first) com.mojang.logging.LogUtils.getLogger().info("YBLK Ships wake mode {}",mode);
        return mode;
    }

    private static WakeMode automatic(Predicate<String> installed) {
        if (installed.test("wakes") || installed.test("wakesforge")) return EXTERNAL;
        // A normally lit translucent surface also works with shader reflections.
        // Keep particles available for packs that displace water far from the block surface.
        return FOAM;
    }
}
