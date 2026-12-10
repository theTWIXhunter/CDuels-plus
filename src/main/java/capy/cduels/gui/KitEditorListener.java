/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Material
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.HumanEntity
 *  org.bukkit.entity.Player
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.inventory.InventoryClickEvent
 *  org.bukkit.event.inventory.InventoryCloseEvent
 *  org.bukkit.event.inventory.InventoryDragEvent
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.ItemStack
 */
package capy.cduels.gui;

import capy.cduels.data.KitManager;
import capy.cduels.data.MessageService;
import capy.cduels.gui.KitEditorHolder;
import capy.cduels.gui.KitEditorLayoutHolder;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Set;
import java.util.UUID;
import org.bukkit.Material;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

public class KitEditorListener
implements Listener {
    private final KitManager kitManager;
    private final MessageService messages;
    private final Set<UUID> bypassNextEditorCloseSave = new HashSet<UUID>();

    public KitEditorListener(KitManager kitManager, MessageService messages) {
        this.kitManager = kitManager;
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
        if (inventory.getHolder() instanceof KitEditorLayoutHolder) {
            event.setCancelled(true);
            if (event.getRawSlot() >= inventory.getSize()) {
                return;
            }
            if (event.getRawSlot() == this.kitManager.layoutBackSlot()) {
                KitManager.KitEditorSession session = this.kitManager.getSession(player.getUniqueId());
                if (session != null && session.getInventory() != null) {
                    player.openInventory(session.getInventory());
                }
                return;
            }
            if (event.getRawSlot() == this.kitManager.layoutCloseSlot()) {
                player.closeInventory();
            }
            return;
        }
        if (!(inventory.getHolder() instanceof KitEditorHolder)) {
            return;
        }
        KitManager.KitEditorSession session = this.kitManager.getSession(player.getUniqueId());
        if (session == null) {
            event.setCancelled(true);
            return;
        }
        if (event.getRawSlot() >= inventory.getSize()) {
            return;
        }
        ItemStack current = event.getCurrentItem();
        if (event.getRawSlot() == this.kitManager.editorLayoutHelpSlot()) {
            event.setCancelled(true);
            this.bypassNextEditorCloseSave.add(player.getUniqueId());
            this.kitManager.openLayoutGuide(player);
            return;
        }
        if (event.getRawSlot() == this.kitManager.editorSaveSlot() && current != null && current.getType() == Material.LIME_CONCRETE) {
            event.setCancelled(true);
            this.kitManager.saveSession(player.getUniqueId(), inventory);
            player.closeInventory();
            this.messages.send((CommandSender)player, "kit-saved", "%kit%", session.getKitName());
            return;
        }
        if (event.getRawSlot() == this.kitManager.editorCancelSlot() && current != null && current.getType() == Material.RED_CONCRETE) {
            event.setCancelled(true);
            this.kitManager.markCancel(player.getUniqueId());
            player.closeInventory();
            this.messages.send((CommandSender)player, "kit-cancelled", "%kit%", session.getKitName());
            return;
        }
        if (event.getRawSlot() >= 41) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onDrag(InventoryDragEvent event) {
        if (!(event.getInventory().getHolder() instanceof KitEditorHolder) && !(event.getInventory().getHolder() instanceof KitEditorLayoutHolder)) {
            return;
        }
        if (event.getInventory().getHolder() instanceof KitEditorLayoutHolder) {
            event.setCancelled(true);
            return;
        }
        Iterator iterator = event.getRawSlots().iterator();
        while (iterator.hasNext()) {
            int slot = (Integer)iterator.next();
            if (slot >= event.getInventory().getSize() || slot < 41) continue;
            event.setCancelled(true);
            return;
        }
    }

    @EventHandler
    public void onClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof KitEditorHolder)) {
            return;
        }
        Player player = (Player)event.getPlayer();
        if (this.bypassNextEditorCloseSave.remove(player.getUniqueId())) {
            return;
        }
        KitManager.KitEditorSession session = this.kitManager.getSession(player.getUniqueId());
        if (session != null && this.kitManager.saveSession(player.getUniqueId(), event.getInventory())) {
            this.messages.send((CommandSender)player, "kit-saved", "%kit%", session.getKitName());
        }
    }
}

