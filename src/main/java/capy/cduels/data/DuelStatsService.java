/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.configuration.ConfigurationSection
 *  org.bukkit.configuration.file.YamlConfiguration
 *  org.bukkit.plugin.java.JavaPlugin
 */
package capy.cduels.data;

import capy.cduels.data.DuelHistoryEntry;
import capy.cduels.data.PlayerDuelStats;
import capy.cduels.util.DuelEloUtil;
import java.io.File;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.function.ToDoubleFunction;
import java.util.logging.Level;
import java.util.stream.Collectors;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public class DuelStatsService {
    private final JavaPlugin plugin;
    private final File dataFile;
    private final File mysqlFile;
    private final Map<UUID, PlayerDuelStats> statsByPlayer = new LinkedHashMap<UUID, PlayerDuelStats>();
    private final List<DuelHistoryEntry> history = new ArrayList<DuelHistoryEntry>();
    private Connection mysqlConnection;
    private boolean mysqlEnabled;
    private String mysqlTablePrefix;

    public DuelStatsService(JavaPlugin plugin) {
        this.plugin = plugin;
        this.dataFile = new File(plugin.getDataFolder(), "duel-data.yml");
        this.mysqlFile = new File(plugin.getDataFolder(), "mysql.yml");
    }

    public void load() {
        this.statsByPlayer.clear();
        this.history.clear();
        YamlConfiguration mysql = YamlConfiguration.loadConfiguration((File)this.mysqlFile);
        this.mysqlEnabled = mysql.getBoolean("mysql.enabled", false);
        this.mysqlTablePrefix = mysql.getString("mysql.table-prefix", "cduels_");
        if (this.mysqlEnabled && this.connectMySql(mysql)) {
            try {
                this.createMysqlTables();
                this.loadFromMysql();
                this.plugin.getLogger().info("[Stats] Loaded duel stats and history from MySQL.");
                return;
            }
            catch (SQLException exception) {
                this.plugin.getLogger().log(Level.WARNING, "[Stats] Failed loading from MySQL, falling back to duel-data.yml.", exception);
                this.closeMysql();
            }
        }
        this.loadFromYaml();
        this.plugin.getLogger().info("[Stats] Loaded duel stats and history from duel-data.yml.");
    }

    public void shutdown() {
        this.save();
        this.closeMysql();
    }

    public synchronized void save() {
        if (this.mysqlConnection != null) {
            this.saveAllToMysql();
            return;
        }
        this.saveToYaml();
    }

    public synchronized PlayerDuelStats stats(UUID playerId) {
        if (playerId == null) {
            return new PlayerDuelStats(new UUID(0L, 0L));
        }
        return this.statsByPlayer.computeIfAbsent(playerId, PlayerDuelStats::new);
    }

    public synchronized void recordMatch(UUID winnerId, UUID loserId, String kit, String arena, String reason, double winnerDamageDealt, double winnerDamageTaken, double loserDamageDealt, double loserDamageTaken) {
        if (winnerId == null || loserId == null) {
            return;
        }
        PlayerDuelStats winnerStats = this.stats(winnerId);
        PlayerDuelStats loserStats = this.stats(loserId);
        winnerStats.addWin(winnerDamageDealt, winnerDamageTaken);
        loserStats.addLoss(loserDamageDealt, loserDamageTaken);
        if (this.plugin.getConfig().getBoolean("duel.elo.enabled", true)) {
            this.applyElo(winnerStats, loserStats);
        }
        DuelHistoryEntry entry = new DuelHistoryEntry(System.currentTimeMillis(), winnerId, loserId, this.safe(kit), this.safe(arena), this.safe(reason), Math.max(0.0, winnerDamageDealt), Math.max(0.0, loserDamageDealt));
        this.history.add(0, entry);
        int maxHistory = Math.max(20, this.plugin.getConfig().getInt("duel.history-max-records", 500));
        while (this.history.size() > maxHistory) {
            this.history.remove(this.history.size() - 1);
        }
        if (this.mysqlConnection != null) {
            this.persistStatsRow(winnerStats);
            this.persistStatsRow(loserStats);
            this.persistHistoryRow(entry);
            this.pruneMysqlHistory(maxHistory);
            return;
        }
        this.saveToYaml();
    }

    public synchronized void recordFreeForAll(UUID winnerId, List<UUID> loserIds, String kit, String arena,
        String reason, ToDoubleFunction<UUID> damageDealt, ToDoubleFunction<UUID> damageTaken) {
        if (winnerId == null || loserIds == null || loserIds.isEmpty()) {
            return;
        }
        PlayerDuelStats winnerStats = this.stats(winnerId);
        winnerStats.addWin(damageDealt.applyAsDouble(winnerId), damageTaken.applyAsDouble(winnerId));
        List<DuelHistoryEntry> entries = new ArrayList<>();
        for (UUID loserId : loserIds) {
            if (loserId == null || loserId.equals(winnerId)) {
                continue;
            }
            PlayerDuelStats loserStats = this.stats(loserId);
            loserStats.addLoss(damageDealt.applyAsDouble(loserId), damageTaken.applyAsDouble(loserId));
            if (this.plugin.getConfig().getBoolean("duel.elo.enabled", true)) {
                this.applyElo(winnerStats, loserStats);
            }
            entries.add(new DuelHistoryEntry(
                System.currentTimeMillis(), winnerId, loserId, this.safe(kit), this.safe(arena),
                this.safe(reason), Math.max(0.0, damageDealt.applyAsDouble(winnerId)),
                Math.max(0.0, damageDealt.applyAsDouble(loserId))
            ));
        }
        this.history.addAll(0, entries);
        int maxHistory = Math.max(20, this.plugin.getConfig().getInt("duel.history-max-records", 500));
        while (this.history.size() > maxHistory) {
            this.history.remove(this.history.size() - 1);
        }
        if (this.mysqlConnection != null) {
            this.persistStatsRow(winnerStats);
            for (UUID loserId : loserIds) {
                if (loserId != null && !loserId.equals(winnerId)) {
                    this.persistStatsRow(this.stats(loserId));
                }
            }
            for (DuelHistoryEntry entry : entries) {
                this.persistHistoryRow(entry);
            }
            this.pruneMysqlHistory(maxHistory);
            return;
        }
        this.saveToYaml();
    }

    private void applyElo(PlayerDuelStats winnerStats, PlayerDuelStats loserStats) {
        int kFactor = Math.max(1, this.plugin.getConfig().getInt("duel.elo.k-factor", 32));
        DuelEloUtil.EloResult result = DuelEloUtil.calculate(winnerStats.getEloRating(), loserStats.getEloRating(), kFactor);
        winnerStats.setEloRating(result.winnerRating());
        loserStats.setEloRating(result.loserRating());
    }

    public DuelEloUtil.EloResult previewEloChange(UUID winnerId, UUID loserId) {
        PlayerDuelStats winnerStats = this.stats(winnerId);
        PlayerDuelStats loserStats = this.stats(loserId);
        int kFactor = Math.max(1, this.plugin.getConfig().getInt("duel.elo.k-factor", 32));
        return DuelEloUtil.calculate(winnerStats.getEloRating(), loserStats.getEloRating(), kFactor);
    }

    public synchronized List<DuelHistoryEntry> history() {
        return List.copyOf(this.history);
    }

    public synchronized List<DuelHistoryEntry> historyFor(UUID playerId) {
        if (playerId == null) {
            return List.of();
        }
        return this.history.stream().filter(entry -> playerId.equals(entry.winnerId()) || playerId.equals(entry.loserId())).collect(Collectors.toList());
    }

    public synchronized String formatDouble(double value) {
        return String.format(Locale.US, "%.2f", Math.max(0.0, value));
    }

    public synchronized List<PlayerDuelStats> topByWins(int limit) {
        int safeLimit = Math.max(1, limit);
        return this.statsByPlayer.values().stream()
            .filter(stats -> stats.getBattlesPlayed() > 0L)
            .sorted(Comparator.comparingLong(PlayerDuelStats::getWins).reversed())
            .limit(safeLimit)
            .collect(Collectors.toList());
    }

    public synchronized List<PlayerDuelStats> topByWinRate(int limit) {
        int safeLimit = Math.max(1, limit);
        return this.statsByPlayer.values().stream().filter(stats -> stats.getBattlesPlayed() > 0L).sorted(Comparator.comparingDouble(PlayerDuelStats::winRatePercent).reversed().thenComparingLong(PlayerDuelStats::getWins).reversed()).limit(safeLimit).collect(Collectors.toList());
    }

    public synchronized List<PlayerDuelStats> topByDamage(int limit) {
        int safeLimit = Math.max(1, limit);
        return this.statsByPlayer.values().stream().sorted(Comparator.comparingDouble(PlayerDuelStats::getDamageDealt).reversed()).limit(safeLimit).collect(Collectors.toList());
    }

    public synchronized List<PlayerDuelStats> topByElo(int limit) {
        int safeLimit = Math.max(1, limit);
        return this.statsByPlayer.values().stream().sorted(Comparator.comparingInt(PlayerDuelStats::getEloRating).reversed()).limit(safeLimit).collect(Collectors.toList());
    }

    private void loadFromYaml() {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration((File)this.dataFile);
        ConfigurationSection statsSection = yaml.getConfigurationSection("stats");
        if (statsSection != null) {
            for (String key : statsSection.getKeys(false)) {
                UUID playerId;
                try {
                    playerId = UUID.fromString(key);
                }
                catch (IllegalArgumentException exception) {
                    continue;
                }
                ConfigurationSection section = statsSection.getConfigurationSection(key);
                if (section == null) continue;
                PlayerDuelStats stats = new PlayerDuelStats(playerId);
                stats.setBattlesPlayed(section.getLong("battles-played", 0L));
                stats.setWins(section.getLong("wins", 0L));
                stats.setLosses(section.getLong("losses", 0L));
                stats.setDamageDealt(section.getDouble("damage-dealt", 0.0));
                stats.setDamageTaken(section.getDouble("damage-taken", 0.0));
                stats.setEloRating(section.getInt("elo", 1000));
                this.statsByPlayer.put(playerId, stats);
            }
        }
        List<Map<?, ?>> rows = yaml.getMapList("history");
        for (Map<?, ?> row : rows) {
            try {
                UUID winner = UUID.fromString(this.rowValue(row, "winner", ""));
                UUID loser = UUID.fromString(this.rowValue(row, "loser", ""));
                long timestamp = Long.parseLong(this.rowValue(row, "timestamp", "0"));
                String kit = this.safe(this.rowValue(row, "kit", "unknown"));
                String arena = this.safe(this.rowValue(row, "arena", "unknown"));
                String reason = this.safe(this.rowValue(row, "reason", "unknown"));
                double winnerDamage = Double.parseDouble(this.rowValue(row, "winner-damage", "0.0"));
                double loserDamage = Double.parseDouble(this.rowValue(row, "loser-damage", "0.0"));
                this.history.add(new DuelHistoryEntry(timestamp, winner, loser, kit, arena, reason, winnerDamage, loserDamage));
            }
            catch (Exception exception) {}
        }
    }

    private String rowValue(Map<?, ?> row, String key, String fallback) {
        if (row == null || key == null || !row.containsKey(key)) {
            return fallback;
        }
        Object value = row.get(key);
        return value == null ? fallback : String.valueOf(value);
    }

    private void saveToYaml() {
        YamlConfiguration yaml = new YamlConfiguration();
        for (Map.Entry<UUID, PlayerDuelStats> entry : this.statsByPlayer.entrySet()) {
            String path = "stats." + String.valueOf(entry.getKey());
            PlayerDuelStats stats = entry.getValue();
            yaml.set(path + ".battles-played", (Object)stats.getBattlesPlayed());
            yaml.set(path + ".wins", (Object)stats.getWins());
            yaml.set(path + ".losses", (Object)stats.getLosses());
            yaml.set(path + ".damage-dealt", (Object)stats.getDamageDealt());
            yaml.set(path + ".damage-taken", (Object)stats.getDamageTaken());
            yaml.set(path + ".elo", (Object)stats.getEloRating());
        }
        ArrayList rows = new ArrayList();
        for (DuelHistoryEntry entry : this.history) {
            LinkedHashMap<String, Object> row = new LinkedHashMap<String, Object>();
            row.put("timestamp", entry.timestamp());
            row.put("winner", entry.winnerId().toString());
            row.put("loser", entry.loserId().toString());
            row.put("kit", entry.kit());
            row.put("arena", entry.arena());
            row.put("reason", entry.reason());
            row.put("winner-damage", entry.winnerDamageDealt());
            row.put("loser-damage", entry.loserDamageDealt());
            rows.add(row);
        }
        yaml.set("history", rows);
        try {
            yaml.save(this.dataFile);
        }
        catch (IOException iOException) {
            this.plugin.getLogger().log(Level.WARNING, "[Stats] Failed to save duel-data.yml", iOException);
        }
    }

    private boolean connectMySql(YamlConfiguration mysql) {
        String host = mysql.getString("mysql.host", "127.0.0.1");
        int port = mysql.getInt("mysql.port", 3306);
        String database = mysql.getString("mysql.database", "cduels");
        String username = mysql.getString("mysql.username", "root");
        String password = mysql.getString("mysql.password", "");
        boolean ssl = mysql.getBoolean("mysql.ssl", false);
        String url = "jdbc:mysql://" + host + ":" + port + "/" + database + "?useSSL=" + ssl + "&allowPublicKeyRetrieval=true&serverTimezone=UTC";
        try {
            this.mysqlConnection = DriverManager.getConnection(url, username, password);
            return true;
        }
        catch (SQLException exception) {
            this.plugin.getLogger().log(Level.WARNING, "[Stats] Unable to connect to MySQL.", exception);
            this.mysqlConnection = null;
            return false;
        }
    }

    private void createMysqlTables() throws SQLException {
        String statsTable = this.mysqlTablePrefix + "player_stats";
        String historyTable = this.mysqlTablePrefix + "duel_history";
        try (Statement statement = this.mysqlConnection.createStatement();){
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + statsTable + "` (`player_uuid` VARCHAR(36) PRIMARY KEY,`battles_played` BIGINT NOT NULL DEFAULT 0,`wins` BIGINT NOT NULL DEFAULT 0,`losses` BIGINT NOT NULL DEFAULT 0,`damage_dealt` DOUBLE NOT NULL DEFAULT 0,`damage_taken` DOUBLE NOT NULL DEFAULT 0,`elo_rating` INT NOT NULL DEFAULT 1000)");
            try {
                statement.executeUpdate("ALTER TABLE `" + statsTable + "` ADD COLUMN `elo_rating` INT NOT NULL DEFAULT 1000");
            }
            catch (SQLException sQLException) {
                // empty catch block
            }
            statement.executeUpdate("CREATE TABLE IF NOT EXISTS `" + historyTable + "` (`id` BIGINT AUTO_INCREMENT PRIMARY KEY,`timestamp` BIGINT NOT NULL,`winner_uuid` VARCHAR(36) NOT NULL,`loser_uuid` VARCHAR(36) NOT NULL,`kit` VARCHAR(64) NOT NULL,`arena` VARCHAR(64) NOT NULL,`reason` VARCHAR(64) NOT NULL,`winner_damage` DOUBLE NOT NULL DEFAULT 0,`loser_damage` DOUBLE NOT NULL DEFAULT 0)");
        }
    }

    private void loadFromMysql() throws SQLException {
        this.statsByPlayer.clear();
        this.history.clear();
        String statsTable = this.mysqlTablePrefix + "player_stats";
        String historyTable = this.mysqlTablePrefix + "duel_history";
        try (Statement statement = this.mysqlConnection.createStatement();
             ResultSet rs = statement.executeQuery("SELECT player_uuid, battles_played, wins, losses, damage_dealt, damage_taken, elo_rating FROM `" + statsTable + "`");){
            while (rs.next()) {
                UUID playerId;
                try {
                    playerId = UUID.fromString(rs.getString("player_uuid"));
                }
                catch (IllegalArgumentException exception) {
                    continue;
                }
                PlayerDuelStats stats = new PlayerDuelStats(playerId);
                stats.setBattlesPlayed(rs.getLong("battles_played"));
                stats.setWins(rs.getLong("wins"));
                stats.setLosses(rs.getLong("losses"));
                stats.setDamageDealt(rs.getDouble("damage_dealt"));
                stats.setDamageTaken(rs.getDouble("damage_taken"));
                try {
                    stats.setEloRating(rs.getInt("elo_rating"));
                }
                catch (SQLException ignored) {
                    stats.setEloRating(1000);
                }
                this.statsByPlayer.put(playerId, stats);
            }
        }
        int maxHistory = Math.max(20, this.plugin.getConfig().getInt("duel.history-max-records", 500));
        try (PreparedStatement statement = this.mysqlConnection.prepareStatement("SELECT timestamp, winner_uuid, loser_uuid, kit, arena, reason, winner_damage, loser_damage FROM `" + historyTable + "` ORDER BY id DESC LIMIT ?");){
            statement.setInt(1, maxHistory);
            try (ResultSet rs = statement.executeQuery();){
                while (rs.next()) {
                    UUID loser;
                    UUID winner;
                    try {
                        winner = UUID.fromString(rs.getString("winner_uuid"));
                        loser = UUID.fromString(rs.getString("loser_uuid"));
                    }
                    catch (IllegalArgumentException exception) {
                        continue;
                    }
                    this.history.add(new DuelHistoryEntry(rs.getLong("timestamp"), winner, loser, this.safe(rs.getString("kit")), this.safe(rs.getString("arena")), this.safe(rs.getString("reason")), rs.getDouble("winner_damage"), rs.getDouble("loser_damage")));
                }
            }
        }
    }

    private void saveAllToMysql() {
        for (PlayerDuelStats stats : this.statsByPlayer.values()) {
            this.persistStatsRow(stats);
        }
        try {
            String historyTable = this.mysqlTablePrefix + "duel_history";
            try (Statement statement = this.mysqlConnection.createStatement();){
                statement.executeUpdate("DELETE FROM `" + historyTable + "`");
            }
            for (DuelHistoryEntry entry : this.history) {
                this.persistHistoryRow(entry);
            }
        }
        catch (SQLException exception) {
            this.plugin.getLogger().log(Level.WARNING, "[Stats] Failed to sync duel history to MySQL.", exception);
        }
    }

    private void persistStatsRow(PlayerDuelStats stats) {
        if (this.mysqlConnection == null || stats == null) {
            return;
        }
        String table = this.mysqlTablePrefix + "player_stats";
        String sql = "INSERT INTO `" + table + "` (player_uuid, battles_played, wins, losses, damage_dealt, damage_taken, elo_rating) VALUES (?, ?, ?, ?, ?, ?, ?) ON DUPLICATE KEY UPDATE battles_played=VALUES(battles_played), wins=VALUES(wins), losses=VALUES(losses), damage_dealt=VALUES(damage_dealt), damage_taken=VALUES(damage_taken), elo_rating=VALUES(elo_rating)";
        try (PreparedStatement statement = this.mysqlConnection.prepareStatement(sql);){
            statement.setString(1, stats.getPlayerId().toString());
            statement.setLong(2, stats.getBattlesPlayed());
            statement.setLong(3, stats.getWins());
            statement.setLong(4, stats.getLosses());
            statement.setDouble(5, stats.getDamageDealt());
            statement.setDouble(6, stats.getDamageTaken());
            statement.setInt(7, stats.getEloRating());
            statement.executeUpdate();
        }
        catch (SQLException exception) {
            this.plugin.getLogger().log(Level.WARNING, "[Stats] Failed persisting player stats to MySQL.", exception);
        }
    }

    private void persistHistoryRow(DuelHistoryEntry entry) {
        if (this.mysqlConnection == null || entry == null) {
            return;
        }
        String table = this.mysqlTablePrefix + "duel_history";
        String sql = "INSERT INTO `" + table + "` (timestamp, winner_uuid, loser_uuid, kit, arena, reason, winner_damage, loser_damage) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        try (PreparedStatement statement = this.mysqlConnection.prepareStatement(sql);){
            statement.setLong(1, entry.timestamp());
            statement.setString(2, entry.winnerId().toString());
            statement.setString(3, entry.loserId().toString());
            statement.setString(4, this.safe(entry.kit()));
            statement.setString(5, this.safe(entry.arena()));
            statement.setString(6, this.safe(entry.reason()));
            statement.setDouble(7, entry.winnerDamageDealt());
            statement.setDouble(8, entry.loserDamageDealt());
            statement.executeUpdate();
        }
        catch (SQLException exception) {
            this.plugin.getLogger().log(Level.WARNING, "[Stats] Failed persisting duel history row to MySQL.", exception);
        }
    }

    private void pruneMysqlHistory(int maxHistory) {
        if (this.mysqlConnection == null) {
            return;
        }
        String table = this.mysqlTablePrefix + "duel_history";
        String sql = "DELETE FROM `" + table + "` WHERE id NOT IN (SELECT id FROM (SELECT id FROM `" + table + "` ORDER BY id DESC LIMIT ?) AS keep_rows)";
        try (PreparedStatement statement = this.mysqlConnection.prepareStatement(sql);){
            statement.setInt(1, maxHistory);
            statement.executeUpdate();
        }
        catch (SQLException exception) {
            this.plugin.getLogger().log(Level.WARNING, "[Stats] Failed pruning MySQL duel history.", exception);
        }
    }

    private void closeMysql() {
        if (this.mysqlConnection == null) {
            return;
        }
        try {
            this.mysqlConnection.close();
        }
        catch (SQLException exception) {
            this.plugin.getLogger().log(Level.WARNING, "[Stats] Failed closing MySQL connection.", exception);
        }
        finally {
            this.mysqlConnection = null;
        }
    }

    private String safe(String value) {
        if (value == null || value.isBlank()) {
            return "unknown";
        }
        return value;
    }
}

