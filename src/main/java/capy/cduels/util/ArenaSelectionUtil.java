/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.util;

import java.util.List;
import java.util.Random;

public final class ArenaSelectionUtil {
    private ArenaSelectionUtil() {
    }

    public static <T> T pickArena(List<T> freeArenas, String mode, int roundRobinIndex, Random random) {
        String normalized;
        if (freeArenas == null || freeArenas.isEmpty()) {
            return null;
        }
        return switch (normalized = mode == null ? "random" : mode.toLowerCase()) {
            case "round-robin", "round_robin", "roundrobin" -> {
                int index = Math.floorMod(roundRobinIndex, freeArenas.size());
                yield freeArenas.get(index);
            }
            case "first", "first-ready", "first_ready" -> freeArenas.get(0);
            default -> freeArenas.get(random.nextInt(freeArenas.size()));
        };
    }

    public static int nextRoundRobinIndex(int currentIndex, int arenaCount) {
        if (arenaCount <= 0) {
            return 0;
        }
        return (currentIndex + 1) % arenaCount;
    }
}

