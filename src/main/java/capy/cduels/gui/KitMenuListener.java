/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.HumanEntity
 *  org.bukkit.entity.Player
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryCloseEvent
 *  org.bukkit.event.inventory.InventoryDragEvent
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.InventoryHolder
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.persistence.PersistentDataType
 */
package capy.cduels.gui;

import capy.cduels.CDuels;
import capy.cduels.data.KitManager;
import capy.cduels.data.MessageService;
import capy.cduels.duel.DuelManager;
import capy.cduels.gui.ArenaSelectionHolder;
import capy.cduels.gui.KitSelectionHolder;
import capy.cduels.gui.KitViewerHolder;
import capy.cduels.gui.OverviewMenuHolder;
import capy.cduels.gui.SettingsMenuHolder;
import capy.cduels.gui.DuelLobbyHolder;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;

public class KitMenuListener
implements Listener {
    private final DuelManager duelManager;
    private final MessageService messages;

    public KitMenuListener(CDuels plugin, DuelManager duelManager, KitManager kitManager, MessageService messages) {
        this.duelManager = duelManager;
        this.messages = messages;
    }

    @EventHandler
    public void onClick(InventoryClickEvent event) {
        HumanEntity humanEntity = event.getWhoClicked();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player player = (Player)humanEntity;
        Inventory inventory = event.getInventory();
        InventoryHolder inventoryHolder = inventory.getHolder();
        if (inventoryHolder instanceof KitSelectionHolder) {
            KitSelectionHolder holder = (KitSelectionHolder)inventoryHolder;
            event.setCancelled(true);
            if (event.getRawSlot() >= inventory.getSize()) {
                return;
            }
            int previousSlot = this.duelManager.kitSelectionPreviousSlot(inventory.getSize());
            int nextSlot = this.duelManager.kitSelectionNextSlot(inventory.getSize());
            int cancelSlot = this.duelManager.kitSelectionCancelSlot(inventory.getSize());
            if (event.getRawSlot() == previousSlot && holder.getPage() > 0) {
                if (holder.isTestDuel()) {
                    this.duelManager.openTestDuelSelection(player, holder.getPage() - 1);
                } else if (holder.isGroupChallenge()) {
                    this.openGroupKitSelection(player, holder, holder.getPage() - 1);
                } else if (Bukkit.getPlayer((UUID)holder.getTargetId()) != null) {
                    Player target = Bukkit.getPlayer((UUID)holder.getTargetId());
                    this.duelManager.openKitSelection(player, target, holder.getPage() - 1);
                }
                return;
            }
            if (event.getRawSlot() == nextSlot) {
                if (holder.isTestDuel()) {
                    this.duelManager.openTestDuelSelection(player, holder.getPage() + 1);
                } else if (holder.isGroupChallenge()) {
                    this.openGroupKitSelection(player, holder, holder.getPage() + 1);
                } else if (Bukkit.getPlayer((UUID)holder.getTargetId()) != null) {
                    Player target = Bukkit.getPlayer((UUID)holder.getTargetId());
                    this.duelManager.openKitSelection(player, target, holder.getPage() + 1);
                }
                return;
            }
            if (event.getRawSlot() == cancelSlot) {
                player.closeInventory();
                return;
            }
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getItemMeta() == null) {
                return;
            }
            String kitName = (String)clicked.getItemMeta().getPersistentDataContainer().get(this.duelManager.getKitNameKey(), PersistentDataType.STRING);
            if (kitName == null) {
                return;
            }
            player.closeInventory();
            if (holder.isTestDuel()) {
                this.duelManager.chooseTestDuelKit(player, kitName);
            } else if (holder.isGroupChallenge()) {
                this.duelManager.chooseGroupKit(player, holder.getTargetIds(), kitName);
            } else {
                this.duelManager.chooseKit(player, holder.getTargetId(), kitName);
            }
            return;
        }
        if (inventoryHolder instanceof ArenaSelectionHolder) {
            ArenaSelectionHolder holder = (ArenaSelectionHolder)inventoryHolder;
            event.setCancelled(true);
            if (event.getRawSlot() >= inventory.getSize()) {
                return;
            }
            int previousSlot = this.duelManager.arenaSelectionPreviousSlot(inventory.getSize());
            int nextSlot = this.duelManager.arenaSelectionNextSlot(inventory.getSize());
            int randomSlot = this.duelManager.arenaSelectionRandomSlot(inventory.getSize());
            int cancelSlot = this.duelManager.arenaSelectionCancelSlot(inventory.getSize());
            if (event.getRawSlot() == previousSlot && holder.getPage() > 0) {
                if (holder.isTestDuel()) {
                    this.duelManager.openArenaSelectionForTestDuel(player, holder.getKitName(), holder.getPage() - 1);
                } else if (holder.isGroupChallenge()) {
                    this.duelManager.openArenaSelectionForGroup(player, holder.getTargetIds(), holder.getKitName(), holder.getPage() - 1);
                } else {
                    this.duelManager.openArenaSelection(player, holder.getTargetId(), holder.getKitName(), holder.getPage() - 1);
                }
                return;
            }
            if (event.getRawSlot() == nextSlot) {
                if (holder.isTestDuel()) {
                    this.duelManager.openArenaSelectionForTestDuel(player, holder.getKitName(), holder.getPage() + 1);
                } else if (holder.isGroupChallenge()) {
                    this.duelManager.openArenaSelectionForGroup(player, holder.getTargetIds(), holder.getKitName(), holder.getPage() + 1);
                } else {
                    this.duelManager.openArenaSelection(player, holder.getTargetId(), holder.getKitName(), holder.getPage() + 1);
                }
                return;
            }
            if (event.getRawSlot() == cancelSlot) {
                player.closeInventory();
                return;
            }
            ItemStack clicked = event.getCurrentItem();
            if (clicked == null || clicked.getItemMeta() == null) {
                return;
            }
            if (event.getRawSlot() == randomSlot
                && clicked.getItemMeta().getPersistentDataContainer().has(this.duelManager.getRandomArenaKey(), PersistentDataType.BYTE)) {
                if (holder.isTestDuel()) {
                    this.duelManager.chooseArenaForTestDuel(player, holder.getKitName(), null);
                } else if (holder.isGroupChallenge()) {
                    this.duelManager.chooseArenaForGroupChallenge(player, holder.getTargetIds(), holder.getKitName(), null);
                } else {
                    this.duelManager.chooseArenaForChallenge(player, holder.getTargetId(), holder.getKitName(), null);
                }
                player.closeInventory();
                return;
            }
            String arenaName = clicked.getItemMeta().getPersistentDataContainer().get(this.duelManager.getArenaNameKey(), PersistentDataType.STRING);
            if (arenaName != null) {
                if (holder.isTestDuel()) {
                    this.duelManager.chooseArenaForTestDuel(player, holder.getKitName(), arenaName);
                } else if (holder.isGroupChallenge()) {
                    this.duelManager.chooseArenaForGroupChallenge(player, holder.getTargetIds(), holder.getKitName(), arenaName);
                } else {
                    this.duelManager.chooseArenaForChallenge(player, holder.getTargetId(), holder.getKitName(), arenaName);
                }
                player.closeInventory();
            }
            return;
        }
        if (inventoryHolder instanceof DuelLobbyHolder holder) {
            event.setCancelled(true);
            if (event.getRawSlot() < inventory.getSize()) {
                this.duelManager.handleDuelLobbyClick(player, holder, event.getRawSlot());
            }
            return;
        }
        if (inventory.getHolder() instanceof KitViewerHolder) {
            event.setCancelled(true);
            if (event.getRawSlot() == this.duelManager.kitViewCloseSlot() && event.getCurrentItem() != null) {
                player.closeInventory();
            }
            return;
        }
        if (inventory.getHolder() instanceof SettingsMenuHolder) {
            event.setCancelled(true);
            if (event.getRawSlot() >= inventory.getSize()) {
                return;
            }
            this.duelManager.handleSettingsClick(player, event.getRawSlot());
            return;
        }
        inventoryHolder = inventory.getHolder();
        if (inventoryHolder instanceof OverviewMenuHolder) {
            OverviewMenuHolder holder = (OverviewMenuHolder)inventoryHolder;
            event.setCancelled(true);
            if (event.getRawSlot() >= inventory.getSize()) {
                return;
            }
            this.duelManager.handleOverviewClick(player, event.getRawSlot(), holder.getPage());
            return;
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (event.getInventory().getHolder() instanceof KitSelectionHolder || event.getInventory().getHolder() instanceof ArenaSelectionHolder || event.getInventory().getHolder() instanceof DuelLobbyHolder || event.getInventory().getHolder() instanceof SettingsMenuHolder || event.getInventory().getHolder() instanceof KitViewerHolder || event.getInventory().getHolder() instanceof OverviewMenuHolder) {
            event.setCancelled(true);
        }
    }

    private java.util.List<Player> resolvePlayers(java.util.List<UUID> playerIds) {
        return playerIds.stream()
            .map(Bukkit::getPlayer)
            .filter(player -> player != null && player.isOnline())
            .toList();
    }

    private void openGroupKitSelection(Player player, KitSelectionHolder holder, int page) {
        java.util.List<Player> targets = this.resolvePlayers(holder.getTargetIds());
        if (targets.size() != holder.getTargetIds().size()) {
            this.messages.send((CommandSender)player, "duel-target-unavailable", "%player%", "a selected player");
            return;
        }
        this.duelManager.openGroupKitSelection(player, targets, page);
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        HumanEntity humanEntity;
        if (event.getInventory().getHolder() instanceof KitViewerHolder && (humanEntity = event.getPlayer()) instanceof Player) {
            Player player = (Player)humanEntity;
            this.messages.send((CommandSender)player, "kit-view-close", new String[0]);
        }
    }
}

