/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 *  org.bukkit.World
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.plugin.java.JavaPlugin
 */
package capy.cduels.data;

import capy.cduels.data.Arena;
import capy.cduels.data.LocationUtil;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class ArenaManager {
    private final JavaPlugin plugin;
    private final File file;
    private final Map<String, Arena> arenas = new LinkedHashMap<String, Arena>();
    private int roundRobinIndex;

    public ArenaManager(JavaPlugin plugin) {
        this.plugin = plugin;
        this.file = new File(plugin.getDataFolder(), "arenas.yml");
        this.load();
    }

    public void load() {
        this.arenas.clear();
        YamlConfiguration configuration = YamlConfiguration.loadConfiguration((File)this.file);
        ConfigurationSection section = configuration.getConfigurationSection("arenas");
        if (section == null) {
            return;
        }
        for (String name : section.getKeys(false)) {
            ConfigurationSection arenaSection = section.getConfigurationSection(name);
            if (arenaSection == null) continue;
            Arena arena = new Arena(name, arenaSection.getString("world"));
            arena.setSpawnOne(LocationUtil.deserialize(arenaSection.getString("spawn1")));
            arena.setSpawnTwo(LocationUtil.deserialize(arenaSection.getString("spawn2")));
            ConfigurationSection spawns = arenaSection.getConfigurationSection("spawns");
            if (spawns != null) {
                for (String spawnKey : spawns.getKeys(false)) {
                    try {
                        arena.setPlayerSpawn(Integer.parseInt(spawnKey), LocationUtil.deserialize(spawns.getString(spawnKey)));
                    } catch (NumberFormatException exception) {
                        this.plugin.getLogger().warning("Ignoring invalid spawn number '" + spawnKey + "' for arena '" + name + "'.");
                    }
                }
            }
            arena.setRegionCornerOne(LocationUtil.deserialize(arenaSection.getString("corner1")));
            arena.setRegionCornerTwo(LocationUtil.deserialize(arenaSection.getString("corner2")));
            arena.setRegionRestoreEnabled(arenaSection.getBoolean("restore-region", arena.hasRegion()));
            arena.setDisabled(arenaSection.getBoolean("disabled", false));
            this.arenas.put(name.toLowerCase(), arena);
        }
    }

    public void save() {
        YamlConfiguration configuration = new YamlConfiguration();
        for (Arena arena : this.arenas.values()) {
            String path = "arenas." + arena.getName();
            configuration.set(path + ".world", (Object)arena.getWorldName());
            configuration.set(path + ".spawn1", (Object)LocationUtil.serialize(arena.getSpawnOne()));
            configuration.set(path + ".spawn2", (Object)LocationUtil.serialize(arena.getSpawnTwo()));
            for (int spawnNumber = 1; spawnNumber <= arena.getPlayerSpawnCount(); spawnNumber++) {
                configuration.set(path + ".spawns." + spawnNumber, LocationUtil.serialize(arena.getPlayerSpawn(spawnNumber)));
            }
            configuration.set(path + ".corner1", (Object)LocationUtil.serialize(arena.getRegionCornerOne()));
            configuration.set(path + ".corner2", (Object)LocationUtil.serialize(arena.getRegionCornerTwo()));
            configuration.set(path + ".restore-region", arena.isRegionRestoreEnabled());
            configuration.set(path + ".disabled", arena.isDisabled());
        }
        try {
            configuration.save(this.file);
        }
        catch (IOException exception) {
            this.plugin.getLogger().severe("Failed to save arenas.yml: " + exception.getMessage());
        }
    }

    public Arena createArena(String name, World world) {
        Arena arena = new Arena(name, world == null ? null : world.getName());
        this.arenas.put(name.toLowerCase(), arena);
        this.save();
        return arena;
    }

    public boolean removeArena(String name) {
        Arena removed = this.arenas.remove(name.toLowerCase());
        if (removed != null) {
            this.save();
            return true;
        }
        return false;
    }

    public boolean setDisabled(String name, boolean disabled) {
        Arena arena = this.getArena(name);
        if (arena == null) {
            return false;
        }
        arena.setDisabled(disabled);
        this.save();
        return true;
    }

    public Arena getArena(String name) {
        return this.arenas.get(name.toLowerCase());
    }

    public Collection<Arena> getArenas() {
        return Collections.unmodifiableCollection(this.arenas.values());
    }

    public List<String> getArenaNames() {
        ArrayList<String> names = new ArrayList<String>();
        for (Arena arena : this.arenas.values()) {
            names.add(arena.getName());
        }
        return names;
    }

    public boolean updateSpawn(String arenaName, int spawnNumber, Location location) {
        Arena arena = this.getArena(arenaName);
        int maximumPlayers = Math.max(2, this.plugin.getConfig().getInt("duel.max-players", 16));
        if (arena == null || location == null || location.getWorld() == null
            || spawnNumber < 1 || spawnNumber > maximumPlayers
            || spawnNumber > arena.getPlayerSpawnCount() + 1
            || spawnNumber > 1 && arena.getPlayerSpawn(spawnNumber - 1) == null) {
            return false;
        }
        String worldName = location.getWorld().getName();
        if (arena.getWorldName() != null && !arena.getWorldName().equalsIgnoreCase(worldName)) {
            return false;
        }
        for (int existingNumber = 1; existingNumber <= arena.getPlayerSpawnCount(); existingNumber++) {
            if (existingNumber == spawnNumber) {
                continue;
            }
            Location existingSpawn = arena.getPlayerSpawn(existingNumber);
            if (existingSpawn != null && existingSpawn.getWorld() != null
                && !existingSpawn.getWorld().getUID().equals(location.getWorld().getUID())) {
                return false;
            }
        }
        arena.setWorldName(worldName);
        arena.setPlayerSpawn(spawnNumber, location);
        this.save();
        return true;
    }

    public boolean updateRegionCorner(String arenaName, int cornerNumber, Location location) {
        Arena arena = this.getArena(arenaName);
        if (arena == null || location == null || location.getWorld() == null || (cornerNumber != 1 && cornerNumber != 2)) {
            return false;
        }
        if (arena.getWorldName() != null && !arena.getWorldName().equalsIgnoreCase(location.getWorld().getName())) {
            return false;
        }
        boolean alreadyHasRegion = arena.hasRegion();
        arena.setWorldName(location.getWorld().getName());
        if (cornerNumber == 1) {
            arena.setRegionCornerOne(location);
        } else if (cornerNumber == 2) {
            arena.setRegionCornerTwo(location);
        }
        if (!alreadyHasRegion && arena.hasRegion()) {
            arena.setRegionRestoreEnabled(true);
        }
        this.save();
        return true;
    }

    public Arena nextReadyArena() {
        List<Arena> readyArenas = this.arenas.values().stream().filter(Arena::isReady).toList();
        if (readyArenas.isEmpty()) {
            return null;
        }
        if (this.roundRobinIndex >= readyArenas.size()) {
            this.roundRobinIndex = 0;
        }
        Arena arena = readyArenas.get(this.roundRobinIndex);
        this.roundRobinIndex = (this.roundRobinIndex + 1) % readyArenas.size();
        return arena;
    }
}

