/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.ChatColor
 *  org.bukkit.FireworkEffect
 *  org.bukkit.FireworkEffect$Type
 *  org.bukkit.GameMode
 *  org.bukkit.Location
 *  org.bukkit.Material
 *  org.bukkit.NamespacedKey
 *  org.bukkit.Sound
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Firework
 *  org.bukkit.entity.Player
 *  org.bukkit.event.Event
 *  org.bukkit.inventory.Inventory
 *  org.bukkit.inventory.InventoryHolder
 *  org.bukkit.inventory.ItemStack
 *  org.bukkit.inventory.meta.FireworkMeta
 *  org.bukkit.inventory.meta.ItemMeta
 *  org.bukkit.persistence.PersistentDataType
 *  org.bukkit.plugin.Plugin
 *  org.bukkit.scheduler.BukkitTask
 *  org.bukkit.util.Vector
 */
package capy.cduels.duel;

import capy.cduels.CDuels;
import capy.cduels.data.Arena;
import capy.cduels.data.ArenaBlockPosition;
import capy.cduels.data.ArenaManager;
import capy.cduels.data.ArenaRegionSnapshotService;
import capy.cduels.data.DuelKit;
import capy.cduels.data.DuelStatsService;
import capy.cduels.data.KitManager;
import capy.cduels.data.MenuService;
import capy.cduels.data.MessageService;
import capy.cduels.data.PlayerStateSnapshot;
import capy.cduels.data.WorldGuardSupport;
import capy.cduels.duel.DuelRequest;
import capy.cduels.duel.DuelSession;
import capy.cduels.duel.RematchOffer;
import capy.cduels.duel.SpectateSession;
import capy.cduels.event.DuelEndEvent;
import capy.cduels.event.DuelStartEvent;
import capy.cduels.gui.ArenaSelectionHolder;
import capy.cduels.gui.KitSelectionHolder;
import capy.cduels.gui.KitViewerHolder;
import capy.cduels.gui.OverviewMenuHolder;
import capy.cduels.gui.SettingsMenuHolder;
import capy.cduels.util.ArenaSelectionUtil;
import capy.cduels.util.DuelCommandHookUtil;
import capy.cduels.util.DuelEloUtil;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.FireworkEffect;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Sound;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Firework;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.bukkit.util.Vector;

public class DuelManager {
    private final CDuels plugin;
    private final ArenaManager arenaManager;
    private final ArenaRegionSnapshotService regionSnapshots;
    private final KitManager kitManager;
    private final MenuService menus;
    private final MessageService messages;
    private final DuelStatsService stats;
    private final NamespacedKey kitNameKey;
    private final NamespacedKey arenaNameKey;
    private final NamespacedKey randomArenaKey;
    private final Random random = new Random();
    private int arenaSelectionIndex;
    private final Map<UUID, DuelRequest> requestsByTarget = new LinkedHashMap<UUID, DuelRequest>();
    private final Map<UUID, DuelRequest> requestsByRequester = new LinkedHashMap<UUID, DuelRequest>();
    private final Map<UUID, DuelSession> sessionsByPlayer = new LinkedHashMap<UUID, DuelSession>();
    private final Map<UUID, SpectateSession> spectatingPlayers = new LinkedHashMap<UUID, SpectateSession>();
    private final Map<UUID, SettingInputTarget> pendingSettingInputs = new HashMap<UUID, SettingInputTarget>();
    private final Deque<UUID> matchQueue = new ArrayDeque<UUID>();
    private final Map<UUID, RematchOffer> rematchOffers = new HashMap<UUID, RematchOffer>();
    private final Set<UUID> duelRequestsDisabled = new HashSet<UUID>();
    private final Map<UUID, Set<UUID>> ignoredTargets = new HashMap<UUID, Set<UUID>>();
    private final Map<UUID, Long> duelCooldownUntil = new HashMap<UUID, Long>();

    public DuelManager(CDuels plugin, ArenaManager arenaManager, KitManager kitManager, MessageService messages, MenuService menus, DuelStatsService stats, ArenaRegionSnapshotService regionSnapshots) {
        this.plugin = plugin;
        this.arenaManager = arenaManager;
        this.regionSnapshots = regionSnapshots;
        this.kitManager = kitManager;
        this.messages = messages;
        this.menus = menus;
        this.stats = stats;
        this.kitNameKey = new NamespacedKey((Plugin)plugin, "kit-name");
        this.arenaNameKey = new NamespacedKey((Plugin)plugin, "arena-name");
        this.randomArenaKey = new NamespacedKey((Plugin)plugin, "random-arena");
    }

    public void shutdown() {
        for (DuelRequest request : this.requestsByTarget.values()) {
            BukkitTask task = request.getExpirationTask();
            if (task == null) continue;
            task.cancel();
        }
        this.requestsByTarget.clear();
        this.requestsByRequester.clear();
        boolean restoreOnEnd = this.plugin.getConfig().getBoolean("duel.restore-inventory-on-end", true);
        LinkedHashSet<DuelSession> activeSessions = new LinkedHashSet<DuelSession>(this.sessionsByPlayer.values());
        for (DuelSession session : activeSessions) {
            Player first = Bukkit.getPlayer((UUID)session.getFirstPlayer());
            Player second = Bukkit.getPlayer((UUID)session.getSecondPlayer());
            if (first != null && first.isOnline()) {
                first.setInvulnerable(false);
                if (restoreOnEnd) {
                    session.getFirstSnapshot().restore(first);
                }
            }
            if (second != null && second.isOnline()) {
                second.setInvulnerable(false);
                if (restoreOnEnd) {
                    session.getSecondSnapshot().restore(second);
                }
            }
            this.regionSnapshots.restore(session.getArena());
        }
        this.sessionsByPlayer.clear();
        for (UUID spectatorId : new ArrayList<UUID>(this.spectatingPlayers.keySet())) {
            Player spectator = Bukkit.getPlayer((UUID)spectatorId);
            if (spectator != null && spectator.isOnline()) {
                this.stopSpectating(spectator);
                continue;
            }
            this.spectatingPlayers.remove(spectatorId);
        }
        this.matchQueue.clear();
        this.rematchOffers.clear();
        this.duelCooldownUntil.clear();
        this.pendingSettingInputs.clear();
    }

    public DuelSession getSession(UUID playerId) {
        return this.sessionsByPlayer.get(playerId);
    }

    public DuelSession getSessionAt(Location location) {
        if (location == null) {
            return null;
        }
        for (DuelSession session : new LinkedHashSet<>(this.sessionsByPlayer.values())) {
            if (session.getArena() != null && session.getArena().contains(location)) {
                return session;
            }
        }
        return null;
    }

    public boolean isInDuel(UUID playerId) {
        return this.sessionsByPlayer.containsKey(playerId);
    }

    public DuelRequest getRequest(UUID targetId) {
        return this.requestsByTarget.get(targetId);
    }

    public DuelRequest getOutgoingRequest(UUID requesterId) {
        return this.requestsByRequester.get(requesterId);
    }

