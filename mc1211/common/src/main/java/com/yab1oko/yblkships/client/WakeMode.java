package com.yab1oko.yblkships.client;

import java.util.function.Predicate;

/** Let another wake renderer own the surface, or use vanilla particles on displaced water. */
enum WakeMode {
    FOAM, PARTICLES, EXTERNAL;

    private static WakeMode preferred;

    static WakeMode current(Predicate<String> installed) {
        if (preferred == null) {
            preferred = switch (ViewOptions.wakeMode) {
                case "foam" -> FOAM;
                case "particles" -> PARTICLES;
                case "external" -> EXTERNAL;
                default -> automatic(installed);
            };

            com.mojang.logging.LogUtils.getLogger().info("YBLK Ships wake mode {}", preferred);
        }
        return preferred;
    }

    private static WakeMode automatic(Predicate<String> installed) {
        if (installed.test("wakes") || installed.test("wakesforge")) return EXTERNAL;
        // A normally lit translucent surface also works with shader reflections.
        // Keep particles available for packs that displace water far from the block surface.
        return FOAM;
    }
}
