/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.command.CommandExecutor
 *  org.bukkit.command.PluginCommand
 *  org.bukkit.command.TabCompleter
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.event.Listener
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.plugin.java.JavaPlugin
 */
package capy.cduels;

import capy.cduels.command.DuelAcceptCommand;
import capy.cduels.command.DuelAdminCommand;
import capy.cduels.command.DuelCommand;
import capy.cduels.command.DuelDenyCommand;
import capy.cduels.command.DuelsAdminCommand;
import capy.cduels.command.DuelsCommand;
import capy.cduels.data.ArenaRegionSnapshotService;
import capy.cduels.data.ArenaManager;
import capy.cduels.data.DuelStatsService;
import capy.cduels.data.KitManager;
import capy.cduels.data.MenuService;
import capy.cduels.data.MessageService;
import capy.cduels.data.PluginDataMigrator;
import capy.cduels.data.UpdateChecker;
import capy.cduels.duel.DuelManager;
import capy.cduels.gui.KitEditorListener;
import capy.cduels.gui.KitMenuListener;
import capy.cduels.listener.DuelMatchListener;
import capy.cduels.listener.DuelProtectionListener;
import capy.cduels.listener.SettingsChatInputListener;
import capy.cduels.placeholder.CDuelsExpansion;
import java.io.IOException;
import java.nio.file.Path;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.PluginCommand;
import org.bukkit.command.TabCompleter;
import org.bukkit.command.TabExecutor;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.java.JavaPlugin;

