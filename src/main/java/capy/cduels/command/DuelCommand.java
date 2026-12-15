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
        if (args.length < 1) {
            this.messages.send((CommandSender)player, "usage-duel", new String[0]);
            return true;
        }
        ArrayList<Player> targets = new ArrayList<>();
        for (String targetName : args) {
            Player target = Bukkit.getPlayerExact(targetName);
            if (target == null || !target.isOnline()) {
                this.messages.send((CommandSender)player, "player-not-found", new String[0]);
                return true;
            }
            targets.add(target);
        }
        DuelRequest activeRequest = this.duelManager.getOutgoingRequest(player.getUniqueId());
        if (activeRequest != null) {
            this.messages.send((CommandSender)player, "request-already-active", "%player%", activeRequest.getTargetName());
            return true;
        }
        this.duelManager.openGroupKitSelection(player, targets);
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length >= 1 && sender instanceof Player player) {
            List<String> alreadySelected = java.util.Arrays.stream(args, 0, args.length - 1)
                .map(String::toLowerCase)
                .toList();
            String input = args[args.length - 1].toLowerCase();
            return Bukkit.getOnlinePlayers().stream()
                .filter(onlinePlayer -> !onlinePlayer.getUniqueId().equals(player.getUniqueId()))
                .map(Player::getName)
                .filter(value -> value.toLowerCase().startsWith(input))
                .filter(value -> !alreadySelected.contains(value.toLowerCase()))
                .toList();
        }
        return Collections.emptyList();
    }
}

