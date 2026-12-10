/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  me.clip.placeholderapi.expansion.PlaceholderExpansion
 *  org.bukkit.entity.Player
 */
package capy.cduels.placeholder;

import capy.cduels.CDuels;
import capy.cduels.data.PlayerDuelStats;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

public class CDuelsExpansion
extends PlaceholderExpansion {
    private final CDuels plugin;
    private final String identifier;
    private static final String AUTHOR = "capybara_man69";
    private static final String VERSION = "1.2.0-beta";
    private static final Pattern TOP_PLACEHOLDER = Pattern.compile("^top_(\\d+)_(name|wins|won|lost|losses|rate)$");

    public CDuelsExpansion(CDuels plugin) {
        this(plugin, "cd");
    }

    public CDuelsExpansion(CDuels plugin, String identifier) {
        this.plugin = plugin;
        this.identifier = identifier;
    }

    public String getIdentifier() {
        return this.identifier;
    }

    public String getAuthor() {
        return AUTHOR;
    }

    public String getVersion() {
        return VERSION;
    }

    public boolean persist() {
        return true;
    }

    public String onPlaceholderRequest(Player player, String params) {
        String leaderboardValue = this.leaderboardValue(params);
        if (leaderboardValue != null) {
            return leaderboardValue;
        }
        String key;
        return switch (key = params.toLowerCase()) {
            case "arenas_avalible", "arenas_available", "free_arenas" -> String.valueOf(this.plugin.duels().getFreeArenaCount());
            case "arenas_unavalible", "arenas_unavailable", "busy_arenas" -> String.valueOf(this.plugin.arenas().getArenas().size() - this.plugin.duels().getFreeArenaCount());
            case "total_arenas" -> String.valueOf(this.plugin.arenas().getArenas().size());
            case "total_duels", "current_duels", "active_fights" -> String.valueOf(this.plugin.duels().getActiveDuelCount());
            case "dueling_users", "players_dueling", "users_dueling" -> String.valueOf(this.plugin.duels().getDuelingUserCount());
            case "total_kits" -> String.valueOf(this.plugin.kits().getKitNames().size());
            case "pending_requests" -> String.valueOf(this.plugin.duels().getPendingRequestCount());
            case "spectators" -> String.valueOf(this.plugin.duels().getSpectatorCount());
            case "wins", "player_wins", "stats_wins" -> String.valueOf(this.playerStats(player).getWins());
            case "losses", "player_losses", "stats_losses" -> String.valueOf(this.playerStats(player).getLosses());
            case "battles", "battles_played", "fights_played", "matches_played", "stats_battles" -> String.valueOf(this.playerStats(player).getBattlesPlayed());
            case "damage_dealt", "total_damage_dealt", "stats_damage_dealt" -> this.plugin.stats().formatDouble(this.playerStats(player).getDamageDealt());
            case "damage_taken", "total_damage_taken", "stats_damage_taken" -> this.plugin.stats().formatDouble(this.playerStats(player).getDamageTaken());
            case "winrate", "win_rate", "stats_winrate" -> this.playerStats(player).winRatePercentText();
            case "elo", "rating", "mmr", "stats_elo" -> String.valueOf(this.playerStats(player).getEloRating());
            case "queue_size", "queue_players" -> String.valueOf(this.plugin.duels().getQueueSize());
            case "kit_use", "kit_used", "current_kit" -> this.currentKit(player);
            case "oponent", "oponent_name", "opponent", "opponent_name" -> this.opponentName(player);
            case "oponent_health", "opponent_health" -> this.opponentHealth(player);
            case "health", "your_health", "self_health" -> this.selfHealth(player);
            case "in_duel", "is_dueling" -> String.valueOf(this.plugin.duels().getSession(player == null ? null : player.getUniqueId()) != null);
            case "free_arena", "available_arena" -> String.valueOf(this.plugin.duels().getFreeArenaCount());
            case "busy_arena", "unavailable_arena" -> String.valueOf(this.plugin.duels().getBusyArenaCount());
            case "pending_kit" -> this.pendingKit(player);
            default -> null;
        };
    }

    private String leaderboardValue(String params) {
        Matcher matcher = TOP_PLACEHOLDER.matcher(params.toLowerCase(Locale.ROOT));
        if (!matcher.matches()) {
            return null;
        }
        int rank;
        try {
            rank = Integer.parseInt(matcher.group(1));
        } catch (NumberFormatException exception) {
            return null;
        }
        if (rank < 1) {
            return null;
        }
        var topPlayers = this.plugin.stats().topByWins(rank);
        if (rank > topPlayers.size()) {
            return matcher.group(2).equals("name") ? "unknown" : "0";
        }
        PlayerDuelStats stats = topPlayers.get(rank - 1);
        return switch (matcher.group(2)) {
            case "name" -> this.playerName(stats.getPlayerId());
            case "wins", "won" -> String.valueOf(stats.getWins());
            case "lost", "losses" -> String.valueOf(stats.getLosses());
            case "rate" -> String.valueOf(Math.round(stats.winRatePercent()));
            default -> null;
        };
    }

    private String playerName(UUID playerId) {
        OfflinePlayer player = Bukkit.getOfflinePlayer(playerId);
        return player.getName() == null ? playerId.toString() : player.getName();
    }

    private String currentKit(Player player) {
        if (player == null) {
            return "";
        }
        if (this.plugin.duels().getSession(player.getUniqueId()) != null) {
            return this.plugin.duels().getSession(player.getUniqueId()).getKitName();
        }
        if (this.plugin.duels().getRequest(player.getUniqueId()) != null) {
            return this.plugin.duels().getRequest(player.getUniqueId()).getKitName();
        }
        return "";
    }

    private String opponentName(Player player) {
        if (player == null || this.plugin.duels().getSession(player.getUniqueId()) == null) {
            return "";
        }
        UUID opponentId = this.plugin.duels().getSession(player.getUniqueId()).other(player.getUniqueId());
        Player opponent = opponentId == null ? null : this.plugin.getServer().getPlayer(opponentId);
        return opponent == null ? "" : opponent.getName();
    }

    private String opponentHealth(Player player) {
        if (player == null || this.plugin.duels().getSession(player.getUniqueId()) == null) {
            return "0";
        }
        UUID opponentId = this.plugin.duels().getSession(player.getUniqueId()).other(player.getUniqueId());
        Player opponent = opponentId == null ? null : this.plugin.getServer().getPlayer(opponentId);
        return opponent == null ? "0" : String.format(Locale.US, "%.1f", opponent.getHealth());
    }

    private String selfHealth(Player player) {
        if (player == null) {
            return "0";
        }
        return String.format(Locale.US, "%.1f", player.getHealth());
    }

    private String pendingKit(Player player) {
        if (player == null || this.plugin.duels().getRequest(player.getUniqueId()) == null) {
            return "";
        }
        return this.plugin.duels().getRequest(player.getUniqueId()).getKitName();
    }

    private PlayerDuelStats playerStats(Player player) {
        if (player == null) {
            return new PlayerDuelStats(new UUID(0L, 0L));
        }
        return this.plugin.stats().stats(player.getUniqueId());
    }
}

