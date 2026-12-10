/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.util;

import java.util.List;
import java.util.Locale;

public final class CommandAccessUtil {
    private CommandAccessUtil() {
    }

    public static String extractCommandLabel(String rawCommandLine) {
        int spaceIndex;
        if (rawCommandLine == null || rawCommandLine.isBlank()) {
            return "";
        }
        String trimmed = rawCommandLine.trim();
        if (trimmed.startsWith("/")) {
            trimmed = trimmed.substring(1);
        }
        return ((spaceIndex = trimmed.indexOf(32)) < 0 ? trimmed : trimmed.substring(0, spaceIndex)).toLowerCase(Locale.ROOT);
    }

    public static boolean isCommandBlocked(String rawCommandLine, List<String> blockedCommands, List<String> allowedCommands, boolean allowlistMode) {
        String label = CommandAccessUtil.extractCommandLabel(rawCommandLine);
        if (label.isEmpty()) {
            return false;
        }
        boolean alwaysAllowed = allowedCommands.stream().map(value -> value.toLowerCase(Locale.ROOT)).anyMatch(label::equals);
        if (alwaysAllowed) {
            return false;
        }
        if (allowlistMode) {
            if (allowedCommands.isEmpty()) {
                return true;
            }
            return allowedCommands.stream().map(value -> value.toLowerCase(Locale.ROOT)).noneMatch(label::equals);
        }
        return blockedCommands.stream().map(value -> value.toLowerCase(Locale.ROOT)).anyMatch(label::equals);
    }
}

