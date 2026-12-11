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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.ClickEvent;
import net.md_5.bungee.api.chat.TextComponent;
import org.bukkit.ChatColor;
import org.bukkit.command.CommandSender;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public class MessageService {
    private static final Pattern MINI_TAG_PATTERN = Pattern.compile("<[^>]+>");
    private static final Pattern CLICK_COMMAND_PATTERN = Pattern.compile("<click:run_command:([^>]+)>(.*?)</click>", Pattern.DOTALL);
    private static final Pattern MINI_COLOR_PATTERN = Pattern.compile("<(black|dark_blue|dark_green|dark_aqua|dark_red|dark_purple|gold|gray|dark_gray|blue|green|aqua|red|light_purple|yellow|white)>", Pattern.CASE_INSENSITIVE);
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

    public void sendClickable(Player player, String key, String ... placeholders) {
        String resolved = this.plainKey(player, key, placeholders);
        Matcher matcher = CLICK_COMMAND_PATTERN.matcher(resolved);
        List<BaseComponent> components = new ArrayList<>();
        int position = 0;
        while (matcher.find()) {
            this.appendText(components, resolved.substring(position, matcher.start()));
            String command = matcher.group(1).trim();
            String label = matcher.group(2);
            net.md_5.bungee.api.ChatColor color = this.miniColor(label);
            boolean bold = label.toLowerCase().contains("<bold>");
            for (BaseComponent component : TextComponent.fromLegacyText(this.colorize(this.stripMiniMessage(label)))) {
                component.setClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command));
                if (color != null) {
                    component.setColor(color);
                }
                if (bold) {
                    component.setBold(true);
                }
                components.add(component);
            }
            position = matcher.end();
        }
        this.appendText(components, resolved.substring(position));
        player.spigot().sendMessage(components.toArray(BaseComponent[]::new));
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

    private void appendText(List<BaseComponent> components, String text) {
        for (BaseComponent component : TextComponent.fromLegacyText(this.colorize(this.stripMiniMessage(text)))) {
            components.add(component);
        }
    }

    private net.md_5.bungee.api.ChatColor miniColor(String text) {
        Matcher matcher = MINI_COLOR_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        String name = matcher.group(1).toLowerCase();
        char code = switch (name) {
            case "black" -> '0';
            case "dark_blue" -> '1';
            case "dark_green" -> '2';
            case "dark_aqua" -> '3';
            case "dark_red" -> '4';
            case "dark_purple" -> '5';
            case "gold" -> '6';
            case "gray" -> '7';
            case "dark_gray" -> '8';
            case "blue" -> '9';
            case "green" -> 'a';
            case "aqua" -> 'b';
            case "red" -> 'c';
            case "light_purple" -> 'd';
            case "yellow" -> 'e';
            default -> 'f';
        };
        return net.md_5.bungee.api.ChatColor.getByChar(code);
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

