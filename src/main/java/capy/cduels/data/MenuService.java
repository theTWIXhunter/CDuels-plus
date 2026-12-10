/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.ChatColor
 *  org.bukkit.Material
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.plugin.java.JavaPlugin
 */
package capy.cduels.data;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.bukkit.ChatColor;
import org.bukkit.Material;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.plugin.java.JavaPlugin;

public class MenuService {
    private final JavaPlugin plugin;
    private final File file;
    private YamlConfiguration menus;

    public MenuService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "menu.yml");
        this.reload();
    }

    public void reload() {
        this.menus = YamlConfiguration.loadConfiguration((File)this.file);
    }

    public String string(String path, String fallback) {
        return this.menus.getString(path, fallback);
    }

    public int integer(String path, int fallback) {
        return this.menus.getInt(path, fallback);
    }

    public boolean bool(String path, boolean fallback) {
        return this.menus.getBoolean(path, fallback);
    }

    public Material material(String path, Material fallback) {
        String raw = this.menus.getString(path, fallback.name());
        try {
            return Material.valueOf((String)raw.toUpperCase());
        }
        catch (IllegalArgumentException exception) {
            return fallback;
        }
    }

    public String colored(String path, String fallback, String ... placeholders) {
        String value = this.applyPlaceholders(this.string(path, fallback), placeholders);
        return this.colorize(value);
    }

    public ItemStack item(String pathPrefix, Material fallbackMaterial, String fallbackName, String fallbackLore, String ... placeholders) {
        Material material = this.material(pathPrefix + ".material", fallbackMaterial);
        ItemStack itemStack = new ItemStack(material);
        ItemMeta meta = itemStack.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(this.colored(pathPrefix + ".name", fallbackName, placeholders));
            meta.setLore(this.lore(pathPrefix + ".lore", fallbackLore, placeholders));
            itemStack.setItemMeta(meta);
        }
        return itemStack;
    }

    public List<String> lore(String path, String fallback, String ... placeholders) {
        List<String> lines = this.menus.getStringList(path);
        if (lines.isEmpty() && fallback != null && !fallback.isBlank()) {
            lines = List.of(fallback);
        }
        ArrayList<String> coloredLines = new ArrayList<String>();
        for (String line : lines) {
            coloredLines.add(this.colorize(this.applyPlaceholders(line, placeholders)));
        }
        return coloredLines;
    }

    private String applyPlaceholders(String text, String ... placeholders) {
        String value = text == null ? "" : text;
        int index = 0;
        while (index + 1 < placeholders.length) {
            value = value.replace(placeholders[index], placeholders[index + 1]);
            index += 2;
        }
        return value;
    }

    private String colorize(String text) {
        return ChatColor.translateAlternateColorCodes((char)'&', (String)(text == null ? "" : text));
    }

    public YamlConfiguration raw() {
        return this.menus;
    }
}

