/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.configuration.file.FileConfiguration
 */
package capy.cduels.util;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.configuration.file.FileConfiguration;

public final class DuelCommandHookUtil {
    private DuelCommandHookUtil() {
    }

    public static List<String> readCommands(FileConfiguration config, String configPath) {
        Object value = config.get(configPath);
        if (value == null && !configPath.contains(".")) {
            value = config.get("duel." + configPath);
        }
        return DuelCommandHookUtil.readCommands(value);
    }

    public static List<String> readCommands(Object value) {
        if (value instanceof List) {
            List list = (List)value;
            ArrayList<String> commands = new ArrayList<String>();
            for (Object entry : list) {
                String line;
                if (entry == null || (line = entry.toString().trim()).isEmpty()) continue;
                commands.add(line);
            }
            return commands;
        }
        if (value instanceof String) {
            String stringValue = (String)value;
            String trimmed = stringValue.trim();
            return trimmed.isEmpty() ? List.of() : List.of(trimmed);
        }
        return List.of();
    }

    public static Map<String, String> duelPlaceholders(String arenaName, String kitName, String reason, String primaryName, String secondaryName) {
        LinkedHashMap<String, String> placeholders = new LinkedHashMap<String, String>();
        placeholders.put("%arena%", arenaName == null ? "" : arenaName);
        placeholders.put("%kit%", kitName == null ? "" : kitName);
        placeholders.put("%reason%", reason == null ? "" : reason);
        placeholders.put("%winner%", primaryName == null ? "" : primaryName);
        placeholders.put("%loser%", secondaryName == null ? "" : secondaryName);
        placeholders.put("%player%", primaryName == null ? "" : primaryName);
        placeholders.put("%opponent%", secondaryName == null ? "" : secondaryName);
        placeholders.put("%oponent%", secondaryName == null ? "" : secondaryName);
        return placeholders;
    }

    public static String applyPlaceholders(String commandLine, Map<String, String> placeholders) {
        String resolved = commandLine;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            resolved = resolved.replace(entry.getKey(), entry.getValue());
        }
        return resolved;
    }

    public static String normalizeCommand(String resolved) {
        if (resolved == null) {
            return "";
        }
        String trimmed = resolved.trim();
        return trimmed.startsWith("/") ? trimmed.substring(1) : trimmed;
    }
}

