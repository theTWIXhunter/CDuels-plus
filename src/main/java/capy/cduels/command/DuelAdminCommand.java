/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Location
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package capy.cduels.command;

import capy.cduels.CDuels;
import capy.cduels.data.Arena;
import capy.cduels.data.ArenaManager;
import capy.cduels.data.KitManager;
import capy.cduels.data.MessageService;
import capy.cduels.duel.DuelManager;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class DuelAdminCommand
implements TabExecutor {
    private final CDuels plugin;
    private final ArenaManager arenaManager;
    private final KitManager kitManager;
    private final DuelManager duelManager;
    private final MessageService messages;

    public DuelAdminCommand(CDuels plugin, ArenaManager arenaManager, KitManager kitManager, DuelManager duelManager, MessageService messages) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.kitManager = kitManager;
        this.duelManager = duelManager;
        this.messages = messages;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            this.messages.send(sender, "player-only", new String[0]);
            return true;
        }
        Player player = (Player)sender;
        if (!player.hasPermission("cduels.admin") && !player.hasPermission("cduels.command.dueladmin")) {
            this.messages.send((CommandSender)player, "no-permission", new String[0]);
            return true;
        }
        if (args.length == 0) {
            this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
            return true;
        }
        switch (args[0].toLowerCase()) {
            case "create": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                this.arenaManager.createArena(args[1], player.getWorld());
                this.messages.send((CommandSender)player, "arena-created", "%arena%", args[1]);
                break;
            }
            case "list": {
                this.messages.send((CommandSender)player, "arena-list-header", new String[0]);
                if (this.arenaManager.getArenas().isEmpty()) {
                    this.messages.send((CommandSender)player, "no-arenas", new String[0]);
                    return true;
                }
                for (Arena arena : this.arenaManager.getArenas()) {
                    String status = arena.isDisabled()
                        ? "disabled for maintenance"
                        : (arena.isReady() ? "ready" : "incomplete");
                    player.sendMessage(" - " + arena.getName() + " [" + status + "]");
                }
                break;
            }
            case "disable":
            case "enable": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                boolean disabled = "disable".equalsIgnoreCase(args[0]);
                if (!this.arenaManager.setDisabled(args[1], disabled)) {
                    this.messages.send((CommandSender)player, "arena-not-found", new String[0]);
                    return true;
                }
                this.messages.send((CommandSender)player, disabled ? "arena-disabled" : "arena-enabled", "%arena%", args[1]);
                break;
            }
            case "edit": {
                if (args.length < 3) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                Arena arena = this.arenaManager.getArena(args[1]);
                if (arena == null) {
                    this.messages.send((CommandSender)player, "arena-not-found", new String[0]);
                    return true;
                }
                if ("playerspawn".equalsIgnoreCase(args[2])) {
                    if (args.length < 4) {
                        this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                        return true;
                    }
                    int spawnNumber;
                    try {
                        spawnNumber = Integer.parseInt(args[3]);
                    } catch (NumberFormatException exception) {
                        this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                        return true;
                    }
                    if (spawnNumber != 1 && spawnNumber != 2) {
                        this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                        return true;
                    }
                    this.arenaManager.updateSpawn(arena.getName(), spawnNumber, player.getLocation());
                    this.messages.send((CommandSender)player, "arena-updated", "%arena%", arena.getName(), "%spawn%", String.valueOf(spawnNumber));
                } else if ("corner".equalsIgnoreCase(args[2])) {
                    if (args.length < 4 || (!"1".equals(args[3]) && !"2".equals(args[3]))) {
                        this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                        return true;
                    }
                    int cornerNumber = Integer.parseInt(args[3]);
                    if (!this.arenaManager.updateRegionCorner(arena.getName(), cornerNumber, player.getLocation())) {
                        this.messages.send((CommandSender)player, "arena-region-corner-world-mismatch", "%arena%", arena.getName());
                        return true;
                    }
                    this.messages.send((CommandSender)player, "arena-region-corner-updated", "%arena%", arena.getName(), "%corner%", String.valueOf(cornerNumber));
                } else {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                break;
            }
            case "remove": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                if (this.arenaManager.removeArena(args[1])) {
                    this.messages.send((CommandSender)player, "arena-removed", "%arena%", args[1]);
                    break;
                }
                this.messages.send((CommandSender)player, "arena-not-found", new String[0]);
                break;
            }
            case "kitcreate": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                if (!this.kitManager.openCreateEditor(player, args[1])) break;
                this.messages.send((CommandSender)player, "kit-editor-layout-hint", new String[0]);
                break;
            }
            case "kitedit": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                if (!this.kitManager.openEditEditor(player, args[1])) {
                    this.messages.send((CommandSender)player, "kit-not-found", new String[0]);
                    break;
                }
                this.messages.send((CommandSender)player, "kit-editor-layout-hint", new String[0]);
                break;
            }
            case "kitremove": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                if (this.kitManager.removeKit(args[1])) {
                    this.messages.send((CommandSender)player, "kit-removed", "%kit%", args[1]);
                    break;
                }
                this.messages.send((CommandSender)player, "kit-not-found", new String[0]);
                break;
            }
            case "reload": {
                if (!player.hasPermission("cduels.admin.reload")) {
                    this.messages.send((CommandSender)player, "no-permission", new String[0]);
                    return true;
                }
                this.duelManager.reloadAll();
                this.plugin.stats().load();
                this.messages.send((CommandSender)player, "reloaded", new String[0]);
                this.messages.send((CommandSender)player, "restart-required-settings-note", new String[0]);
                break;
            }
            case "settings": {
                this.duelManager.openSettingsMenu(player);
                break;
            }
            case "forceend": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin-forceend", new String[0]);
                    return true;
                }
                this.duelManager.forceEndDuel(player, args[1]);
                break;
            }
            case "testhooks": {
                String phase = args.length >= 2 ? args[1] : "end";
                String arenaName = args.length >= 3 ? args[2] : "";
                this.duelManager.testCommandHooks(player, phase, arenaName);
                break;
            }
            case "testduel": {
                if (args.length < 2) {
                    this.messages.send((CommandSender)player, "usage-dueladmin", new String[0]);
                    return true;
                }
                this.duelManager.startTestMatch(player, args[1], args.length >= 3 ? args[2] : null);
                break;
            }
            default: {
                this.messages.send((CommandSender)player, "unknown-command", new String[0]);
            }
        }
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            String input = args[0].toLowerCase();
            return List.of("create", "list", "edit", "remove", "disable", "enable", "kitcreate", "kitedit", "kitremove", "reload", "settings", "forceend", "testhooks", "testduel").stream().filter(value -> value.startsWith(input)).toList();
        }
        if (args.length == 2 && ("edit".equalsIgnoreCase(args[0]) || "remove".equalsIgnoreCase(args[0])
            || "disable".equalsIgnoreCase(args[0]) || "enable".equalsIgnoreCase(args[0]))) {
            String input = args[1].toLowerCase();
            return this.arenaManager.getArenaNames().stream().filter(value -> value.toLowerCase().startsWith(input)).toList();
        }
        if (args.length == 2 && ("kitedit".equalsIgnoreCase(args[0]) || "kitremove".equalsIgnoreCase(args[0]))) {
            String input = args[1].toLowerCase();
            return this.kitManager.getKitNames().stream().filter(value -> value.toLowerCase().startsWith(input)).toList();
        }
        if (args.length == 2 && "testduel".equalsIgnoreCase(args[0])) {
            String input = args[1].toLowerCase();
            return this.kitManager.getKitNames().stream().filter(value -> value.toLowerCase().startsWith(input)).toList();
        }
        if (args.length == 3 && "testduel".equalsIgnoreCase(args[0])) {
            String input = args[2].toLowerCase();
            return this.arenaManager.getArenaNames().stream().filter(value -> value.toLowerCase().startsWith(input)).toList();
        }
        if (args.length == 3 && "edit".equalsIgnoreCase(args[0])) {
            return List.of("playerspawn", "corner");
        }
        if (args.length == 4 && "edit".equalsIgnoreCase(args[0]) && ("playerspawn".equalsIgnoreCase(args[2]) || "corner".equalsIgnoreCase(args[2]))) {
            return List.of("1", "2");
        }
        return Collections.emptyList();
    }
}

