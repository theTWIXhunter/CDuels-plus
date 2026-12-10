/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package capy.cduels.command;

import capy.cduels.CDuels;
import capy.cduels.data.KitManager;
import capy.cduels.data.MessageService;
import capy.cduels.duel.DuelManager;
import capy.cduels.duel.DuelRequest;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.bukkit.Bukkit;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class DuelCommand
implements TabExecutor {
    private final DuelManager duelManager;
    private final MessageService messages;

    public DuelCommand(CDuels plugin, DuelManager duelManager, KitManager kitManager, MessageService messages) {
        this.duelManager = duelManager;
        this.messages = messages;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            this.messages.send(sender, "player-only", new String[0]);
            return true;
        }
        Player player = (Player)sender;
        if (!player.hasPermission("cduels.command.duel")) {
            this.messages.send((CommandSender)player, "no-permission", new String[0]);
            return true;
        }
        if (args.length != 1) {
            this.messages.send((CommandSender)player, "usage-duel", new String[0]);
            return true;
        }
        Player target = Bukkit.getPlayerExact((String)args[0]);
        if (target == null || !target.isOnline()) {
            this.messages.send((CommandSender)player, "player-not-found", new String[0]);
            return true;
        }
        if (target.getUniqueId().equals(player.getUniqueId())) {
            this.messages.send((CommandSender)player, "self-duel", new String[0]);
            return true;
        }
        DuelRequest activeRequest = this.duelManager.getOutgoingRequest(player.getUniqueId());
        if (activeRequest != null) {
            this.messages.send((CommandSender)player, "request-already-active", "%player%", activeRequest.getTargetName());
            return true;
        }
        this.duelManager.openKitSelection(player, target);
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            ArrayList<String> names = new ArrayList<String>();
            for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
                names.add(onlinePlayer.getName());
            }
            String input = args[0].toLowerCase();
            return names.stream().filter(value -> value.toLowerCase().startsWith(input)).toList();
        }
        return Collections.emptyList();
    }
}

