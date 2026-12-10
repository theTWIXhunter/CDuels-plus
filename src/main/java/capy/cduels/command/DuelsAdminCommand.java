/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.command.Command
 *  org.bukkit.command.CommandSender
 *  org.bukkit.command.TabExecutor
 *  org.bukkit.entity.Player
 */
package capy.cduels.command;

import capy.cduels.CDuels;
import capy.cduels.data.MessageService;
import capy.cduels.duel.DuelManager;
import java.util.Collections;
import java.util.List;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.entity.Player;

public class DuelsAdminCommand
implements TabExecutor {
    private final DuelManager duelManager;
    private final MessageService messages;

    public DuelsAdminCommand(CDuels plugin, DuelManager duelManager, MessageService messages) {
        this.duelManager = duelManager;
        this.messages = messages;
    }

    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!(sender instanceof Player)) {
            this.messages.send(sender, "player-only", new String[0]);
            return true;
        }
        Player player = (Player)sender;
        if (!player.hasPermission("cduels.admin") && !player.hasPermission("cduels.command.duelsadmin")) {
            this.messages.send((CommandSender)player, "no-permission", new String[0]);
            return true;
        }
        this.duelManager.openSettingsMenu(player);
        return true;
    }

    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        return Collections.emptyList();
    }
}

