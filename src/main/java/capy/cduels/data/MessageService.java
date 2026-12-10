/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.ChatColor
 *  org.bukkit.command.CommandSender
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.entity.Player
 *  org.bukkit.plugin.java.JavaPlugin
 */
package capy.cduels.data;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class MessageService {
    private static final Pattern MINI_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private final JavaPlugin plugin;
    private final File file;
    private final YamlConfiguration defaults;
    private YamlConfiguration messages;

    public MessageService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "messages.yml");
        InputStream resource = plugin.getResource("messages.yml");
        if (resource == null) {
            this.defaults = new YamlConfiguration();
        } else {
            try (resource) {
                this.defaults = YamlConfiguration.loadConfiguration(new InputStreamReader(resource, StandardCharsets.UTF_8));
            } catch (IOException exception) {
                throw new IllegalStateException("Could not load bundled messages.yml", exception);
            }
        }
        this.reload();
    }

    public void reload() {
        this.messages = YamlConfiguration.loadConfiguration((File)this.file);
    }

    public String raw(String key) {
        return this.messages.getString(key, this.defaults.getString(key, key));
    }

    public String plain(Player player, String text, Map<String, String> placeholders) {
        String result = text;
        for (Map.Entry<String, String> entry : placeholders.entrySet()) {
            result = result.replace(entry.getKey(), entry.getValue());
        }
        return this.applyPlaceholderApi(player, result);
    }

    public String plain(Player player, String text, String ... placeholders) {
        LinkedHashMap<String, String> map = new LinkedHashMap<String, String>();
        int index = 0;
        while (index + 1 < placeholders.length) {
            map.put(placeholders[index], placeholders[index + 1]);
            index += 2;
        }
        return this.plain(player, text, map);
    }

    public String plainKey(Player player, String key, String ... placeholders) {
        String text = this.raw(key).replace("{prefix}", this.raw("prefix"));
        return this.plain(player, text, placeholders);
    }

    public void send(CommandSender sender, String key, String ... placeholders) {
        Player p;
        Player player = sender instanceof Player ? (p = (Player)sender) : null;
        String resolved = this.plainKey(player, key, placeholders);
        for (String line : resolved.split("\\n")) {
            sender.sendMessage(this.colorize(this.stripMiniMessage(line)));
        }
    }

    public void broadcast(String key, String ... placeholders) {
        String resolved = this.plainKey(null, key, placeholders);
        String[] lines = resolved.split("\\n");
        for (Player player : this.plugin.getServer().getOnlinePlayers()) {
            for (String line : lines) {
                player.sendMessage(this.colorize(this.stripMiniMessage(line)));
            }
        }
        for (String line : lines) {
            this.plugin.getServer().getConsoleSender().sendMessage(this.colorize(this.stripMiniMessage(line)));
        }
    }

    private String stripMiniMessage(String text) {
        return MINI_TAG_PATTERN.matcher(text == null ? "" : text).replaceAll("");
    }

    private String colorize(String text) {
        return ChatColor.translateAlternateColorCodes((char)'&', (String)(text == null ? "" : text));
    }

    private String applyPlaceholderApi(Player player, String text) {
        if (player == null || !this.plugin.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return text;
        }
        try {
            Class<?> placeholderApi = Class.forName("me.clip.placeholderapi.PlaceholderAPI");
            return (String)placeholderApi.getMethod("setPlaceholders", Player.class, String.class).invoke(null, player, text);
        }
        catch (ReflectiveOperationException exception) {
            this.plugin.getLogger().warning("PlaceholderAPI hook is unavailable: " + exception.getMessage());
            return text;
        }
    }
}

