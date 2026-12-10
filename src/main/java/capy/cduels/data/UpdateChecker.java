/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.java.JavaPlugin
 */
package capy.cduels.data;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public class UpdateChecker {
    private static final String MODRINTH_PROJECT_PAGE = "https://modrinth.com/plugin/cduels";
    private static final String MODRINTH_VERSIONS_API = "https://api.modrinth.com/v2/project/cduels/version";
    private final JavaPlugin plugin;

    public UpdateChecker(JavaPlugin plugin) {
        this.plugin = plugin;
    }

    public void check(Consumer<UpdateResult> callback) {
        Bukkit.getScheduler().runTaskAsynchronously((Plugin)this.plugin, () -> {
            UpdateResult result;
            try {
                String latest = this.readLatestVersion();
                String current = this.plugin.getDescription().getVersion();
                boolean available = this.isNewer(latest, current);
                result = new UpdateResult(true, latest, available, "ok");
            }
            catch (Exception exception) {
                result = new UpdateResult(false, this.plugin.getDescription().getVersion(), false, exception.getMessage());
            }
            UpdateResult finalResult = result;
            Bukkit.getScheduler().runTask((Plugin)this.plugin, () -> callback.accept(finalResult));
        });
    }

    private String readLatestVersion() throws IOException {
        HttpURLConnection connection = (HttpURLConnection)new URL(MODRINTH_VERSIONS_API).openConnection();
        connection.setConnectTimeout(5000);
        connection.setReadTimeout(5000);
        connection.setRequestMethod("GET");
        connection.setRequestProperty("User-Agent", "CDuels-UpdateChecker");
        int code = connection.getResponseCode();
        if (code < 200 || code >= 300) {
            throw new IOException("HTTP " + code);
        }
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));){
            String marker;
            String line;
            StringBuilder json = new StringBuilder();
            while ((line = reader.readLine()) != null) {
                json.append(line);
            }
            String text = json.toString();
            int markerIndex = text.indexOf(marker = "\"version_number\":\"");
            if (markerIndex < 0) {
                throw new IOException("No version found in Modrinth response for https://modrinth.com/plugin/cduels");
            }
            int valueStart = markerIndex + marker.length();
            int valueEnd = text.indexOf(34, valueStart);
            if (valueEnd <= valueStart) {
                throw new IOException("Malformed version value in Modrinth response for https://modrinth.com/plugin/cduels");
            }
            String string = text.substring(valueStart, valueEnd).trim();
            return string;
        }
    }

    private boolean isNewer(String latest, String current) {
        if (latest.equalsIgnoreCase(current)) {
            return false;
        }
        String[] latestParts = latest.split("\\.");
        String[] currentParts = current.split("\\.");
        int max = Math.max(latestParts.length, currentParts.length);
        for (int index = 0; index < max; ++index) {
            int currentValue;
            int latestValue = this.part(latestParts, index);
            if (latestValue > (currentValue = this.part(currentParts, index))) {
                return true;
            }
            if (latestValue >= currentValue) continue;
            return false;
        }
        return !latest.equalsIgnoreCase(current);
    }

    private int part(String[] parts, int index) {
        if (index >= parts.length) {
            return 0;
        }
        String value = parts[index].replaceAll("[^0-9]", "");
        if (value.isEmpty()) {
            return 0;
        }
        try {
            return Integer.parseInt(value);
        }
        catch (NumberFormatException exception) {
            return 0;
        }
    }

    public record UpdateResult(boolean success, String latestVersion, boolean updateAvailable, String message) {
    }
}