    public void openKitSelection(Player challenger, Player target) {
        List<String> kitNames = this.kitManager.getKitNames();
        if (kitNames.isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-kits", new String[0]);
            return;
        }
        if (this.isInDuel(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-in-progress", new String[0]);
            return;
        }
        if (!this.hasAvailableArena(challenger)) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        this.openKitSelection(challenger, target, 0);
    }

    public void openKitSelection(Player challenger, Player target, int page) {
        this.openKitSelection(challenger, target.getUniqueId(), page, false);
    }

    public void openTestDuelSelection(Player challenger) {
        this.openTestDuelSelection(challenger, 0);
    }

    public void openTestDuelSelection(Player challenger, int page) {
        List<String> kitNames = this.kitManager.getKitNames();
        if (kitNames.isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-kits", new String[0]);
            return;
        }
        if (this.isInDuel(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-in-progress", new String[0]);
            return;
        }
        if (!this.hasAvailableArena(challenger)) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        this.openKitSelection(challenger, challenger.getUniqueId(), page, true);
    }

    private void openKitSelection(Player challenger, UUID targetId, int page, boolean testDuel) {
        List<String> kitNames = this.kitManager.getKitNames();
        if (kitNames.isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-kits", new String[0]);
            return;
        }
        if (!this.hasAvailableArena(challenger)) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        int size = Math.max(9, this.menus.integer("menus.kit-selection.size", this.plugin.getConfig().getInt("duel.kit-menu-size", 54)));
        int usableSlots = Math.min(size, 45);
        int totalPages = Math.max(1, (int)Math.ceil((double)kitNames.size() / (double)usableSlots));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        Inventory inventory = Bukkit.createInventory((InventoryHolder)new KitSelectionHolder(targetId, safePage, testDuel), (int)size, (String)this.menus.colored("menus.kit-selection.title", "&8Select Kit", new String[0]));
        KitSelectionHolder holder = (KitSelectionHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        int start = safePage * usableSlots;
        for (int index = 0; index < usableSlots && start + index < kitNames.size(); ++index) {
            String kitName = kitNames.get(start + index);
            inventory.setItem(index, this.kitPreviewItem(this.kitManager.getKit(kitName)));
        }
        if (safePage > 0) {
            inventory.setItem(this.menus.integer("menus.kit-selection.buttons.previous-page.slot", size - 9), this.menus.item("menus.kit-selection.buttons.previous-page", Material.ARROW, "&ePrevious Page", "&7Go to page " + safePage, new String[0]));
        }
        if (safePage + 1 < totalPages) {
            inventory.setItem(this.menus.integer("menus.kit-selection.buttons.next-page.slot", size - 1), this.menus.item("menus.kit-selection.buttons.next-page", Material.ARROW, "&eNext Page", "&7Go to page " + (safePage + 2), new String[0]));
        }
        inventory.setItem(this.menus.integer("menus.kit-selection.buttons.cancel.slot", size - 5), this.menus.item("menus.kit-selection.buttons.cancel", Material.BARRIER, "&cCancel", "&7Close without sending a request.", new String[0]));
        if (this.menus.bool("menus.kit-selection.filler.enabled", this.menus.bool("menus.filler.enabled", true))) {
            this.fillEmptyWithFiller(inventory, 0, size, "menus.kit-selection.filler", this.menus.integer("menus.kit-selection.buttons.previous-page.slot", size - 9), this.menus.integer("menus.kit-selection.buttons.next-page.slot", size - 1), this.menus.integer("menus.kit-selection.buttons.cancel.slot", size - 5));
        }
        challenger.openInventory(inventory);
        challenger.playSound(challenger.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.1f);
    }

    public void chooseKit(Player challenger, UUID targetId, String kitName) {
        this.createChallenge(challenger, targetId, kitName, null, false);
    }

    public void chooseTestDuelKit(Player challenger, String kitName) {
        if (this.isInDuel(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-in-progress", new String[0]);
            return;
        }
        if (this.kitManager.getKit(kitName) == null) {
            this.messages.send((CommandSender)challenger, "kit-not-found", new String[0]);
            return;
        }
        boolean canUseDisabledArenas = this.hasDuelAdminAccess(challenger);
        List<Arena> availableArenas = this.freeArenas(canUseDisabledArenas);
        if (availableArenas.isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        boolean disabledArenaAvailable = availableArenas.stream().anyMatch(Arena::isDisabled);
        boolean adminNeedsDisabledSelection = canUseDisabledArenas && this.freeArenas().isEmpty() && disabledArenaAvailable;
        if ((this.plugin.getConfig().getBoolean("duel.arena-selection-menu-enabled", true)
                && (availableArenas.size() > 1 || disabledArenaAvailable))
            || adminNeedsDisabledSelection) {
            this.openArenaSelection(challenger, challenger.getUniqueId(), kitName, 0, true);
            return;
        }
        this.startTestMatch(challenger, kitName, null);
    }

    private void createChallenge(Player challenger, UUID targetId, String kitName, String arenaName, boolean arenaChosen) {
        Player target = Bukkit.getPlayer((UUID)targetId);
        if (target == null || !target.isOnline()) {
            this.messages.send((CommandSender)challenger, "player-not-found", new String[0]);
            return;
        }
        if (challenger.getUniqueId().equals(targetId)) {
            this.messages.send((CommandSender)challenger, "self-duel", new String[0]);
            return;
        }
        if (this.isInDuel(challenger.getUniqueId()) || this.isInDuel(targetId)) {
            this.messages.send((CommandSender)challenger, "duel-in-progress", new String[0]);
            return;
        }
        if (this.kitManager.getKit(kitName) == null) {
            this.messages.send((CommandSender)challenger, "kit-not-found", new String[0]);
            return;
        }
        boolean canUseDisabledArenas = this.hasDuelAdminAccess(challenger);
        if (!this.hasAvailableArena(canUseDisabledArenas)) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        if (!this.canSendChallenges(challenger)) {
            this.messages.send((CommandSender)challenger, "duel-requests-disabled-self", new String[0]);
            return;
        }
        if (!this.canReceiveChallenges(target)) {
            this.messages.send((CommandSender)challenger, "duel-requests-disabled-target", "%player%", target.getName());
            return;
        }
        if (this.isIgnored(challenger.getUniqueId(), target.getUniqueId()) || this.isIgnoring(challenger.getUniqueId(), target.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-ignored-target", "%player%", target.getName());
            return;
        }
        if (this.isOnCooldown(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-cooldown-active", "%seconds%", String.valueOf(this.cooldownSecondsRemaining(challenger.getUniqueId())));
            return;
        }
        DuelRequest activeRequest = this.requestsByRequester.get(challenger.getUniqueId());
        if (activeRequest != null) {
            this.messages.send((CommandSender)challenger, "request-already-active", "%player%", activeRequest.getTargetName());
            return;
        }
        List<Arena> availableArenas = this.freeArenas(canUseDisabledArenas);
        boolean disabledArenaAvailable = availableArenas.stream().anyMatch(Arena::isDisabled);
        boolean adminNeedsDisabledSelection = canUseDisabledArenas && this.freeArenas().isEmpty() && disabledArenaAvailable;
        if (!arenaChosen
            && ((this.plugin.getConfig().getBoolean("duel.arena-selection-menu-enabled", true)
                    && (availableArenas.size() > 1 || disabledArenaAvailable))
                || adminNeedsDisabledSelection)) {
            this.openArenaSelection(challenger, targetId, kitName, 0);
            return;
        }
        if (arenaChosen && arenaName != null && availableArenas.stream().noneMatch(arena -> arena.getName().equalsIgnoreCase(arenaName))) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        DuelRequest request = new DuelRequest(challenger.getUniqueId(), targetId, target.getName(), kitName, arenaName);
        this.storeRequest(request);
        int timeoutSeconds = Math.max(1, this.plugin.getConfig().getInt("duel.request-timeout-seconds", 60));
        BukkitTask task = Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> this.expireRequest(targetId), (long)timeoutSeconds * 20L);
        request.setExpirationTask(task);
        String arenaLabel = arenaName == null ? "random" : arenaName;
        this.messages.send((CommandSender)challenger, "challenge-sent", "%player%", target.getName(), "%kit%", kitName, "%arena%", arenaLabel);
        this.messages.sendClickable(target, "challenge-received", "%player%", challenger.getName(), "%kit%", kitName, "%arena%", arenaLabel);
    }

    public void openArenaSelection(Player challenger, UUID targetId, String kitName, int page) {
        this.openArenaSelection(challenger, targetId, kitName, page, false);
    }

    public void openArenaSelectionForTestDuel(Player challenger, String kitName, int page) {
        this.openArenaSelection(challenger, challenger.getUniqueId(), kitName, page, true);
    }

    private void openArenaSelection(Player challenger, UUID targetId, String kitName, int page, boolean testDuel) {
        List<Arena> arenas = this.freeArenas(this.hasDuelAdminAccess(challenger));
        if (arenas.isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        if (arenas.size() == 1 && !arenas.get(0).isDisabled()) {
            this.createChallenge(challenger, targetId, kitName, null, true);
            return;
        }
        int size = Math.max(18, this.menus.integer("menus.arena-selection.size", 54));
        int usableSlots = Math.max(1, Math.min(size - 9, 45));
        int totalPages = Math.max(1, (int)Math.ceil((double)arenas.size() / (double)usableSlots));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        Inventory inventory = Bukkit.createInventory((InventoryHolder)new ArenaSelectionHolder(targetId, kitName, safePage, testDuel), size,
            this.menus.colored("menus.arena-selection.title", "&8Select Arena", new String[0]));
        ArenaSelectionHolder holder = (ArenaSelectionHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        int start = safePage * usableSlots;
        for (int index = 0; index < usableSlots && start + index < arenas.size(); ++index) {
            Arena arena = arenas.get(start + index);
            ItemStack item = arena.isDisabled()
                ? this.menus.item("menus.arena-selection.disabled-arena-item", Material.BARRIER, "&c%arena% &8(Disabled)", "&cDisabled for maintenance. Select only if maintenance is complete.", "%arena%", arena.getName())
                : this.menus.item("menus.arena-selection.arena-item", Material.PAPER, "&a%arena%", "&7Select this arena.", "%arena%", arena.getName());
            ItemMeta meta = item.getItemMeta();
            if (meta != null) {
                meta.getPersistentDataContainer().set(this.arenaNameKey, PersistentDataType.STRING, arena.getName());
                item.setItemMeta(meta);
            }
            inventory.setItem(index, item);
        }
        int previousSlot = this.menus.integer("menus.arena-selection.buttons.previous-page.slot", size - 9);
        int nextSlot = this.menus.integer("menus.arena-selection.buttons.next-page.slot", size - 1);
        int randomSlot = this.menus.integer("menus.arena-selection.buttons.random.slot", size - 5);
        int cancelSlot = this.menus.integer("menus.arena-selection.buttons.cancel.slot", size - 6);
        if (safePage > 0) {
            inventory.setItem(previousSlot, this.menus.item("menus.arena-selection.buttons.previous-page", Material.ARROW, "&ePrevious Page", "&7Go to page " + safePage, new String[0]));
        }
        if (safePage + 1 < totalPages) {
            inventory.setItem(nextSlot, this.menus.item("menus.arena-selection.buttons.next-page", Material.ARROW, "&eNext Page", "&7Go to page " + (safePage + 2), new String[0]));
        }
        ItemStack randomItem = this.menus.item("menus.arena-selection.buttons.random", Material.NETHER_STAR, "&eRandom Arena", "&7Use the configured arena selection mode.", new String[0]);
        ItemMeta randomMeta = randomItem.getItemMeta();
        if (randomMeta != null) {
            randomMeta.getPersistentDataContainer().set(this.randomArenaKey, PersistentDataType.BYTE, (byte)1);
            randomItem.setItemMeta(randomMeta);
        }
        if (!this.freeArenas().isEmpty()) {
            inventory.setItem(randomSlot, randomItem);
        }
        inventory.setItem(cancelSlot, this.menus.item("menus.arena-selection.buttons.cancel", Material.BARRIER, "&cCancel", "&7Close without sending a request.", new String[0]));
        if (this.menus.bool("menus.arena-selection.filler.enabled", this.menus.bool("menus.filler.enabled", true))) {
            this.fillEmptyWithFiller(inventory, 0, size, "menus.arena-selection.filler", previousSlot, nextSlot, randomSlot, cancelSlot);
        }
        challenger.openInventory(inventory);
        challenger.playSound(challenger.getLocation(), Sound.UI_BUTTON_CLICK, 1.0f, 1.1f);
    }

    public void chooseArenaForChallenge(Player challenger, UUID targetId, String kitName, String arenaName) {
        this.createChallenge(challenger, targetId, kitName, arenaName, true);
    }

    public void chooseArenaForTestDuel(Player challenger, String kitName, String arenaName) {
        if (this.isInDuel(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-in-progress", new String[0]);
            return;
        }
        this.startTestMatch(challenger, kitName, arenaName);
    }

    public void acceptRequest(Player target) {
        Player challenger;
        DuelRequest request = this.removeRequestByTarget(target.getUniqueId());
        if (request == null) {
            this.messages.send((CommandSender)target, "no-pending-request", new String[0]);
            return;
        }
        if (request.getExpirationTask() != null) {
            request.getExpirationTask().cancel();
        }
        if ((challenger = Bukkit.getPlayer((UUID)request.getRequester())) == null || !challenger.isOnline()) {
            this.messages.send((CommandSender)target, "player-not-found", new String[0]);
            return;
        }
        if (this.isInDuel(target.getUniqueId()) || this.isInDuel(challenger.getUniqueId())) {
            this.messages.send((CommandSender)target, "duel-in-progress", new String[0]);
            return;
        }
        boolean allowDisabledArena = request.getArenaName() != null && this.hasDuelAdminAccess(challenger);
        if (!this.hasAvailableArena(allowDisabledArena)) {
            this.messages.send((CommandSender)target, "no-free-arenas", new String[0]);
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        this.startMatch(challenger, target, request.getKitName(), request.getArenaName(), allowDisabledArena);
    }

    public void leaveDuel(Player player) {
        if (!this.isInDuel(player.getUniqueId())) {
            this.messages.send((CommandSender)player, "not-in-duel", new String[0]);
            return;
        }
        this.endDuel(player.getUniqueId(), "left");
    }

    public boolean openRequestedKit(Player viewer) {
        DuelRequest request = this.requestsByTarget.get(viewer.getUniqueId());
        if (request == null) {
            this.messages.send((CommandSender)viewer, "no-pending-request", new String[0]);
            return false;
        }
        DuelKit kit = this.kitManager.getKit(request.getKitName());
        if (kit == null) {
            this.messages.send((CommandSender)viewer, "kit-not-found", new String[0]);
            return false;
        }
        this.openKitViewer(viewer, kit, request.getKitName());
        return true;
    }

    public void openKitViewer(Player viewer, DuelKit kit, String titleName) {
        int size = this.menus.integer("menus.kit-view.size", 54);
        Inventory inventory = Bukkit.createInventory((InventoryHolder)new KitViewerHolder(kit.getName()), (int)size, (String)this.menus.colored("menus.kit-view.title", "&8Kit: %kit%", "%kit%", titleName));
        KitViewerHolder holder = (KitViewerHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        ItemStack[] contents = kit.toEditorContents();
        for (int index = 0; index < Math.min(size, 41); ++index) {
            inventory.setItem(index, index < contents.length ? contents[index] : null);
        }
        inventory.setItem(this.menus.integer("menus.kit-view.buttons.close.slot", 45), this.menus.item("menus.kit-view.buttons.close", Material.BARRIER, "&cClose", "&7Close this kit viewer.", new String[0]));
        if (this.menus.bool("menus.kit-view.filler.enabled", this.menus.bool("menus.filler.enabled", true))) {
            this.fillEmptyWithFiller(inventory, 41, size, "menus.kit-view.filler", this.menus.integer("menus.kit-view.buttons.close.slot", 45));
        }
        viewer.openInventory(inventory);
        this.messages.send((CommandSender)viewer, "kit-view-opened", "%kit%", kit.getName());
    }

    public boolean spectate(Player player, Player target) {
        if (!this.plugin.getConfig().getBoolean("spectate.enabled", true)) {
            this.messages.send((CommandSender)player, "spectate-disabled", new String[0]);
            return false;
        }
        DuelSession session = this.getSession(target.getUniqueId());
        if (session == null) {
            this.messages.send((CommandSender)player, "spectate-no-match", new String[0]);
            return false;
        }
        String requiredRegion = this.plugin.getConfig().getString("spectate.worldguard.region", "");
        if (!requiredRegion.isBlank()) {
            if (!WorldGuardSupport.isEnabled(this.plugin.getServer().getPluginManager())) {
                this.messages.send((CommandSender)player, "spectate-worldguard-missing", new String[0]);
                return false;
            }
            if (!WorldGuardSupport.isInsideRegion(player.getLocation(), requiredRegion)) {
                this.messages.send((CommandSender)player, "spectate-region-blocked", "%region%", requiredRegion);
                return false;
            }
        }
        if (this.spectatingPlayers.containsKey(player.getUniqueId())) {
            this.stopSpectating(player);
        }
        this.spectatingPlayers.put(player.getUniqueId(), new SpectateSession(player.getLocation().clone(), player.getGameMode(), target.getUniqueId()));
        player.setGameMode(GameMode.SPECTATOR);
        player.teleport(this.duelCenter(session.getArena()));
        this.messages.send((CommandSender)player, "spectate-started", "%player%", target.getName(), "%arena%", session.getArena().getName());
        return true;
    }

    public boolean stopSpectating(Player player) {
        SpectateSession session = this.spectatingPlayers.remove(player.getUniqueId());
        if (session == null) {
            this.messages.send((CommandSender)player, "spectate-not-active", new String[0]);
            return false;
        }
        if (session.getReturnLocation() != null && session.getReturnLocation().getWorld() != null) {
            player.teleport(session.getReturnLocation());
        }
        player.setGameMode(session.getPreviousGameMode());
        this.messages.send((CommandSender)player, "spectate-stopped", new String[0]);
        return true;
    }

    public void denyRequest(Player target) {
        Player challenger;
        DuelRequest request = this.removeRequestByTarget(target.getUniqueId());
        if (request == null) {
            this.messages.send((CommandSender)target, "no-pending-request", new String[0]);
            return;
        }
        if (request.getExpirationTask() != null) {
            request.getExpirationTask().cancel();
        }
        if ((challenger = Bukkit.getPlayer((UUID)request.getRequester())) != null && challenger.isOnline()) {
            this.messages.send((CommandSender)challenger, "challenge-denied", "%player%", target.getName());
        }
        this.messages.send((CommandSender)target, "challenge-denied-self", "%player%", challenger == null ? "unknown" : challenger.getName());
    }

    public void startMatch(final Player firstPlayer, final Player secondPlayer, final String kitName) {
        this.startMatch(firstPlayer, secondPlayer, kitName, null);
    }

    public void startMatch(final Player firstPlayer, final Player secondPlayer, final String kitName, String requestedArenaName) {
        this.startMatch(firstPlayer, secondPlayer, kitName, requestedArenaName, false);
    }

    private void startMatch(Player firstPlayer, Player secondPlayer, String kitName, String requestedArenaName, boolean allowDisabledArena) {
        this.startMatch(firstPlayer, secondPlayer, kitName, requestedArenaName, allowDisabledArena, false);
    }

    public void startTestMatch(Player player, String kitName, String requestedArenaName) {
        if (this.isInDuel(player.getUniqueId())) {
            this.messages.send((CommandSender)player, "duel-in-progress", new String[0]);
            return;
        }
        if (this.kitManager.getKit(kitName) == null) {
            this.messages.send((CommandSender)player, "kit-not-found", new String[0]);
            return;
        }
        this.startMatch(player, null, kitName, requestedArenaName, true, true);
    }

    private void startMatch(Player firstPlayer, Player secondPlayer, String kitName, String requestedArenaName, boolean allowDisabledArena, boolean testDuel) {
        final Arena arena = requestedArenaName == null
            ? this.chooseArena()
            : this.freeArenas(allowDisabledArena).stream().filter(candidate -> candidate.getName().equalsIgnoreCase(requestedArenaName)).findFirst().orElse(null);
        if (arena == null) {
            if (requestedArenaName != null) {
                this.messages.send((CommandSender)firstPlayer, "arena-unavailable", "%arena%", requestedArenaName);
                if (secondPlayer != null) {
                    this.messages.send((CommandSender)secondPlayer, "arena-unavailable", "%arena%", requestedArenaName);
                }
                return;
            }
            if (this.arenaManager.getArenas().isEmpty()) {
                this.messages.send((CommandSender)firstPlayer, "no-arenas", new String[0]);
                if (secondPlayer != null) {
                    this.messages.send((CommandSender)secondPlayer, "no-arenas", new String[0]);
                }
            } else {
                this.messages.send((CommandSender)firstPlayer, "no-free-arenas", new String[0]);
                if (secondPlayer != null) {
                    this.messages.send((CommandSender)secondPlayer, "no-free-arenas", new String[0]);
                }
            }
            return;
        }
        DuelKit kit = this.kitManager.getKit(kitName);
        if (kit == null) {
            this.messages.send((CommandSender)firstPlayer, "kit-not-found", new String[0]);
            if (secondPlayer != null) {
                this.messages.send((CommandSender)secondPlayer, "kit-not-found", new String[0]);
            }
            return;
        }
        Set<ArenaBlockPosition> originalArenaBlocks = this.regionSnapshots.capture(arena);
        if (originalArenaBlocks == null) {
            this.messages.send((CommandSender)firstPlayer, "arena-region-snapshot-failed", "%arena%", arena.getName());
            if (secondPlayer != null) {
                this.messages.send((CommandSender)secondPlayer, "arena-region-snapshot-failed", "%arena%", arena.getName());
            }
            return;
        }
        PlayerStateSnapshot firstSnapshot = new PlayerStateSnapshot(firstPlayer);
        PlayerStateSnapshot secondSnapshot = secondPlayer == null ? null : new PlayerStateSnapshot(secondPlayer);
        UUID secondPlayerId = secondPlayer == null ? UUID.randomUUID() : secondPlayer.getUniqueId();
        DuelSession session = new DuelSession(firstPlayer.getUniqueId(), secondPlayerId, kitName, arena, firstSnapshot, secondSnapshot, originalArenaBlocks, testDuel);
        this.sessionsByPlayer.put(firstPlayer.getUniqueId(), session);
        this.sessionsByPlayer.put(secondPlayerId, session);
        this.teleportForDuel(firstPlayer, arena.getSpawnOne());
        if (secondPlayer != null) {
            this.teleportForDuel(secondPlayer, arena.getSpawnTwo());
        }
        if (this.plugin.getConfig().getBoolean("duel.clear-inventory-before-duel", true)) {
            firstPlayer.getInventory().clear();
            if (secondPlayer != null) {
                secondPlayer.getInventory().clear();
            }
        }
        kit.apply(firstPlayer);
        if (secondPlayer != null) {
            kit.apply(secondPlayer);
        }
        firstPlayer.setGameMode(GameMode.SURVIVAL);
        if (secondPlayer != null) {
            secondPlayer.setGameMode(GameMode.SURVIVAL);
        }
        this.setFullHealth(firstPlayer);
        if (secondPlayer != null) {
            this.setFullHealth(secondPlayer);
        }
        firstPlayer.setFoodLevel(20);
        if (secondPlayer != null) {
            secondPlayer.setFoodLevel(20);
        }
        firstPlayer.setSaturation(20.0f);
        if (secondPlayer != null) {
            secondPlayer.setSaturation(20.0f);
        }
        final int countdownSeconds = Math.max(0, this.plugin.getConfig().getInt("duel.countdown-seconds", 5));
        firstPlayer.setInvulnerable(true);
        if (secondPlayer != null) {
            secondPlayer.setInvulnerable(true);
        }
        if (countdownSeconds <= 0) {
            this.startCombat(firstPlayer, secondPlayer, secondPlayerId, arena, kitName, testDuel);
            return;
        }
        session.startCountdown();
        BukkitTask[] taskHolder = new BukkitTask[1];
        taskHolder[0] = Bukkit.getScheduler().runTaskTimer((Plugin)this.plugin, new Runnable(){
            private int remaining;
            {
                this.remaining = countdownSeconds;
            }

            @Override
            public void run() {
                if (!firstPlayer.isOnline() || !DuelManager.this.isInDuel(firstPlayer.getUniqueId())
                    || secondPlayer != null && (!secondPlayer.isOnline() || !DuelManager.this.isInDuel(secondPlayer.getUniqueId()))) {
                    if (firstPlayer.isOnline()) {
                        firstPlayer.setInvulnerable(false);
                    }
                    if (secondPlayer != null && secondPlayer.isOnline()) {
                        secondPlayer.setInvulnerable(false);
                    }
                    taskHolder[0].cancel();
                    if (DuelManager.this.isInDuel(firstPlayer.getUniqueId())) {
                        if (!firstPlayer.isOnline()) {
                            DuelManager.this.endDuel(firstPlayer.getUniqueId(), "quit");
                        } else if (secondPlayer != null && !secondPlayer.isOnline()) {
                            DuelManager.this.endDuel(secondPlayer.getUniqueId(), "quit");
                        } else {
                            DuelManager.this.endDuel(firstPlayer.getUniqueId(), "cancelled");
                        }
                    }
                    return;
                }
                if (this.remaining <= 0) {
                    DuelManager.this.startCombat(firstPlayer, secondPlayer, secondPlayerId, arena, kitName, testDuel);
                    taskHolder[0].cancel();
                    return;
                }
                DuelManager.this.sendCountdownTitle(firstPlayer, this.remaining);
                if (secondPlayer != null) {
                    DuelManager.this.sendCountdownTitle(secondPlayer, this.remaining);
                }
                --this.remaining;
            }
        }, 0L, 20L);
    }

    public void endDuel(UUID playerId, String reason) {
        DuelSession session = this.sessionsByPlayer.get(playerId);
        if (session == null) {
            return;
        }
        UUID otherId = session.other(playerId);
        if (otherId != null) {
            this.endDuel(session, otherId, reason);
        }
    }

    public void endDuel(DuelSession session, UUID winnerId, String reason) {
        Player loser;
        this.sessionsByPlayer.remove(session.getFirstPlayer());
        this.sessionsByPlayer.remove(session.getSecondPlayer());
        UUID loserId = session.other(winnerId);
        String winnerName = session.isTestingPlayer(winnerId) ? "TESTING" : this.playerName(winnerId);
        String loserName = session.isTestingPlayer(loserId) ? "TESTING" : this.playerName(loserId);
        String reasonLabel = this.reasonLabel(reason, winnerName, loserName);
        Player first = Bukkit.getPlayer((UUID)session.getFirstPlayer());
        Player second = Bukkit.getPlayer((UUID)session.getSecondPlayer());
        boolean restoreOnEnd = this.plugin.getConfig().getBoolean("duel.restore-inventory-on-end", true);
        if (first != null && first.isOnline()) {
            first.setInvulnerable(false);
            if (restoreOnEnd) {
                session.getFirstSnapshot().restore(first);
            }
        }
        if (second != null && second.isOnline()) {
            second.setInvulnerable(false);
            if (restoreOnEnd) {
                session.getSecondSnapshot().restore(second);
            }
        }
        this.regionSnapshots.restore(session.getArena());
        this.expelSpectators(session);
        Player winner = Bukkit.getPlayer((UUID)winnerId);
        if (winner != null && winner.isOnline()) {
            this.messages.send((CommandSender)winner, "duel-ended-winner", "%winner%", winnerName, "%loser%", loserName, "%reason%", reasonLabel);
        }
        Player player = loser = session.getFirstPlayer().equals(winnerId) ? second : first;
        if (loser != null && loser.isOnline()) {
            this.messages.send((CommandSender)loser, "duel-ended-loser", "%winner%", winnerName, "%loser%", loserName, "%reason%", reasonLabel);
        }
        if (first != null && first.isOnline()) {
            this.showEndTitle(first, winnerId, winnerName, loserName, reason);
        }
        if (second != null && second.isOnline()) {
            this.showEndTitle(second, winnerId, winnerName, loserName, reason);
        }
        if (loserId != null && !session.isTestDuel()) {
            DuelEloUtil.EloResult eloPreview = null;
            if (this.plugin.getConfig().getBoolean("duel.elo.enabled", true) && this.plugin.getConfig().getBoolean("duel.elo.announce-change", true)) {
                eloPreview = this.stats.previewEloChange(winnerId, loserId);
            }
            this.stats.recordMatch(winnerId, loserId, session.getKitName(), session.getArena() == null ? "unknown" : session.getArena().getName(), reason, session.getDamageDealt(winnerId), session.getDamageTaken(winnerId), session.getDamageDealt(loserId), session.getDamageTaken(loserId));
            this.storeRematchOffer(winnerId, loserId, session.getKitName());
            this.applyPostMatchCooldown(winnerId, loserId);
            if (eloPreview != null) {
                if (winner != null && winner.isOnline()) {
                    this.messages.send((CommandSender)winner, "duel-elo-change", "%delta%", this.formatSigned(eloPreview.winnerDelta()), "%rating%", String.valueOf(eloPreview.winnerRating()));
                }
                if (loser != null && loser.isOnline()) {
                    this.messages.send((CommandSender)loser, "duel-elo-change", "%delta%", this.formatSigned(eloPreview.loserDelta()), "%rating%", String.valueOf(eloPreview.loserRating()));
                }
            }
        }
        Bukkit.getPluginManager().callEvent((Event)new DuelEndEvent(winnerId, loserId, session.getKitName(), session.getArena() == null ? "unknown" : session.getArena().getName(), reason));
        this.playConfiguredSound(winner, "duel.sounds.win");
        this.playConfiguredSound(loser, "duel.sounds.lose");
        if (winner != null && winner.isOnline() && this.plugin.getConfig().getBoolean("duel.fireworks-on-win", true)) {
            this.spawnWinFirework(winner.getLocation());
        }
        Arena arena = session.getArena();
        String kitName = session.getKitName();
        int endDelayTicks = Math.max(0, this.plugin.getConfig().getInt("duel.duel-end-command-delay-ticks", 20));
        Runnable dispatchEndHooks = () -> this.runCommandList("duel.duel-end-command", winner, loser, arena, kitName, reason, winnerName, loserName);
        if (endDelayTicks > 0) {
            Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, dispatchEndHooks, (long)endDelayTicks);
        } else {
            dispatchEndHooks.run();
        }
    }

    private void showEndTitle(Player player, UUID winnerId, String winnerName, String loserName, String reason) {
        boolean viewerWon = player.getUniqueId().equals(winnerId);
        String titleKey = viewerWon ? "duel-end-title-self-win" : "duel-end-title-other-win";
        String subtitleKey = this.endSubtitleKey(viewerWon, reason);
        String titleText = this.messages.plainKey(player, titleKey, "%player%", winnerName);
        String subtitleText = this.messages.plainKey(player, subtitleKey, "%player%", viewerWon ? loserName : winnerName);
        player.sendTitle(this.colorize(titleText), this.colorize(subtitleText), 0, 40, 12);
    }

    public void recordCombatDamage(UUID attackerId, UUID victimId, double damage) {
        if (attackerId == null || victimId == null || damage <= 0.0) {
            return;
        }
        DuelSession attackerSession = this.sessionsByPlayer.get(attackerId);
        DuelSession victimSession = this.sessionsByPlayer.get(victimId);
        if (attackerSession == null || victimSession == null || attackerSession != victimSession) {
            return;
        }
        attackerSession.recordDamage(attackerId, victimId, damage);
    }

    public boolean cancelOutgoingRequest(Player requester, String targetName) {
        DuelRequest request = this.requestsByRequester.get(requester.getUniqueId());
        if (request == null) {
            this.messages.send((CommandSender)requester, "cancel-no-active-request", new String[0]);
            return false;
        }
        if (targetName == null || !request.getTargetName().equalsIgnoreCase(targetName)) {
            this.messages.send((CommandSender)requester, "cancel-request-mismatch", "%player%", targetName == null ? "unknown" : targetName);
            return false;
        }
        this.removeRequestByTarget(request.getTarget());
        this.messages.send((CommandSender)requester, "cancelled-request", "%player%", request.getTargetName());
        Player target = Bukkit.getPlayer((UUID)request.getTarget());
        if (target != null && target.isOnline()) {
            this.messages.send((CommandSender)target, "cancelled-request-target", "%player%", requester.getName());
        }
        return true;
    }

    public void handleQuit(Player player) {
        if (this.isInDuel(player.getUniqueId()) && this.plugin.getConfig().getBoolean("behavior.end-match-on-quit", true)) {
            this.endDuel(player.getUniqueId(), "quit");
        }
        this.spectatingPlayers.remove(player.getUniqueId());
        this.pendingSettingInputs.remove(player.getUniqueId());
    }

    public void handleDeath(Player player) {
        DuelSession session = this.getSession(player.getUniqueId());
        if (session != null) {
            this.endDuel(player.getUniqueId(), "death");
        }
    }

    public void handleLethalDamage(Player player) {
        DuelSession session = this.getSession(player.getUniqueId());
        if (session != null) {
            this.endDuel(player.getUniqueId(), "death");
        }
    }

    public void openSettingsMenu(Player player) {
        int size = Math.max(27, this.menus.integer("menus.settings.size", this.plugin.getConfig().getInt("menus.settings-menu-size", 54)));
        Inventory inventory = Bukkit.createInventory((InventoryHolder)new SettingsMenuHolder(), (int)size, (String)this.menus.colored("menus.settings.title", "&8Duels Settings", new String[0]));
        SettingsMenuHolder holder = (SettingsMenuHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        this.populateSettingsMenu(inventory);
        if (this.menus.bool("menus.settings.filler.enabled", this.menus.bool("menus.filler.enabled", true))) {
            this.fillEmptyWithFiller(inventory, 0, size, "menus.settings.filler", this.menus.integer("menus.settings.entries.clear-inventory.slot", 10), this.menus.integer("menus.settings.entries.end-on-quit.slot", 12), this.menus.integer("menus.settings.entries.end-on-death.slot", 14), this.menus.integer("menus.settings.entries.hide-scoreboard.slot", 16), this.menus.integer("menus.settings.entries.request-timeout.slot", 28), this.menus.integer("menus.settings.entries.countdown.slot", 30), this.menus.integer("menus.settings.entries.arena-mode.slot", 32), this.menus.integer("menus.settings.entries.reload.slot", 34), this.menus.integer("menus.settings.entries.info.slot", 40), this.menus.integer("menus.settings.buttons.close.slot", 49));
        }
        player.openInventory(inventory);
    }

    public void populateSettingsMenu(Inventory inventory) {
        inventory.clear();
        inventory.setItem(this.menus.integer("menus.settings.entries.clear-inventory.slot", 10), this.toggleSettingItem("menus.settings.entries.clear-inventory", "duel.clear-inventory-before-duel", Material.LIME_DYE, Material.GRAY_DYE, "&aClear inventory before duel", "&7Status: &aEnabled\n&7Click to disable this setting.", "&cClear inventory before duel", "&7Status: &cDisabled\n&7Click to enable this setting."));
        inventory.setItem(this.menus.integer("menus.settings.entries.end-on-quit.slot", 12), this.toggleSettingItem("menus.settings.entries.end-on-quit", "behavior.end-match-on-quit", Material.LIME_DYE, Material.GRAY_DYE, "&aEnd match on quit", "&7Status: &aEnabled\n&7Click to disable this setting.", "&cEnd match on quit", "&7Status: &cDisabled\n&7Click to enable this setting."));
        inventory.setItem(this.menus.integer("menus.settings.entries.end-on-death.slot", 14), this.toggleSettingItem("menus.settings.entries.end-on-death", "behavior.end-match-on-lethal-damage", Material.LIME_DYE, Material.GRAY_DYE, "&aEnd match on lethal damage", "&7Status: &aEnabled\n&7Click to disable this setting.", "&cEnd match on lethal damage", "&7Status: &cDisabled\n&7Click to enable this setting."));
        inventory.setItem(this.menus.integer("menus.settings.entries.hide-scoreboard.slot", 16), this.toggleSettingItem("menus.settings.entries.hide-scoreboard", "duel.keep-scoreboard-hidden", Material.LIME_DYE, Material.GRAY_DYE, "&aKeep scoreboard hidden", "&7Status: &aEnabled\n&7Click to disable this setting.", "&cKeep scoreboard hidden", "&7Status: &cDisabled\n&7Click to enable this setting."));
        inventory.setItem(this.menus.integer("menus.settings.entries.request-timeout.slot", 28), this.menus.item("menus.settings.entries.request-timeout", Material.CLOCK, "&eRequest timeout", "&7Current: &f%value% seconds", "%value%", String.valueOf(this.plugin.getConfig().getInt("duel.request-timeout-seconds", 60))));
        inventory.setItem(this.menus.integer("menus.settings.entries.countdown.slot", 30), this.menus.item("menus.settings.entries.countdown", Material.REDSTONE, "&eCountdown length", "&7Current: &f%value% seconds", "%value%", String.valueOf(this.plugin.getConfig().getInt("duel.countdown-seconds", 5))));
        inventory.setItem(this.menus.integer("menus.settings.entries.arena-mode.slot", 32), this.menus.item("menus.settings.entries.arena-mode", Material.COMPASS, "&eArena selection mode", "&7Current: &f%mode%", "%mode%", this.arenaSelectionLabel()));
        inventory.setItem(this.menus.integer("menus.settings.entries.reload.slot", 34), this.menus.item("menus.settings.entries.reload", Material.BOOK, "&aReload configs", "&7Reload config.yml, messages.yml, menu.yml, arenas.yml and kits.yml", new String[0]));
        inventory.setItem(this.menus.integer("menus.settings.entries.info.slot", 40), this.menus.item("menus.settings.entries.info", Material.SUNFLOWER, "&bArenas and kits", "&7Open a browser of all arenas and kits.", new String[0]));
        inventory.setItem(this.menus.integer("menus.settings.buttons.close.slot", 49), this.menus.item("menus.settings.buttons.close", Material.BARRIER, "&cClose", "&7Close this menu", new String[0]));
    }

    public void handleSettingsClick(Player player, int slot) {
        if (slot == this.menus.integer("menus.settings.entries.clear-inventory.slot", 10)) {
            boolean enabled = this.toggleBoolean("duel.clear-inventory-before-duel");
            this.messages.send((CommandSender)player, "settings-toggle-updated", "%setting%", "Clear inventory before duel", "%state%", enabled ? "Enabled" : "Disabled");
        } else if (slot == this.menus.integer("menus.settings.entries.end-on-quit.slot", 12)) {
            boolean enabled = this.toggleBoolean("behavior.end-match-on-quit");
            this.messages.send((CommandSender)player, "settings-toggle-updated", "%setting%", "End match on quit", "%state%", enabled ? "Enabled" : "Disabled");
        } else if (slot == this.menus.integer("menus.settings.entries.end-on-death.slot", 14)) {
            boolean enabled = this.toggleBoolean("behavior.end-match-on-lethal-damage");
            this.messages.send((CommandSender)player, "settings-toggle-updated", "%setting%", "End match on lethal damage", "%state%", enabled ? "Enabled" : "Disabled");
        } else if (slot == this.menus.integer("menus.settings.entries.hide-scoreboard.slot", 16)) {
            boolean enabled = this.toggleBoolean("duel.keep-scoreboard-hidden");
            this.messages.send((CommandSender)player, "settings-toggle-updated", "%setting%", "Keep scoreboard hidden", "%state%", enabled ? "Enabled" : "Disabled");
        } else {
            if (slot == this.menus.integer("menus.settings.entries.request-timeout.slot", 28)) {
                this.beginSettingInput(player, SettingInputTarget.REQUEST_TIMEOUT);
                return;
            }
            if (slot == this.menus.integer("menus.settings.entries.countdown.slot", 30)) {
                this.beginSettingInput(player, SettingInputTarget.COUNTDOWN);
                return;
            }
            if (slot == this.menus.integer("menus.settings.entries.arena-mode.slot", 32)) {
                String mode = this.cycleArenaSelection();
                this.messages.send((CommandSender)player, "settings-arena-mode-updated", "%mode%", mode);
            } else if (slot == this.menus.integer("menus.settings.entries.reload.slot", 34)) {
                this.reloadAll();
                this.messages.send((CommandSender)player, "restart-required-settings-note", new String[0]);
            } else {
                if (slot == this.menus.integer("menus.settings.entries.info.slot", 40)) {
                    this.openArenaOverviewMenu(player, 0);
                    return;
                }
                if (slot == this.menus.integer("menus.settings.buttons.close.slot", 49)) {
                    player.closeInventory();
                    return;
                }
                return;
            }
        }
        this.openSettingsMenu(player);
    }

    public void openArenaOverviewMenu(Player player, int page) {
        List<ItemStack> entries = this.buildOverviewEntries();
        int size = Math.max(27, this.menus.integer("menus.overview.size", 54));
        int usableSlots = Math.min(size, 45);
        int totalPages = Math.max(1, (int)Math.ceil((double)Math.max(1, entries.size()) / (double)usableSlots));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        Inventory inventory = Bukkit.createInventory((InventoryHolder)new OverviewMenuHolder(safePage), (int)size, (String)this.menus.colored("menus.overview.title", "&8Arenas & Kits", new String[0]));
        OverviewMenuHolder holder = (OverviewMenuHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        int start = safePage * usableSlots;
        for (int index = 0; index < usableSlots && start + index < entries.size(); ++index) {
            inventory.setItem(index, entries.get(start + index));
        }
        if (safePage > 0) {
            inventory.setItem(this.menus.integer("menus.overview.buttons.previous-page.slot", 45), this.menus.item("menus.overview.buttons.previous-page", Material.ARROW, "&ePrevious Page", "&7Go to the previous page.", new String[0]));
        }
        if (safePage + 1 < totalPages) {
            inventory.setItem(this.menus.integer("menus.overview.buttons.next-page.slot", 53), this.menus.item("menus.overview.buttons.next-page", Material.ARROW, "&eNext Page", "&7Go to the next page.", new String[0]));
        }
        inventory.setItem(this.menus.integer("menus.overview.buttons.back.slot", 48), this.menus.item("menus.overview.buttons.back", Material.OAK_DOOR, "&eBack", "&7Back to settings", new String[0]));
        inventory.setItem(this.menus.integer("menus.overview.buttons.close.slot", 49), this.menus.item("menus.overview.buttons.close", Material.BARRIER, "&cClose", "&7Close this browser.", new String[0]));
        if (this.menus.bool("menus.overview.filler.enabled", this.menus.bool("menus.filler.enabled", true))) {
            this.fillEmptyWithFiller(inventory, 0, size, "menus.overview.filler", this.menus.integer("menus.overview.buttons.previous-page.slot", 45), this.menus.integer("menus.overview.buttons.next-page.slot", 53), this.menus.integer("menus.overview.buttons.back.slot", 48), this.menus.integer("menus.overview.buttons.close.slot", 49));
        }
        player.openInventory(inventory);
    }

    public void handleOverviewClick(Player player, int slot, int page) {
        int previousSlot = this.menus.integer("menus.overview.buttons.previous-page.slot", 45);
        int nextSlot = this.menus.integer("menus.overview.buttons.next-page.slot", 53);
        int backSlot = this.menus.integer("menus.overview.buttons.back.slot", 48);
        int closeSlot = this.menus.integer("menus.overview.buttons.close.slot", 49);
        if (slot == previousSlot) {
            this.openArenaOverviewMenu(player, page - 1);
            return;
        }
        if (slot == nextSlot) {
            this.openArenaOverviewMenu(player, page + 1);
            return;
        }
        if (slot == backSlot) {
            this.openSettingsMenu(player);
            return;
        }
        if (slot == closeSlot) {
            player.closeInventory();
            return;
        }
        int usableSlots = Math.min(Math.max(27, this.menus.integer("menus.overview.size", 54)), 45);
        int arenaIndex = page * usableSlots + slot;
        List<Arena> arenas = new ArrayList<>(this.arenaManager.getArenas());
        if (slot < usableSlots && arenaIndex >= 0 && arenaIndex < arenas.size()) {
            Arena arena = arenas.get(arenaIndex);
            if (!arena.hasRegion()) {
                this.messages.send((CommandSender)player, "arena-region-corners-missing", "%arena%", arena.getName());
            } else {
                boolean enabled = !arena.isRegionRestoreEnabled();
                arena.setRegionRestoreEnabled(enabled);
                this.arenaManager.save();
                this.messages.send((CommandSender)player, "settings-toggle-updated", "%setting%", "Region restore for " + arena.getName(), "%state%", enabled ? "Enabled" : "Disabled");
            }
            this.openArenaOverviewMenu(player, page);
        }
    }

    public void reloadAll() {
        this.plugin.reloadConfig();
        this.messages.reload();
        this.menus.reload();
        this.arenaManager.load();
        this.kitManager.load();
    }

    private boolean toggleBoolean(String path) {
        boolean updated = !this.plugin.getConfig().getBoolean(path, true);
        this.plugin.getConfig().set(path, (Object)updated);
        this.plugin.saveConfig();
        return updated;
    }

    private String cycleArenaSelection() {
        String normalized;
        String current = this.plugin.getConfig().getString("duel.arena-selection", "round-robin");
        String next = switch (normalized = current == null ? "random" : current.toLowerCase()) {
            case "random" -> "round-robin";
            case "round-robin" -> "first-ready";
            default -> "random";
        };
        this.plugin.getConfig().set("duel.arena-selection", (Object)next);
        this.plugin.saveConfig();
        return this.arenaSelectionLabel();
    }

    private void teleportForDuel(Player player, Location location) {
        if (location != null && location.getWorld() != null) {
            player.teleport(location.clone());
        }
    }

    private void setFullHealth(Player player) {
        player.setHealth(20.0);
    }

    public Collection<DuelRequest> getRequests() {
        return Collections.unmodifiableCollection(this.requestsByTarget.values());
    }

    private void expireRequest(UUID targetId) {
        DuelRequest request = this.removeRequestByTarget(targetId);
        if (request == null) {
            return;
        }
        Player challenger = Bukkit.getPlayer((UUID)request.getRequester());
        Player target = Bukkit.getPlayer((UUID)targetId);
        if (challenger != null && challenger.isOnline()) {
            this.messages.send((CommandSender)challenger, "challenge-expired", new String[0]);
        }
        if (target != null && target.isOnline()) {
            this.messages.send((CommandSender)target, "challenge-expired-target", new String[0]);
        }
    }

    private void storeRequest(DuelRequest request) {
        DuelRequest existingRequester;
        DuelRequest existingTarget = this.requestsByTarget.remove(request.getTarget());
        if (existingTarget != null && existingTarget.getExpirationTask() != null) {
            existingTarget.getExpirationTask().cancel();
        }
        if ((existingRequester = this.requestsByRequester.remove(request.getRequester())) != null && existingRequester.getExpirationTask() != null) {
            existingRequester.getExpirationTask().cancel();
        }
        this.requestsByTarget.put(request.getTarget(), request);
        this.requestsByRequester.put(request.getRequester(), request);
    }

    private DuelRequest removeRequestByTarget(UUID targetId) {
        DuelRequest request = this.requestsByTarget.remove(targetId);
        if (request != null) {
            this.requestsByRequester.remove(request.getRequester());
        }
        return request;
    }

    private String state(boolean enabled) {
        return enabled ? "&aEnabled" : "&cDisabled";
    }

    private ItemStack toggleSettingItem(String path, String configPath, Material enabledMaterial, Material disabledMaterial, String enabledName, String enabledLore, String disabledName, String disabledLore) {
        boolean enabled = this.plugin.getConfig().getBoolean(configPath, true);
        String variantPath = path + (enabled ? ".enabled" : ".disabled");
        String status = this.state(enabled);
        String statusWord = enabled ? "enabled" : "disabled";
        return this.menus.item(variantPath, enabled ? enabledMaterial : disabledMaterial, enabled ? enabledName : disabledName, enabled ? enabledLore : disabledLore, "%state%", status, "%status%", status, "%state_word%", statusWord);
    }

    private ItemStack kitPreviewItem(DuelKit kit) {
        ItemStack item = kit == null ? new ItemStack(Material.DIAMOND_SWORD) : kit.getPreviewIcon();
        ItemMeta meta = item.getItemMeta();
        if (meta != null && kit != null) {
            meta.setDisplayName(this.colorize("&f" + kit.getName()));
            meta.setLore(List.of(this.colorize("&7Click to challenge with this kit.")));
            meta.getPersistentDataContainer().set(this.kitNameKey, PersistentDataType.STRING, kit.getName());
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack button(Material material, String name, String lore) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(this.colorize(name));
            meta.setLore(List.of(this.colorize(lore)));
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createFiller(String pathPrefix) {
        Material material = this.menus.material(pathPrefix + ".material", this.menus.material("menus.filler.material", Material.GRAY_STAINED_GLASS_PANE));
        ItemStack filler = new ItemStack(material);
        ItemMeta meta = filler.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(this.colorize(this.menus.string(pathPrefix + ".name", this.menus.string("menus.filler.name", " "))));
            filler.setItemMeta(meta);
        }
        return filler;
    }

    private void fillEmptyWithFiller(Inventory inventory, int startInclusive, int size, String fillerPath, int ... excludedSlots) {
        Set excluded = Arrays.stream(excludedSlots).boxed().collect(Collectors.toSet());
        for (int index = startInclusive; index < size; ++index) {
            if (excluded.contains(index) || inventory.getItem(index) != null) continue;
            inventory.setItem(index, this.createFiller(fillerPath));
        }
    }

    public NamespacedKey getKitNameKey() {
        return this.kitNameKey;
    }

    public NamespacedKey getArenaNameKey() {
        return this.arenaNameKey;
    }

    public NamespacedKey getRandomArenaKey() {
        return this.randomArenaKey;
    }

    public int arenaSelectionPreviousSlot(int size) {
        return this.menus.integer("menus.arena-selection.buttons.previous-page.slot", size - 9);
    }

    public int arenaSelectionNextSlot(int size) {
        return this.menus.integer("menus.arena-selection.buttons.next-page.slot", size - 1);
    }

    public int arenaSelectionRandomSlot(int size) {
        return this.menus.integer("menus.arena-selection.buttons.random.slot", size - 5);
    }

    public int arenaSelectionCancelSlot(int size) {
        return this.menus.integer("menus.arena-selection.buttons.cancel.slot", size - 6);
    }

    public boolean hasAvailableArena() {
        return this.hasAvailableArena(false);
    }

    private boolean hasAvailableArena(Player player) {
        return this.hasAvailableArena(this.hasDuelAdminAccess(player));
    }

    private boolean hasAvailableArena(boolean includeDisabled) {
        if (this.arenaManager.getArenas().stream().noneMatch(arena -> arena.isReady() && (includeDisabled || !arena.isDisabled()))) {
            return false;
        }
        if (!this.plugin.getConfig().getBoolean("duel.block-duels-when-arenas-busy", true)) {
            return true;
        }
        return !this.freeArenas(includeDisabled).isEmpty();
    }

    public int getFreeArenaCount() {
        return this.freeArenas().size();
    }

    public int getBusyArenaCount() {
        return Math.max(0, this.arenaManager.getArenas().size() - this.getFreeArenaCount());
    }

    public int getTotalArenaCount() {
        return this.arenaManager.getArenas().size();
    }

    public int getActiveDuelCount() {
        return this.sessionsByPlayer.size() / 2;
    }

    public int getDuelingUserCount() {
        return this.sessionsByPlayer.size();
    }

    public int getPendingRequestCount() {
        return this.requestsByTarget.size();
    }

    public int getSpectatorCount() {
        return this.spectatingPlayers.size();
    }

    public List<DuelSession> getActiveSessions() {
        return List.copyOf(new LinkedHashSet<DuelSession>(this.sessionsByPlayer.values()));
    }

    public int kitSelectionPreviousSlot(int size) {
        return this.menus.integer("menus.kit-selection.buttons.previous-page.slot", size - 9);
    }

    public int kitSelectionNextSlot(int size) {
        return this.menus.integer("menus.kit-selection.buttons.next-page.slot", size - 1);
    }

    public int kitSelectionCancelSlot(int size) {
        return this.menus.integer("menus.kit-selection.buttons.cancel.slot", size - 5);
    }

    public int kitViewCloseSlot() {
        return this.menus.integer("menus.kit-view.buttons.close.slot", 45);
    }

    public boolean isAwaitingSettingInput(UUID playerId) {
        return this.pendingSettingInputs.containsKey(playerId);
    }

    public void handleSettingChatInput(Player player, String input) {
        int value;
        String trimmed;
        SettingInputTarget target = this.pendingSettingInputs.remove(player.getUniqueId());
        if (target == null) {
            return;
        }
        String string = trimmed = input == null ? "" : input.trim();
        if (trimmed.equalsIgnoreCase("cancel")) {
            this.messages.send((CommandSender)player, "settings-input-cancelled", new String[0]);
            this.openSettingsMenu(player);
            return;
        }
        try {
            value = Integer.parseInt(trimmed);
        }
        catch (NumberFormatException exception) {
            this.messages.send((CommandSender)player, "settings-input-invalid", "%value%", trimmed);
            this.beginSettingInput(player, target);
            return;
        }
        if (target == SettingInputTarget.REQUEST_TIMEOUT) {
            if (value < 1 || value > 3600) {
                this.messages.send((CommandSender)player, "settings-input-range-timeout", new String[0]);
                this.beginSettingInput(player, target);
                return;
            }
            this.plugin.getConfig().set("duel.request-timeout-seconds", (Object)value);
            this.plugin.saveConfig();
            this.messages.send((CommandSender)player, "settings-input-saved-timeout", "%value%", String.valueOf(value));
            this.openSettingsMenu(player);
            return;
        }
        if (value < 0 || value > 60) {
            this.messages.send((CommandSender)player, "settings-input-range-countdown", new String[0]);
            this.beginSettingInput(player, target);
            return;
        }
        this.plugin.getConfig().set("duel.countdown-seconds", (Object)value);
        this.plugin.saveConfig();
        this.messages.send((CommandSender)player, "settings-input-saved-countdown", "%value%", String.valueOf(value));
        this.openSettingsMenu(player);
    }

    private void beginSettingInput(Player player, SettingInputTarget target) {
        this.pendingSettingInputs.put(player.getUniqueId(), target);
        player.closeInventory();
        if (target == SettingInputTarget.REQUEST_TIMEOUT) {
            this.messages.send((CommandSender)player, "settings-input-prompt-timeout", "%current%", String.valueOf(this.plugin.getConfig().getInt("duel.request-timeout-seconds", 60)));
            return;
        }
        this.messages.send((CommandSender)player, "settings-input-prompt-countdown", "%current%", String.valueOf(this.plugin.getConfig().getInt("duel.countdown-seconds", 5)));
    }

    private Arena chooseArena() {
        List<Arena> arenas = this.freeArenas();
        if (arenas.isEmpty()) {
            return null;
        }
        String selection = this.plugin.getConfig().getString("duel.arena-selection", "random");
        Arena selected = ArenaSelectionUtil.pickArena(arenas, selection, this.arenaSelectionIndex, this.random);
        if (selected != null && "round-robin".equalsIgnoreCase(selection)) {
            this.arenaSelectionIndex = ArenaSelectionUtil.nextRoundRobinIndex(this.arenaSelectionIndex, arenas.size());
        }
        return selected;
    }

    private String arenaSelectionLabel() {
        String selection = this.plugin.getConfig().getString("duel.arena-selection", "random");
        if (selection == null) {
            return "Random";
        }
        return switch (selection.toLowerCase()) {
            case "round-robin" -> "Round Robin";
            case "first-ready" -> "First Ready";
            default -> "Random";
        };
    }

    private List<ItemStack> buildOverviewEntries() {
        ArrayList<ItemStack> entries = new ArrayList<ItemStack>();
        for (Arena arena : this.arenaManager.getArenas()) {
            entries.add(this.createArenaItem(arena));
        }
        for (String kitName : this.kitManager.getKitNames()) {
            DuelKit kit = this.kitManager.getKit(kitName);
            if (kit == null) continue;
            entries.add(this.createKitItem(kit));
        }
        if (entries.isEmpty()) {
            ItemStack empty = new ItemStack(Material.BARRIER);
            ItemMeta meta = empty.getItemMeta();
            if (meta != null) {
                meta.setDisplayName(this.colorize("&cNo arenas or kits found"));
                meta.setLore(List.of(this.colorize("&7Create arenas and kits to populate this browser.")));
                empty.setItemMeta(meta);
            }
            entries.add(empty);
        }
        return entries;
    }

    private ItemStack createArenaItem(Arena arena) {
        Material material = this.menus.material("menus.overview.arena-item.material", Material.PAPER);
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        if (meta != null) {
            meta.setDisplayName(this.menus.colored("menus.overview.arena-item.name", "&a%arena%", "%arena%", arena.getName()));
            List<String> lore = new ArrayList<>(this.menus.lore("menus.overview.arena-item.lore", "", "%world%", arena.getWorldName() == null ? "unset" : arena.getWorldName(), "%status%", arena.isReady() ? "ready" : "not ready", "%spawn1%", this.formatLocation(arena.getSpawnOne()), "%spawn2%", this.formatLocation(arena.getSpawnTwo())));
            lore.add(this.colorize("&7Region reset: " + (arena.isRegionRestoreEnabled() ? "&aEnabled" : "&cDisabled")));
            lore.add(this.colorize(arena.hasRegion() ? "&eClick to toggle region reset." : "&cSet both region corners to enable reset."));
            meta.setLore(lore);
            item.setItemMeta(meta);
        }
        return item;
    }

    private ItemStack createKitItem(DuelKit kit) {
        ItemMeta meta;
        ItemStack item = kit.getPreviewIcon();
        if (item == null) {
            item = new ItemStack(this.menus.material("menus.overview.kit-item.material", Material.DIAMOND_SWORD));
        }
        if ((meta = item.getItemMeta()) != null) {
            int count = 0;
            for (ItemStack stack : kit.getStorageContents()) {
                if (stack == null || stack.getType() == Material.AIR) continue;
                ++count;
            }
            meta.setDisplayName(this.menus.colored("menus.overview.kit-item.name", "&b%kit%", "%kit%", kit.getName()));
            meta.setLore(this.menus.lore("menus.overview.kit-item.lore", "", "%kit%", kit.getName(), "%preview%", item.getType().name(), "%count%", String.valueOf(count)));
            item.setItemMeta(meta);
        }
        return item;
    }

    private String formatLocation(Location location) {
        if (location == null || location.getWorld() == null) {
            return "unset";
        }
        return location.getWorld().getName() + " @ " + location.getBlockX() + ", " + location.getBlockY() + ", " + location.getBlockZ();
    }

    private List<Arena> freeArenas() {
        return this.freeArenas(false);
    }

    private List<Arena> freeArenas(boolean includeDisabled) {
        Set occupied = this.sessionsByPlayer.values().stream().map(session -> session.getArena().getName().toLowerCase()).collect(Collectors.toSet());
        return this.arenaManager.getArenas().stream()
            .filter(Arena::isReady)
            .filter(arena -> includeDisabled || !arena.isDisabled())
            .filter(arena -> !occupied.contains(arena.getName().toLowerCase()))
            .toList();
    }

    private boolean hasDuelAdminAccess(Player player) {
        return player.hasPermission("cduels.admin") || player.hasPermission("cduels.command.dueladmin");
    }

    private void startCombat(Player firstPlayer, Player secondPlayer, UUID secondPlayerId, Arena arena, String kitName, boolean testDuel) {
        this.finishCountdown(firstPlayer, secondPlayer, arena, kitName);
        Bukkit.getPluginManager().callEvent((Event)new DuelStartEvent(firstPlayer.getUniqueId(), secondPlayerId, kitName, arena.getName()));
        this.playConfiguredSound(firstPlayer, "duel.sounds.start");
        this.playConfiguredSound(secondPlayer, "duel.sounds.start");
        this.runCommandList(
            "duel.duel-start-command",
            firstPlayer,
            secondPlayer,
            arena,
            kitName,
            "",
            null,
            testDuel ? "TESTING" : null
        );
    }

    private void finishCountdown(Player firstPlayer, Player secondPlayer, Arena arena, String kitName) {
        DuelSession session = this.getSession(firstPlayer.getUniqueId());
        if (session != null) {
            session.finishCountdown();
        }
        if (!firstPlayer.isOnline() || secondPlayer != null && !secondPlayer.isOnline()) {
            firstPlayer.setInvulnerable(false);
            if (secondPlayer != null) {
                secondPlayer.setInvulnerable(false);
            }
            return;
        }
        firstPlayer.setInvulnerable(false);
        if (secondPlayer != null) {
            secondPlayer.setInvulnerable(false);
        }
        this.messages.send((CommandSender)firstPlayer, "duel-started", "%arena%", arena.getName(), "%kit%", kitName);
        if (secondPlayer != null) {
            this.messages.send((CommandSender)secondPlayer, "duel-started", "%arena%", arena.getName(), "%kit%", kitName);
        }
    }

    private void runCommandList(String configPath, Player primaryPlayer, Player secondaryPlayer, Arena arena, String kitName, String reason, String primaryNameOverride, String secondaryNameOverride) {
        List<String> commands = this.readCommandList(configPath);
        if (commands.isEmpty()) {
            if (this.plugin.getConfig().getBoolean("duel.command-hooks.debug", false)) {
                this.plugin.getLogger().info("[CommandHooks] No commands configured at " + configPath);
            }
            return;
        }
        String primaryName = primaryNameOverride != null && !primaryNameOverride.isBlank() ? primaryNameOverride : (primaryPlayer == null ? "" : primaryPlayer.getName());
        String secondaryName = secondaryNameOverride != null && !secondaryNameOverride.isBlank() ? secondaryNameOverride : (secondaryPlayer == null ? "" : secondaryPlayer.getName());
        boolean debug = this.plugin.getConfig().getBoolean("duel.command-hooks.debug", false);
        for (String commandLine : commands) {
            if (commandLine == null || commandLine.isBlank()) continue;
            Map<String, String> placeholders = DuelCommandHookUtil.duelPlaceholders(arena == null ? "" : arena.getName(), kitName, reason, primaryName, secondaryName);
            String resolved = this.messages.plain(primaryPlayer, DuelCommandHookUtil.applyPlaceholders(commandLine, placeholders), new String[0]);
            String command = DuelCommandHookUtil.normalizeCommand(resolved);
            if (debug) {
                this.plugin.getLogger().info("[CommandHooks] " + configPath + " -> " + command);
            }
            try {
                Bukkit.dispatchCommand((CommandSender)Bukkit.getConsoleSender(), (String)command);
            }
            catch (Exception exception) {
                this.plugin.getLogger().warning("[CommandHooks] Failed to run '" + command + "': " + exception.getMessage());
            }
        }
    }

    private List<String> readCommandList(String configPath) {
        return DuelCommandHookUtil.readCommands(this.plugin.getConfig(), configPath);
    }

    private void sendCountdownTitle(Player player, int seconds) {
        String titleText = this.plugin.getConfig().getString("duel.countdown-title", "&e%seconds%").replace("%seconds%", String.valueOf(seconds));
        String subtitleText = this.plugin.getConfig().getString("duel.countdown-subtitle", "&7Get ready");
        player.sendTitle(this.colorize(titleText), this.colorize(subtitleText), 0, 20, 0);
    }

    private String colorize(String text) {
        return ChatColor.translateAlternateColorCodes((char)'&', (String)(text == null ? "" : text));
    }

    private Location duelCenter(Arena arena) {
        Location spawnOne = arena.getSpawnOne();
        Location spawnTwo = arena.getSpawnTwo();
        if (spawnOne != null && spawnTwo != null && spawnOne.getWorld() != null) {
            Vector midpoint = spawnOne.toVector().add(spawnTwo.toVector()).multiply(0.5);
            return new Location(spawnOne.getWorld(), midpoint.getX(), midpoint.getY() + 2.0, midpoint.getZ(), spawnOne.getYaw(), spawnOne.getPitch());
        }
        return spawnOne != null ? spawnOne.clone().add(0.0, 2.0, 0.0) : (spawnTwo == null ? null : spawnTwo.clone().add(0.0, 2.0, 0.0));
    }

    private String playerName(UUID playerId) {
        if (playerId == null) {
            return "unknown";
        }
        Player online = Bukkit.getPlayer((UUID)playerId);
        if (online != null) {
            return online.getName();
        }
        return playerId.toString().substring(0, 8);
    }

    private String reasonLabel(String reason, String winnerName, String loserName) {
        if (reason == null || reason.isBlank()) {
            return winnerName + " won";
        }
        return switch (reason.toLowerCase()) {
            case "left" -> loserName + " left";
            case "quit" -> loserName + " quit";
            case "death" -> loserName + " died";
            case "walked-out" -> loserName + " walked out";
            default -> Character.toUpperCase(reason.charAt(0)) + reason.substring(1).toLowerCase();
        };
    }

    private String endSubtitleKey(boolean viewerWon, String reason) {
        String normalized;
        String string = normalized = reason == null ? "other-ended" : reason.toLowerCase();
        if (viewerWon) {
            return switch (normalized) {
                case "death" -> "duel-end-subtitle-other-died";
                case "quit" -> "duel-end-subtitle-other-quit";
                case "left" -> "duel-end-subtitle-other-left";
                default -> "duel-end-subtitle-other-ended";
            };
        }
        return switch (normalized) {
            case "death" -> "duel-end-subtitle-self-died";
            case "quit" -> "duel-end-subtitle-self-quit";
            case "left" -> "duel-end-subtitle-self-left";
            default -> "duel-end-subtitle-self-lost";
        };
    }

    public int getQueueSize() {
        return this.matchQueue.size();
    }

    public boolean joinQueue(Player player) {
        if (!this.plugin.getConfig().getBoolean("duel.queue.enabled", true)) {
            this.messages.send((CommandSender)player, "queue-disabled", new String[0]);
            return false;
        }
        if (this.isInDuel(player.getUniqueId())) {
            this.messages.send((CommandSender)player, "duel-in-progress", new String[0]);
            return false;
        }
        if (!this.canSendChallenges(player)) {
            this.messages.send((CommandSender)player, "duel-requests-disabled-self", new String[0]);
            return false;
        }
        if (this.matchQueue.contains(player.getUniqueId())) {
            this.messages.send((CommandSender)player, "queue-already-joined", new String[0]);
            return false;
        }
        if (!this.hasAvailableArena()) {
            this.messages.send((CommandSender)player, "no-free-arenas", new String[0]);
            return false;
        }
        this.matchQueue.addLast(player.getUniqueId());
        this.messages.send((CommandSender)player, "queue-joined", "%position%", String.valueOf(this.matchQueue.size()));
        this.attemptQueuePair();
        return true;
    }

    public boolean leaveQueue(Player player) {
        boolean removed = this.matchQueue.removeIf(id -> id.equals(player.getUniqueId()));
        if (!removed) {
            this.messages.send((CommandSender)player, "queue-not-joined", new String[0]);
            return false;
        }
        this.messages.send((CommandSender)player, "queue-left", new String[0]);
        return true;
    }

    public boolean toggleDuelRequests(Player player) {
        UUID playerId = player.getUniqueId();
        if (this.duelRequestsDisabled.remove(playerId)) {
            this.messages.send((CommandSender)player, "duel-requests-enabled", new String[0]);
            return true;
        }
        this.duelRequestsDisabled.add(playerId);
        this.messages.send((CommandSender)player, "duel-requests-disabled", new String[0]);
        return false;
    }

    public boolean isDuelRequestsEnabled(UUID playerId) {
        return !this.duelRequestsDisabled.contains(playerId);
    }

    public boolean ignorePlayer(Player player, String targetName) {
        Player target = Bukkit.getPlayerExact((String)targetName);
        if (target == null || !target.isOnline()) {
            this.messages.send((CommandSender)player, "player-not-found", new String[0]);
            return false;
        }
        if (player.getUniqueId().equals(target.getUniqueId())) {
            this.messages.send((CommandSender)player, "self-duel", new String[0]);
            return false;
        }
        Set ignored = this.ignoredTargets.computeIfAbsent(player.getUniqueId(), key -> new HashSet());
        if (ignored.add(target.getUniqueId())) {
            this.messages.send((CommandSender)player, "duel-ignore-added", "%player%", target.getName());
            return true;
        }
        ignored.remove(target.getUniqueId());
        if (ignored.isEmpty()) {
            this.ignoredTargets.remove(player.getUniqueId());
        }
        this.messages.send((CommandSender)player, "duel-ignore-removed", "%player%", target.getName());
        return false;
    }

    public boolean requestRematch(Player player) {
        RematchOffer offer = this.rematchOffers.get(player.getUniqueId());
        long now = System.currentTimeMillis();
        if (offer == null || offer.isExpired(now)) {
            this.messages.send((CommandSender)player, "rematch-unavailable", new String[0]);
            return false;
        }
        Player opponent = Bukkit.getPlayer((UUID)offer.opponentId());
        if (opponent == null || !opponent.isOnline()) {
            this.messages.send((CommandSender)player, "player-not-found", new String[0]);
            return false;
        }
        if (this.isInDuel(player.getUniqueId()) || this.isInDuel(opponent.getUniqueId())) {
            this.messages.send((CommandSender)player, "duel-in-progress", new String[0]);
            return false;
        }
        if (!this.hasAvailableArena()) {
            this.messages.send((CommandSender)player, "no-free-arenas", new String[0]);
            return false;
        }
        DuelRequest request = new DuelRequest(player.getUniqueId(), opponent.getUniqueId(), opponent.getName(), offer.kitName());
        this.storeRequest(request);
        int timeoutSeconds = Math.max(1, this.plugin.getConfig().getInt("duel.request-timeout-seconds", 60));
        request.setExpirationTask(Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> this.expireRequest(opponent.getUniqueId()), (long)timeoutSeconds * 20L));
        this.messages.send((CommandSender)player, "rematch-sent", "%player%", opponent.getName(), "%kit%", offer.kitName(), "%arena%", "random");
        this.messages.sendClickable(opponent, "challenge-received", "%player%", player.getName(), "%kit%", offer.kitName(), "%arena%", "random");
        return true;
    }

    public boolean forceEndDuel(Player admin, String targetName) {
        Player target = Bukkit.getPlayerExact((String)targetName);
        if (target == null || !target.isOnline()) {
            this.messages.send((CommandSender)admin, "player-not-found", new String[0]);
            return false;
        }
        if (!this.isInDuel(target.getUniqueId())) {
            this.messages.send((CommandSender)admin, "not-in-duel", new String[0]);
            return false;
        }
        this.endDuel(target.getUniqueId(), "force");
        this.messages.send((CommandSender)admin, "duel-force-ended", "%player%", target.getName());
        return true;
    }

    public void testCommandHooks(Player admin, String phase, String arenaName) {
        String resolvedArena;
        Arena arena = this.arenaManager.getArena(arenaName);
        if (arena == null) {
            arena = this.arenaManager.getArenas().stream().findFirst().orElse(null);
        }
        String kit = this.kitManager.getKitNames().isEmpty() ? "default" : this.kitManager.getKitNames().get(0);
        String string = resolvedArena = arena == null ? "test-arena" : arena.getName();
        if ("start".equalsIgnoreCase(phase)) {
            this.runCommandList("duel.duel-start-command", admin, admin, arena, kit, "test", admin.getName(), "TestOpponent");
            this.messages.send((CommandSender)admin, "testhooks-ran", "%phase%", "start", "%arena%", resolvedArena);
            return;
        }
        this.runCommandList("duel.duel-end-command", admin, admin, arena, kit, "test", admin.getName(), "TestOpponent");
        this.messages.send((CommandSender)admin, "testhooks-ran", "%phase%", "end", "%arena%", resolvedArena);
    }

    private void attemptQueuePair() {
        while (this.matchQueue.size() >= 2) {
            UUID firstId = this.matchQueue.pollFirst();
            UUID secondId = this.matchQueue.pollFirst();
            if (firstId == null || secondId == null) {
                return;
            }
            Player first = Bukkit.getPlayer((UUID)firstId);
            Player second = Bukkit.getPlayer((UUID)secondId);
            if (first == null || !first.isOnline() || second == null || !second.isOnline()) continue;
            if (this.isInDuel(firstId) || this.isInDuel(secondId) || !this.hasAvailableArena()) {
                if (first.isOnline() && !this.isInDuel(firstId)) {
                    this.matchQueue.addLast(firstId);
                }
                if (second.isOnline() && !this.isInDuel(secondId)) {
                    this.matchQueue.addLast(secondId);
                }
                return;
            }
            this.messages.send((CommandSender)first, "queue-match-found", "%player%", second.getName());
            this.messages.send((CommandSender)second, "queue-match-found", "%player%", first.getName());
            this.openKitSelection(first, second);
        }
    }

    private boolean canSendChallenges(Player player) {
        return player != null && (player.hasPermission("cduels.bypass.requests-disabled") || this.isDuelRequestsEnabled(player.getUniqueId()));
    }

    private boolean canReceiveChallenges(Player player) {
        return player != null && (player.hasPermission("cduels.bypass.requests-disabled") || this.isDuelRequestsEnabled(player.getUniqueId()));
    }

    private boolean isIgnored(UUID requesterId, UUID targetId) {
        Set<UUID> ignored = this.ignoredTargets.get(targetId);
        return ignored != null && ignored.contains(requesterId);
    }

    private boolean isIgnoring(UUID ownerId, UUID blockedId) {
        Set<UUID> ignored = this.ignoredTargets.get(ownerId);
        return ignored != null && ignored.contains(blockedId);
    }

    private boolean isOnCooldown(UUID playerId) {
        int seconds = this.plugin.getConfig().getInt("duel.cooldown-seconds", 0);
        if (seconds <= 0) {
            return false;
        }
        Long until = this.duelCooldownUntil.get(playerId);
        return until != null && until > System.currentTimeMillis();
    }

    private long cooldownSecondsRemaining(UUID playerId) {
        Long until = this.duelCooldownUntil.get(playerId);
        if (until == null) {
            return 0L;
        }
        long remaining = until - System.currentTimeMillis();
        return Math.max(0L, (remaining + 999L) / 1000L);
    }

    private void applyPostMatchCooldown(UUID winnerId, UUID loserId) {
        int seconds = this.plugin.getConfig().getInt("duel.cooldown-seconds", 0);
        if (seconds <= 0) {
            return;
        }
        long until = System.currentTimeMillis() + (long)seconds * 1000L;
        this.duelCooldownUntil.put(winnerId, until);
        this.duelCooldownUntil.put(loserId, until);
    }

    private void storeRematchOffer(UUID winnerId, UUID loserId, String kitName) {
        int offerSeconds = Math.max(5, this.plugin.getConfig().getInt("duel.rematch-offer-seconds", 60));
        long expiresAt = System.currentTimeMillis() + (long)offerSeconds * 1000L;
        this.rematchOffers.put(winnerId, new RematchOffer(loserId, kitName, expiresAt));
        this.rematchOffers.put(loserId, new RematchOffer(winnerId, kitName, expiresAt));
    }

    private void expelSpectators(DuelSession session) {
        if (!this.plugin.getConfig().getBoolean("spectate.kick-on-match-end", true)) {
            return;
        }
        for (UUID spectatorId : new ArrayList<UUID>(this.spectatingPlayers.keySet())) {
            SpectateSession spectateSession = this.spectatingPlayers.get(spectatorId);
            if (spectateSession == null || !spectateSession.watches(session.getFirstPlayer()) && !spectateSession.watches(session.getSecondPlayer())) continue;
            Player spectator = Bukkit.getPlayer((UUID)spectatorId);
            if (spectator != null && spectator.isOnline()) {
                this.stopSpectating(spectator);
                this.messages.send((CommandSender)spectator, "spectate-match-ended", new String[0]);
                continue;
            }
            this.spectatingPlayers.remove(spectatorId);
        }
    }

    private void playConfiguredSound(Player player, String configPath) {
        if (player == null || !player.isOnline()) {
            return;
        }
        String soundName = this.plugin.getConfig().getString(configPath, "");
        if (soundName == null || soundName.isBlank()) {
            return;
        }
        try {
            Sound sound = Sound.valueOf((String)soundName.trim().toUpperCase());
            float volume = (float)this.plugin.getConfig().getDouble(configPath + "-volume", 1.0);
            float pitch = (float)this.plugin.getConfig().getDouble(configPath + "-pitch", 1.0);
            player.playSound(player.getLocation(), sound, volume, pitch);
        }
        catch (IllegalArgumentException ignored) {
            this.plugin.getLogger().warning("Invalid sound in config at " + configPath + ": " + soundName);
        }
    }

    private void spawnWinFirework(Location location) {
        if (location == null || location.getWorld() == null) {
            return;
        }
        Firework firework = (Firework)location.getWorld().spawn(location, Firework.class);
        FireworkMeta meta = firework.getFireworkMeta();
        meta.addEffect(FireworkEffect.builder().with(FireworkEffect.Type.BALL_LARGE).flicker(true).build());
        meta.setPower(1);
        firework.setFireworkMeta(meta);
        Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, () -> ((Firework)firework).detonate(), 2L);
    }

    private String formatSigned(int value) {
        return value >= 0 ? "+" + value : String.valueOf(value);
    }

    private static enum SettingInputTarget {
        REQUEST_TIMEOUT,
        COUNTDOWN;

    }
}

