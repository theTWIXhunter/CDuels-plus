/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.OfflinePlayer
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package capy.cduels.command;

import capy.cduels.CDuels;
import capy.cduels.data.DuelHistoryEntry;
import capy.cduels.data.MessageService;
import capy.cduels.data.PlayerDuelStats;
import capy.cduels.duel.DuelManager;
import capy.cduels.duel.DuelSession;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class DuelsCommand
implements TabExecutor {
    private final CDuels plugin;
    private final DuelManager duelManager;
    private final MessageService messages;

    public DuelsCommand(CDuels plugin, DuelManager duelManager, MessageService messages) {
        this.plugin = plugin;
        this.duelManager = duelManager;
        this.messages = messages;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            this.messages.send(sender, "player-only", new String[0]);
            return true;
        }
        Player player = (Player)sender;
        if (!player.hasPermission("cduels.command.duels")) {
            this.messages.send((CommandSender)player, "no-permission", new String[0]);
            return true;
        }
        if (args.length == 0) {
            this.sendTextHelp(player);
            return true;
        }
        String subCommand = args[0].toLowerCase();
        if ("help".equals(subCommand)) {
            this.sendTextHelp(player);
            return true;
        }
        if ("lobby".equals(subCommand)) {
            this.duelManager.openDuelLobby(player);
            return true;
        }
        if ("list".equals(subCommand)) {
            int page = 1;
            if (args.length >= 2) {
                try {
                    page = Math.max(1, Integer.parseInt(args[1]));
                }
                catch (NumberFormatException exception) {
                    this.messages.send((CommandSender)player, "usage-duels", new String[0]);
                    return true;
                }
            }
            this.sendActiveDuelList(player, page);
            return true;
        }
        if ("top".equals(subCommand) || "leaderboard".equals(subCommand)) {
            if (!this.plugin.isLeaderboardCommandEnabled()) {
                this.messages.send((CommandSender)player, "duels-leaderboard-disabled", new String[0]);
                return true;
            }
            LeaderboardMetric metric = LeaderboardMetric.WINS;
            int page = 1;
            if (args.length >= 2 && (metric = this.parseMetric(args[1])) == null) {
                this.messages.send((CommandSender)player, "usage-duels-top", new String[0]);
                return true;
            }
            if (args.length >= 3) {
                try {
                    page = Math.max(1, Integer.parseInt(args[2]));
                }
                catch (NumberFormatException exception) {
                    this.messages.send((CommandSender)player, "usage-duels-top", new String[0]);
                    return true;
                }
            }
            this.sendLeaderboard(player, metric, page);
            return true;
        }
        if ("stats".equals(subCommand)) {
            Player target = player;
            if (args.length >= 2) {
                Player requested = Bukkit.getPlayerExact((String)args[1]);
                if (requested == null) {
                    this.messages.send((CommandSender)player, "player-not-found", new String[0]);
                    return true;
                }
                target = requested;
            }
            this.sendStats(player, target);
            return true;
        }
        if ("history".equals(subCommand)) {
            if (!player.hasPermission("cduels.command.duels.history")) {
                this.messages.send((CommandSender)player, "no-permission", new String[0]);
                return true;
            }
            if (args.length < 2) {
                this.messages.send((CommandSender)player, "usage-duels-history", new String[0]);
                return true;
            }
            Player target = Bukkit.getPlayerExact((String)args[1]);
            if (target == null) {
                this.messages.send((CommandSender)player, "player-not-found", new String[0]);
                return true;
            }
            int page = 1;
            if (args.length >= 3) {
                try {
                    page = Math.max(1, Integer.parseInt(args[2]));
                }
                catch (NumberFormatException exception) {
                    this.messages.send((CommandSender)player, "usage-duels-history", new String[0]);
                    return true;
                }
            }
            this.sendHistory(player, target, page);
            return true;
        }
        if ("cancel".equals(subCommand)) {
            if (args.length < 2) {
                this.messages.send((CommandSender)player, "usage-duels-cancel", new String[0]);
                return true;
            }
            this.duelManager.cancelOutgoingRequest(player, args[1]);
            return true;
        }
        if ("accept".equals(subCommand)) {
            if (!player.hasPermission("cduels.command.duelaccept")) {
                this.messages.send((CommandSender)player, "no-permission", new String[0]);
                return true;
            }
            this.duelManager.acceptRequest(player);
            return true;
        }
        if ("deny".equals(subCommand)) {
            if (!player.hasPermission("cduels.command.dueldeny")) {
                this.messages.send((CommandSender)player, "no-permission", new String[0]);
                return true;
            }
            this.duelManager.denyRequest(player);
            return true;
        }
        if ("spectate".equals(subCommand)) {
            if (!player.hasPermission("cduels.command.duel.spectate")) {
                this.messages.send((CommandSender)player, "no-permission", new String[0]);
                return true;
            }
            if (args.length < 2) {
                this.messages.send((CommandSender)player, "usage-duel-spectate", new String[0]);
                return true;
            }
            Player target = Bukkit.getPlayerExact((String)args[1]);
            if (target == null || !target.isOnline()) {
                this.messages.send((CommandSender)player, "spectate-no-match", new String[0]);
                return true;
            }
            this.duelManager.spectate(player, target);
            return true;
        }
        if ("stopspectate".equals(subCommand)) {
            if (!player.hasPermission("cduels.command.duel.stopspectate")) {
                this.messages.send((CommandSender)player, "no-permission", new String[0]);
                return true;
            }
            this.duelManager.stopSpectating(player);
            return true;
        }
        if ("leave".equals(subCommand)) {
            if (!player.hasPermission("cduels.command.duel.leave")) {
                this.messages.send((CommandSender)player, "no-permission", new String[0]);
                return true;
            }
            this.duelManager.leaveDuel(player);
            return true;
        }
        if ("viewkit".equals(subCommand)) {
            if (!player.hasPermission("cduels.command.duel.viewkit")) {
                this.messages.send((CommandSender)player, "no-permission", new String[0]);
                return true;
            }
            this.duelManager.openRequestedKit(player);
            return true;
        }
        if ("queue".equals(subCommand)) {
            if (args.length >= 2 && "leave".equalsIgnoreCase(args[1])) {
                this.duelManager.leaveQueue(player);
                return true;
            }
            this.duelManager.joinQueue(player);
            return true;
        }
        if ("rematch".equals(subCommand)) {
            this.duelManager.requestRematch(player);
            return true;
        }
        if ("toggle".equals(subCommand)) {
            this.duelManager.toggleDuelRequests(player);
            return true;
        }
        if ("ignore".equals(subCommand)) {
            if (args.length < 2) {
                this.messages.send((CommandSender)player, "usage-duels-ignore", new String[0]);
                return true;
            }
            this.duelManager.ignorePlayer(player, args[1]);
            return true;
        }
        this.messages.send((CommandSender)player, "usage-duels", new String[0]);
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            ArrayList<String> suggestions = new ArrayList<String>(List.of("help", "list", "lobby", "stats", "cancel", "accept", "deny", "spectate", "stopspectate", "leave", "viewkit", "queue", "rematch", "toggle", "ignore"));
            if (this.plugin.isLeaderboardCommandEnabled()) {
                suggestions.add("top");
                suggestions.add("leaderboard");
            }
            if (sender.hasPermission("cduels.command.duels.history")) {
                suggestions.add("history");
            }
            String input = args[0].toLowerCase();
            return suggestions.stream().filter(value -> value.toLowerCase().startsWith(input)).collect(Collectors.toList());
        }
        if (args.length == 2 && "spectate".equalsIgnoreCase(args[0])) {
            String input = args[1].toLowerCase();
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(value -> value.toLowerCase().startsWith(input)).toList();
        }
        if (args.length == 2 && "list".equalsIgnoreCase(args[0])) {
            String input = args[1].toLowerCase();
            return List.of("1", "2", "3").stream().filter(value -> value.startsWith(input)).toList();
        }
        if (args.length == 2 && ("top".equalsIgnoreCase(args[0]) || "leaderboard".equalsIgnoreCase(args[0]))) {
            String input = args[1].toLowerCase();
            return List.of("wins", "winrate", "damage", "elo").stream().filter(value -> value.startsWith(input)).toList();
        }
        if (args.length == 2 && ("stats".equalsIgnoreCase(args[0]) || "history".equalsIgnoreCase(args[0]) || "cancel".equalsIgnoreCase(args[0]))) {
            String input = args[1].toLowerCase();
            return Bukkit.getOnlinePlayers().stream().map(Player::getName).filter(value -> value.toLowerCase().startsWith(input)).toList();
        }
        if (args.length == 3 && ("top".equalsIgnoreCase(args[0]) || "leaderboard".equalsIgnoreCase(args[0]))) {
            String input = args[2].toLowerCase();
            return List.of("1", "2", "3").stream().filter(value -> value.startsWith(input)).toList();
        }
        if (args.length == 3 && "history".equalsIgnoreCase(args[0])) {
            String input = args[2].toLowerCase();
            return List.of("1", "2", "3").stream().filter(value -> value.startsWith(input)).toList();
        }
        return Collections.emptyList();
    }

    private void sendStats(Player viewer, Player target) {
        PlayerDuelStats stats = this.plugin.stats().stats(target.getUniqueId());
        this.messages.send((CommandSender)viewer, "duels-stats-header", "%player%", target.getName());
        this.messages.send((CommandSender)viewer, "duels-stats-battles", "%value%", String.valueOf(stats.getBattlesPlayed()));
        this.messages.send((CommandSender)viewer, "duels-stats-wins", "%value%", String.valueOf(stats.getWins()));
        this.messages.send((CommandSender)viewer, "duels-stats-losses", "%value%", String.valueOf(stats.getLosses()));
        this.messages.send((CommandSender)viewer, "duels-stats-winrate", "%value%", stats.winRatePercentText());
        this.messages.send((CommandSender)viewer, "duels-stats-damage-dealt", "%value%", this.plugin.stats().formatDouble(stats.getDamageDealt()));
        this.messages.send((CommandSender)viewer, "duels-stats-damage-taken", "%value%", this.plugin.stats().formatDouble(stats.getDamageTaken()));
        if (this.plugin.getConfig().getBoolean("duel.elo.enabled", true)) {
            this.messages.send((CommandSender)viewer, "duels-stats-elo", "%value%", String.valueOf(stats.getEloRating()));
        }
    }

    private void sendHistory(Player viewer, Player target, int requestedPage) {
        List<DuelHistoryEntry> history = this.plugin.stats().historyFor(target.getUniqueId());
        if (history.isEmpty()) {
            this.messages.send((CommandSender)viewer, "duels-history-empty", "%player%", target.getName());
            return;
        }
        int pageSize = Math.max(1, this.plugin.getConfig().getInt("admin.list-page-size", 8));
        int totalPages = Math.max(1, (int)Math.ceil((double)history.size() / (double)pageSize));
        int page = Math.max(1, Math.min(requestedPage, totalPages));
        int start = (page - 1) * pageSize;
        int end = Math.min(start + pageSize, history.size());
        SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US);
        this.messages.send((CommandSender)viewer, "duels-history-header", "%player%", target.getName(), "%page%", String.valueOf(page), "%pages%", String.valueOf(totalPages), "%count%", String.valueOf(history.size()));
        for (int index = start; index < end; ++index) {
            DuelHistoryEntry entry = history.get(index);
            boolean targetWon = target.getUniqueId().equals(entry.winnerId());
            UUID opponentId = targetWon ? entry.loserId() : entry.winnerId();
            OfflinePlayer offlineOpponent = Bukkit.getOfflinePlayer((UUID)opponentId);
            String opponent = offlineOpponent.getName() == null ? this.shortId(opponentId) : offlineOpponent.getName();
            String result = targetWon ? "WIN" : "LOSS";
            String damage = this.plugin.stats().formatDouble(targetWon ? entry.winnerDamageDealt() : entry.loserDamageDealt());
            this.messages.send((CommandSender)viewer, "duels-history-entry", "%index%", String.valueOf(index + 1), "%result%", result, "%opponent%", opponent, "%kit%", entry.kit(), "%arena%", entry.arena(), "%reason%", entry.reason(), "%date%", formatter.format(new Date(entry.timestamp())), "%damage%", damage);
        }
    }

    private void sendActiveDuelList(Player player, int requestedPage) {
        List<DuelSession> sessions = this.duelManager.getActiveSessions();
        if (sessions.isEmpty()) {
            this.messages.send((CommandSender)player, "duels-list-empty", new String[0]);
            return;
        }
        int pageSize = Math.max(1, this.plugin.getConfig().getInt("admin.list-page-size", 8));
        int totalPages = Math.max(1, (int)Math.ceil((double)sessions.size() / (double)pageSize));
        int page = Math.max(1, Math.min(requestedPage, totalPages));
        int start = (page - 1) * pageSize;
        int end = Math.min(start + pageSize, sessions.size());
        this.messages.send((CommandSender)player, "duels-list-header", "%page%", String.valueOf(page), "%pages%", String.valueOf(totalPages), "%count%", String.valueOf(sessions.size()));
        for (int index = start; index < end; ++index) {
            DuelSession session = sessions.get(index);
            String players = session.getPlayers().stream()
                .map(this::resolveName)
                .collect(Collectors.joining(", "));
            this.messages.send((CommandSender)player, "duels-list-entry", "%index%", String.valueOf(index + 1), "%players%", players, "%arena%", session.getArena() == null ? "unknown" : session.getArena().getName(), "%kit%", session.getKitName() == null ? "unknown" : session.getKitName());
        }
        this.messages.send((CommandSender)player, "duels-list-footer", "%page%", String.valueOf(page), "%pages%", String.valueOf(totalPages));
    }

    private void sendLeaderboard(Player player, LeaderboardMetric metric, int requestedPage) {
        List<PlayerDuelStats> full;
        int pageSize = Math.max(1, this.plugin.getConfig().getInt("duel.leaderboard-page-size", 10));
        int sampleSize = Math.max(pageSize * Math.max(1, requestedPage), pageSize);
        switch (metric.ordinal()) {
            default: {
                throw new IncompatibleClassChangeError();
            }
            case 0: {
                full = this.plugin.stats().topByWins(sampleSize);
                break;
            }
            case 1: {
                full = this.plugin.stats().topByWinRate(sampleSize);
                break;
            }
            case 2: {
                full = this.plugin.stats().topByDamage(sampleSize);
                break;
            }
            case 3: {
                List<PlayerDuelStats> list = full = this.plugin.stats().topByElo(sampleSize);
            }
        }
        if (full.isEmpty()) {
            this.messages.send((CommandSender)player, "duels-top-empty", new String[0]);
            return;
        }
        int totalPages = Math.max(1, (int)Math.ceil((double)full.size() / (double)pageSize));
        int page = Math.max(1, Math.min(requestedPage, totalPages));
        int start = (page - 1) * pageSize;
        int end = Math.min(start + pageSize, full.size());
        this.messages.send((CommandSender)player, "duels-top-header", "%metric%", this.metricLabel(metric), "%page%", String.valueOf(page), "%pages%", String.valueOf(totalPages));
        for (int index = start; index < end; ++index) {
            PlayerDuelStats entry = full.get(index);
            OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer((UUID)entry.getPlayerId());
            String name = offlinePlayer.getName() == null ? this.shortId(entry.getPlayerId()) : offlinePlayer.getName();
            this.messages.send((CommandSender)player, "duels-top-entry", "%rank%", String.valueOf(index + 1), "%player%", name, "%value%", this.metricValue(metric, entry));
        }
    }

    private String resolveName(UUID playerId) {
        DuelSession session = this.duelManager.getSession(playerId);
        if (session != null && session.isTestingPlayer(playerId)) {
            return "TESTING";
        }
        Player online = Bukkit.getPlayer((UUID)playerId);
        if (online != null) {
            return online.getName();
        }
        String value = playerId.toString();
        return value.length() > 8 ? value.substring(0, 8) : value;
    }

    private void sendTextHelp(Player player) {
        String author = this.plugin.getDescription().getAuthors().isEmpty() ? "unknown" : (String)this.plugin.getDescription().getAuthors().get(0);
        String version = this.plugin.getDescription().getVersion();
        String update = this.plugin.isUpdateCheckEnabled() ? (this.plugin.isUpdateCheckCompleted() ? (this.plugin.isUpdateAvailable() ? "New version: " + this.plugin.latestVersion() : "Up to date") : "Checking for updates...") : "Update check disabled";
        this.messages.send((CommandSender)player, "duels-help-header", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-author", "%author%", author);
        this.messages.send((CommandSender)player, "duels-help-version", "%version%", version);
        this.messages.send((CommandSender)player, "duels-help-update", "%update%", update);
        this.messages.send((CommandSender)player, "duels-help-command-duels", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-help", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-list", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-lobby", new String[0]);
        if (this.plugin.isLeaderboardCommandEnabled()) {
            this.messages.send((CommandSender)player, "duels-help-command-duels-top", new String[0]);
            this.messages.send((CommandSender)player, "duels-help-command-duels-leaderboard", new String[0]);
        }
        this.messages.send((CommandSender)player, "duels-help-command-duels-stats", new String[0]);
        if (player.hasPermission("cduels.command.duels.history")) {
            this.messages.send((CommandSender)player, "duels-help-command-duels-history", new String[0]);
        }
        this.messages.send((CommandSender)player, "duels-help-command-duels-cancel", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-spectate", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-leave", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-viewkit", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-accept", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duels-deny", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duel", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duelaccept", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-dueldeny", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-dueladmin", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-command-duelsadmin", new String[0]);
        this.messages.send((CommandSender)player, "duels-help-aliases", new String[0]);
    }

    private String shortId(UUID uuid) {
        String value = uuid.toString();
        return value.length() > 8 ? value.substring(0, 8) : value;
    }

    private LeaderboardMetric parseMetric(String input) {
        if (input == null) {
            return null;
        }
        return switch (input.toLowerCase()) {
            case "wins", "win" -> LeaderboardMetric.WINS;
            case "winrate", "wr", "win_rate" -> LeaderboardMetric.WINRATE;
            case "damage", "dmg" -> LeaderboardMetric.DAMAGE;
            case "elo", "rating", "mmr" -> LeaderboardMetric.ELO;
            default -> null;
        };
    }

    private String metricLabel(LeaderboardMetric metric) {
        return switch (metric.ordinal()) {
            default -> throw new IncompatibleClassChangeError();
            case 0 -> "Wins";
            case 1 -> "Winrate";
            case 2 -> "Damage";
            case 3 -> "ELO";
        };
    }

    private String metricValue(LeaderboardMetric metric, PlayerDuelStats stats) {
        return switch (metric.ordinal()) {
            default -> throw new IncompatibleClassChangeError();
            case 0 -> String.valueOf(stats.getWins());
            case 1 -> stats.winRatePercentText() + "%";
            case 2 -> this.plugin.stats().formatDouble(stats.getDamageDealt());
            case 3 -> String.valueOf(stats.getEloRating());
        };
    }

    private static enum LeaderboardMetric {
        WINS,
        WINRATE,
        DAMAGE,
        ELO;

    }
}