public class CDuels
extends JavaPlugin {
    private MessageService messageService;
    private MenuService menuService;
    private ArenaManager arenaManager;
    private ArenaRegionSnapshotService arenaRegionSnapshotService;
    private KitManager kitManager;
    private DuelManager duelManager;
    private DuelStatsService duelStatsService;
    private UpdateChecker updateChecker;
    private volatile boolean updateCheckEnabled;
    private volatile boolean updateCheckCompleted;
    private volatile boolean updateAvailable;
    private volatile String latestVersion;
    private volatile boolean leaderboardCommandEnabled;

    public void onEnable() {
        long startedAt = System.currentTimeMillis();
        Logger logger = this.getLogger();
        logger.info("==================================================");
        logger.info("CDuels v" + this.getDescription().getVersion() + " is starting...");
        logger.info("Server: " + Bukkit.getName() + " " + Bukkit.getVersion());
        logger.info("Java: " + System.getProperty("java.version"));
        logger.info("==================================================");
        logger.info("[Startup] Loading configuration and data files...");
        Path currentDataDirectory = this.getDataFolder().toPath();
        Path legacyDataDirectory = currentDataDirectory.resolveSibling("CDuels");
        try {
            PluginDataMigrator.migrate(legacyDataDirectory, currentDataDirectory, logger::warning);
        }
        catch (IOException exception) {
            logger.log(Level.SEVERE, "Unable to migrate data from the old CDuels folder. Plugin startup was stopped to protect existing data.", exception);
            this.getServer().getPluginManager().disablePlugin(this);
            return;
        }
        this.saveDefaultConfig();
        this.saveResource("messages.yml", false);
        this.saveResource("menu.yml", false);
        this.saveResource("arenas.yml", false);
        this.saveResource("kits.yml", false);
        this.saveResource("mysql.yml", false);
        try {
            PluginDataMigrator.removeEmptyLegacyDirectory(legacyDataDirectory, currentDataDirectory);
        }
        catch (IOException exception) {
            logger.log(Level.WARNING, "Unable to remove the empty legacy CDuels data folder.", exception);
        }
        this.arenaRegionSnapshotService = new ArenaRegionSnapshotService(this);
        this.arenaRegionSnapshotService.recoverPendingSnapshots();
        this.messageService = new MessageService(this);
        this.menuService = new MenuService(this);
        this.arenaManager = new ArenaManager(this);
        this.kitManager = new KitManager(this, this.menuService);
        this.duelStatsService = new DuelStatsService(this);
        this.duelStatsService.load();
        this.duelManager = new DuelManager(this, this.arenaManager, this.kitManager, this.messageService, this.menuService, this.duelStatsService, this.arenaRegionSnapshotService);
        this.updateChecker = new UpdateChecker(this);
        this.leaderboardCommandEnabled = this.getConfig().getBoolean("duel.leaderboard-command-enabled", true);
        int arenaCount = this.arenaManager.getArenas().size();
        int readyArenaCount = (int)this.arenaManager.getArenas().stream().filter(arena -> arena.getSpawnOne() != null && arena.getSpawnTwo() != null).count();
        int kitCount = this.kitManager.getKitNames().size();
        logger.info("[Startup] Loaded arenas: " + arenaCount + " (ready: " + readyArenaCount + ")");
        logger.info("[Startup] Loaded kits: " + kitCount);
        logger.info("[Startup] PlaceholderAPI present: " + this.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI"));
        logger.info("[Startup] Update-check enabled: " + this.getConfig().getBoolean("compatibility.update-check.enabled", true));
        logger.info("[Startup] Leaderboard commands enabled: " + this.leaderboardCommandEnabled + " (restart required to apply changes)");
        this.registerPlaceholderExpansion();
        this.startUpdateCheck();
        this.registerCommands();
        this.getServer().getPluginManager().registerEvents((Listener)new KitMenuListener(this, this.duelManager, this.kitManager, this.messageService), (Plugin)this);
        this.getServer().getPluginManager().registerEvents((Listener)new KitEditorListener(this.kitManager, this.messageService), (Plugin)this);
        this.getServer().getPluginManager().registerEvents((Listener)new SettingsChatInputListener(this, this.duelManager), (Plugin)this);
        this.getServer().getPluginManager().registerEvents((Listener)new DuelMatchListener(this, this.duelManager, this.messageService), (Plugin)this);
        this.getServer().getPluginManager().registerEvents((Listener)new DuelProtectionListener(this, this.duelManager), (Plugin)this);
        long elapsed = System.currentTimeMillis() - startedAt;
        logger.info("[Startup] Commands registered: /duel, /duels, /duelaccept, /dueldeny, /dueladmin, /duelsadmin");
        logger.info("[Startup] Listeners registered: kit-menu, kit-editor, settings-chat-input, duel-match, duel-protection");
        logger.info("[Startup] CDuels is ready in " + elapsed + "ms.");
        logger.info("==================================================");
    }

    public void onDisable() {
        this.getLogger().info("[Shutdown] Saving active duel and data state...");
        if (this.duelManager != null) {
            this.duelManager.shutdown();
        }
        if (this.arenaManager != null) {
            this.arenaManager.save();
        }
        if (this.kitManager != null) {
            this.kitManager.save();
        }
        if (this.duelStatsService != null) {
            this.duelStatsService.shutdown();
        }
        this.getLogger().info("[Shutdown] CDuels disabled cleanly.");
    }

    private void registerCommands() {
        this.register("duel", new DuelCommand(this, this.duelManager, this.kitManager, this.messageService));
        this.register("duels", new DuelsCommand(this, this.duelManager, this.messageService));
        this.register("duelaccept", new DuelAcceptCommand(this, this.duelManager, this.messageService));
        this.register("dueldeny", new DuelDenyCommand(this, this.duelManager, this.messageService));
        this.register("dueladmin", new DuelAdminCommand(this, this.arenaManager, this.kitManager, this.duelManager, this.messageService));
        this.register("duelsadmin", new DuelsAdminCommand(this, this.duelManager, this.messageService));
    }

    private void register(String name, TabExecutor executor) {
        PluginCommand command = this.getCommand(name);
        if (command == null) {
            this.getLogger().severe("Command '" + name + "' is missing from plugin.yml");
            return;
        }
        command.setExecutor((CommandExecutor)executor);
        command.setTabCompleter((TabCompleter)executor);
    }

    private void registerPlaceholderExpansion() {
        if (!this.getConfig().getBoolean("compatibility.placeholderapi", true)) {
            return;
        }
        if (!this.getServer().getPluginManager().isPluginEnabled("PlaceholderAPI")) {
            return;
        }
        new CDuelsExpansion(this).register();
    }

    private void startUpdateCheck() {
        this.updateCheckEnabled = this.getConfig().getBoolean("compatibility.update-check.enabled", true);
        this.updateCheckCompleted = false;
        this.updateAvailable = false;
        this.latestVersion = this.getDescription().getVersion();
        if (!this.updateCheckEnabled) {
            this.updateCheckCompleted = true;
            return;
        }
        this.updateChecker.check(result -> {
            this.updateCheckCompleted = true;
            if (!result.success()) {
                this.getLogger().warning("Update check failed: " + result.message());
                return;
            }
            this.latestVersion = result.latestVersion();
            this.updateAvailable = result.updateAvailable();
            if (this.updateAvailable) {
                this.getLogger().warning("A new CDuels version is available: " + this.latestVersion + " (current: " + this.getDescription().getVersion() + ")");
            }
        });
    }

    public MessageService messages() {
        return this.messageService;
    }

    public ArenaManager arenas() {
        return this.arenaManager;
    }

    public KitManager kits() {
        return this.kitManager;
    }

    public MenuService menus() {
        return this.menuService;
    }

    public DuelManager duels() {
        return this.duelManager;
    }

    public DuelStatsService stats() {
        return this.duelStatsService;
    }

    public boolean isUpdateCheckEnabled() {
        return this.updateCheckEnabled;
    }

    public boolean isUpdateCheckCompleted() {
        return this.updateCheckCompleted;
    }

    public boolean isUpdateAvailable() {
        return this.updateAvailable;
    }

    public String latestVersion() {
        return this.latestVersion == null ? this.getDescription().getVersion() : this.latestVersion;
    }

    public boolean isLeaderboardCommandEnabled() {
        return this.leaderboardCommandEnabled;
    }
}

