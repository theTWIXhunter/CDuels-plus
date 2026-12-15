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
import capy.cduels.duel.DuelLobby;
import capy.cduels.duel.DuelSession;
import capy.cduels.duel.RematchOffer;
import capy.cduels.duel.SpectateSession;
import capy.cduels.event.DuelEndEvent;
import capy.cduels.event.DuelStartEvent;
import capy.cduels.gui.ArenaSelectionHolder;
import capy.cduels.gui.KitSelectionHolder;
import capy.cduels.gui.DuelLobbyHolder;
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
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.FireworkMeta;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.SkullMeta;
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
    private final Map<UUID, DuelLobby> duelLobbies = new LinkedHashMap<>();
    private final Map<UUID, DuelLobby> lobbiesByHost = new HashMap<>();
    private final Map<UUID, DuelLobby> lobbiesByInvitee = new HashMap<>();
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
        for (DuelLobby lobby : this.duelLobbies.values()) {
            if (lobby.getExpirationTask() != null) {
                lobby.getExpirationTask().cancel();
            }
        }
        this.requestsByTarget.clear();
        this.requestsByRequester.clear();
        this.duelLobbies.clear();
        this.lobbiesByHost.clear();
        this.lobbiesByInvitee.clear();
        boolean restoreOnEnd = this.plugin.getConfig().getBoolean("duel.restore-inventory-on-end", true);
        LinkedHashSet<DuelSession> activeSessions = new LinkedHashSet<DuelSession>(this.sessionsByPlayer.values());
        for (DuelSession session : activeSessions) {
            for (UUID participantId : session.getPlayers()) {
                Player participant = Bukkit.getPlayer(participantId);
                if (participant != null && participant.isOnline()) {
                    participant.setInvulnerable(false);
                    PlayerStateSnapshot snapshot = session.getSnapshot(participantId);
                    if (restoreOnEnd && snapshot != null) {
                        snapshot.restore(participant);
                    }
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

    public String getPendingKitName(UUID playerId) {
        DuelRequest request = this.requestsByTarget.get(playerId);
        if (request != null) {
            return request.getKitName();
        }
        DuelLobby lobby = this.lobbiesByInvitee.get(playerId);
        return lobby == null ? "" : lobby.getKitName();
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
        this.openKitSelection(challenger, List.of(target.getUniqueId()), page, false, false);
    }

    public void openGroupKitSelection(Player challenger, List<Player> targets) {
        this.openGroupKitSelection(challenger, targets, 0);
    }

    public void openGroupKitSelection(Player challenger, List<Player> targets, int page) {
        int maxPlayers = Math.max(2, this.plugin.getConfig().getInt("duel.max-players", 16));
        if (targets.isEmpty() || targets.size() + 1 > maxPlayers) {
            this.messages.send((CommandSender)challenger, "duel-player-limit", "%max%", String.valueOf(maxPlayers));
            return;
        }
        if (this.isInDuel(challenger.getUniqueId()) || this.lobbiesByHost.containsKey(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-in-progress", new String[0]);
            return;
        }
        if (!this.canSendChallenges(challenger)) {
            this.messages.send((CommandSender)challenger, "duel-requests-disabled-self", new String[0]);
            return;
        }
        if (this.isOnCooldown(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-cooldown-active", "%seconds%", String.valueOf(this.cooldownSecondsRemaining(challenger.getUniqueId())));
            return;
        }
        Set<UUID> uniqueTargets = new LinkedHashSet<>();
        for (Player target : targets) {
            if (target != null && target.getUniqueId().equals(challenger.getUniqueId())) {
                this.messages.send((CommandSender)challenger, "self-duel", new String[0]);
                return;
            }
            if (target == null || !target.isOnline() || !uniqueTargets.add(target.getUniqueId())) {
                this.messages.send((CommandSender)challenger, "duel-invalid-target-list", new String[0]);
                return;
            }
            if (this.isInDuel(target.getUniqueId()) || this.lobbiesByInvitee.containsKey(target.getUniqueId())
                || this.requestsByTarget.containsKey(target.getUniqueId())
                || !this.canReceiveChallenges(target)
                || this.isIgnored(challenger.getUniqueId(), target.getUniqueId())
                || this.isIgnoring(challenger.getUniqueId(), target.getUniqueId())) {
                this.messages.send((CommandSender)challenger, "duel-target-unavailable", "%player%", target.getName());
                return;
            }
        }
        int playerCount = targets.size() + 1;
        if (this.freeArenas(this.hasDuelAdminAccess(challenger), playerCount).isEmpty()) {
            this.messages.send((CommandSender)challenger, "duel-no-arena-capacity", "%players%", String.valueOf(playerCount));
            return;
        }
        this.openKitSelection(challenger, targets.stream().map(Player::getUniqueId).toList(), page, false, true);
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
        this.openKitSelection(challenger, List.of(challenger.getUniqueId()), page, true, false);
    }

    private void openKitSelection(Player challenger, UUID targetId, int page, boolean testDuel) {
        this.openKitSelection(challenger, List.of(targetId), page, testDuel, false);
    }

    private void openKitSelection(Player challenger, List<UUID> targetIds, int page, boolean testDuel, boolean groupChallenge) {
        List<String> kitNames = this.kitManager.getKitNames();
        if (kitNames.isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-kits", new String[0]);
            return;
        }
        int requiredPlayers = groupChallenge ? targetIds.size() + 1 : 2;
        if (this.freeArenas(this.hasDuelAdminAccess(challenger), requiredPlayers).isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        int size = Math.max(9, this.menus.integer("menus.kit-selection.size", this.plugin.getConfig().getInt("duel.kit-menu-size", 54)));
        int usableSlots = Math.min(size, 45);
        int totalPages = Math.max(1, (int)Math.ceil((double)kitNames.size() / (double)usableSlots));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        KitSelectionHolder selectionHolder = groupChallenge
            ? new KitSelectionHolder(targetIds, safePage, true)
            : new KitSelectionHolder(targetIds.get(0), safePage, testDuel);
        Inventory inventory = Bukkit.createInventory((InventoryHolder)selectionHolder, (int)size, (String)this.menus.colored("menus.kit-selection.title", "&8Select Kit", new String[0]));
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

    public void chooseGroupKit(Player challenger, List<UUID> targetIds, String kitName) {
        int playerCount = targetIds.size() + 1;
        if (this.kitManager.getKit(kitName) == null) {
            this.messages.send((CommandSender)challenger, "kit-not-found", new String[0]);
            return;
        }
        List<Arena> arenas = this.freeArenas(this.hasDuelAdminAccess(challenger), playerCount);
        if (arenas.isEmpty()) {
            this.messages.send((CommandSender)challenger, "duel-no-arena-capacity", "%players%", String.valueOf(playerCount));
            return;
        }
        boolean disabledArenaAvailable = arenas.stream().anyMatch(Arena::isDisabled);
        boolean adminNeedsDisabledSelection = this.hasDuelAdminAccess(challenger)
            && this.freeArenas(false, playerCount).isEmpty()
            && disabledArenaAvailable;
        if ((this.plugin.getConfig().getBoolean("duel.arena-selection-menu-enabled", true)
                && (arenas.size() > 1 || disabledArenaAvailable))
            || adminNeedsDisabledSelection) {
            this.openArenaSelection(challenger, targetIds, kitName, 0, false, true);
            return;
        }
        this.createGroupLobby(challenger, targetIds, kitName, this.chooseArena(arenas));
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
        this.openArenaSelection(challenger, List.of(targetId), kitName, page, false, false);
    }

    public void openArenaSelectionForTestDuel(Player challenger, String kitName, int page) {
        this.openArenaSelection(challenger, List.of(challenger.getUniqueId()), kitName, page, true, false);
    }

    public void openArenaSelectionForGroup(Player challenger, List<UUID> targetIds, String kitName, int page) {
        this.openArenaSelection(challenger, targetIds, kitName, page, false, true);
    }

    private void openArenaSelection(Player challenger, UUID targetId, String kitName, int page, boolean testDuel) {
        this.openArenaSelection(challenger, List.of(targetId), kitName, page, testDuel, false);
    }

    private void openArenaSelection(Player challenger, List<UUID> targetIds, String kitName, int page, boolean testDuel, boolean groupChallenge) {
        int requiredPlayers = groupChallenge ? targetIds.size() + 1 : 2;
        List<Arena> arenas = this.freeArenas(this.hasDuelAdminAccess(challenger), requiredPlayers);
        if (arenas.isEmpty()) {
            this.messages.send((CommandSender)challenger, "no-free-arenas", new String[0]);
            return;
        }
        if (arenas.size() == 1 && !arenas.get(0).isDisabled()) {
            if (groupChallenge) {
                this.createGroupLobby(challenger, targetIds, kitName, arenas.get(0));
            } else {
                this.createChallenge(challenger, targetIds.get(0), kitName, null, true);
            }
            return;
        }
        int size = Math.max(18, this.menus.integer("menus.arena-selection.size", 54));
        int usableSlots = Math.max(1, Math.min(size - 9, 45));
        int totalPages = Math.max(1, (int)Math.ceil((double)arenas.size() / (double)usableSlots));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        ArenaSelectionHolder selectionHolder = groupChallenge
            ? new ArenaSelectionHolder(targetIds, kitName, safePage, true)
            : new ArenaSelectionHolder(targetIds.get(0), kitName, safePage, testDuel);
        Inventory inventory = Bukkit.createInventory((InventoryHolder)selectionHolder, size,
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
        if (!this.freeArenas(false, requiredPlayers).isEmpty()) {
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

    public void chooseArenaForGroupChallenge(Player challenger, List<UUID> targetIds, String kitName, String arenaName) {
        int playerCount = targetIds.size() + 1;
        List<Arena> arenas = this.freeArenas(this.hasDuelAdminAccess(challenger), playerCount);
        Arena selected = arenaName == null
            ? this.chooseArena(arenas)
            : arenas.stream().filter(arena -> arena.getName().equalsIgnoreCase(arenaName)).findFirst().orElse(null);
        if (selected == null) {
            this.messages.send((CommandSender)challenger, "duel-no-arena-capacity", "%players%", String.valueOf(playerCount));
            return;
        }
        this.createGroupLobby(challenger, targetIds, kitName, selected);
    }

    public void chooseArenaForTestDuel(Player challenger, String kitName, String arenaName) {
        if (this.isInDuel(challenger.getUniqueId())) {
            this.messages.send((CommandSender)challenger, "duel-in-progress", new String[0]);
            return;
        }
        this.startTestMatch(challenger, kitName, arenaName);
    }

    private void createGroupLobby(Player host, List<UUID> targetIds, String kitName, Arena arena) {
        if (this.lobbiesByHost.containsKey(host.getUniqueId()) || this.isInDuel(host.getUniqueId())) {
            this.messages.send((CommandSender)host, "request-already-active", "%player%", "your current duel");
            return;
        }
        int playerCount = targetIds.size() + 1;
        if (arena == null || !arena.isReadyForPlayers(playerCount)
            || this.freeArenas(this.hasDuelAdminAccess(host), playerCount).stream()
                .noneMatch(available -> available.getName().equalsIgnoreCase(arena.getName()))) {
            this.messages.send((CommandSender)host, "duel-no-arena-capacity", "%players%", String.valueOf(playerCount));
            return;
        }
        DuelLobby lobby = new DuelLobby(host.getUniqueId(), host.getName(), kitName, arena.getName());
        List<Player> invitedPlayers = new ArrayList<>();
        for (UUID targetId : targetIds) {
            Player target = Bukkit.getPlayer(targetId);
            if (target == null || !target.isOnline() || this.isInDuel(targetId)
                || this.lobbiesByInvitee.containsKey(targetId)
                || this.requestsByTarget.containsKey(targetId)
                || !this.canReceiveChallenges(target)
                || this.isIgnored(host.getUniqueId(), targetId)
                || this.isIgnoring(host.getUniqueId(), targetId)) {
                this.messages.send((CommandSender)host, "duel-target-unavailable", "%player%", target == null ? "unknown" : target.getName());
                return;
            }
            lobby.addInvite(targetId, target.getName());
            invitedPlayers.add(target);
        }
        this.duelLobbies.put(lobby.getId(), lobby);
        this.lobbiesByHost.put(host.getUniqueId(), lobby);
        for (UUID targetId : targetIds) {
            this.lobbiesByInvitee.put(targetId, lobby);
        }
        int timeoutSeconds = Math.max(1, this.plugin.getConfig().getInt("duel.request-timeout-seconds", 60));
        lobby.setExpirationTask(Bukkit.getScheduler().runTaskLater(
            (Plugin)this.plugin,
            () -> this.expireDuelLobby(lobby.getId()),
            (long)timeoutSeconds * 20L
        ));
        this.openDuelLobby(host, lobby.getId(), 0);
        for (Player target : invitedPlayers) {
            this.messages.sendClickable(target, "challenge-received",
                "%player%", host.getName(), "%kit%", kitName, "%arena%", arena.getName());
        }
        this.messages.send((CommandSender)host, "duel-lobby-created",
            "%count%", String.valueOf(targetIds.size()), "%arena%", arena.getName());
    }

    public boolean acceptGroupInvite(Player player) {
        DuelLobby lobby = this.lobbiesByInvitee.get(player.getUniqueId());
        if (lobby == null || !lobby.setStatus(player.getUniqueId(), DuelLobby.Status.ACCEPTED)) {
            return false;
        }
        Player host = Bukkit.getPlayer(lobby.getHostId());
        this.messages.send((CommandSender)player, "duel-lobby-response", "%status%", "Accepted");
        if (host != null && host.isOnline()) {
            this.messages.send((CommandSender)host, "duel-lobby-player-response",
                "%player%", player.getName(), "%status%", "Accepted");
        }
        this.refreshDuelLobby(lobby);
        if (!lobby.hasPendingInvites()) {
            this.startDuelLobby(lobby, false);
        }
        return true;
    }

    public boolean denyGroupInvite(Player player) {
        DuelLobby lobby = this.lobbiesByInvitee.get(player.getUniqueId());
        if (lobby == null || !lobby.setStatus(player.getUniqueId(), DuelLobby.Status.DENIED)) {
            return false;
        }
        Player host = Bukkit.getPlayer(lobby.getHostId());
        this.messages.send((CommandSender)player, "duel-lobby-response", "%status%", "Denied");
        if (host != null && host.isOnline()) {
            this.messages.send((CommandSender)host, "duel-lobby-player-response",
                "%player%", player.getName(), "%status%", "Denied");
        }
        this.refreshDuelLobby(lobby);
        if (!lobby.hasPendingInvites()) {
            this.startDuelLobby(lobby, false);
        }
        return true;
    }

    public void openDuelLobby(Player host) {
        DuelLobby lobby = this.lobbiesByHost.get(host.getUniqueId());
        if (lobby == null) {
            this.messages.send((CommandSender)host, "duel-lobby-not-found", new String[0]);
            return;
        }
        this.openDuelLobby(host, lobby.getId(), 0);
    }

    public void openDuelLobby(Player host, UUID lobbyId, int page) {
        DuelLobby lobby = this.duelLobbies.get(lobbyId);
        if (lobby == null || !lobby.getHostId().equals(host.getUniqueId())) {
            this.messages.send((CommandSender)host, "duel-lobby-not-found", new String[0]);
            return;
        }
        int size = 54;
        int pageSize = 45;
        List<Map.Entry<UUID, DuelLobby.Invite>> invites = lobby.getInvites().entrySet().stream()
            .filter(entry -> !entry.getKey().equals(lobby.getHostId()))
            .toList();
        int totalPages = Math.max(1, (int)Math.ceil((double)invites.size() / pageSize));
        int safePage = Math.max(0, Math.min(page, totalPages - 1));
        Inventory inventory = Bukkit.createInventory(
            (InventoryHolder)new DuelLobbyHolder(lobby.getId(), safePage),
            size,
            this.menus.colored("menus.duel-lobby.title", "&8Duel Lobby", new String[0])
        );
        DuelLobbyHolder holder = (DuelLobbyHolder)inventory.getHolder();
        if (holder != null) {
            holder.setInventory(inventory);
        }
        int start = safePage * pageSize;
        int displayCount = Math.min(pageSize, invites.size() - start);
        for (int index = 0; index < displayCount; index++) {
            Map.Entry<UUID, DuelLobby.Invite> entry = invites.get(start + index);
            ItemStack head = new ItemStack(Material.PLAYER_HEAD);
            SkullMeta meta = (SkullMeta)head.getItemMeta();
            if (meta != null) {
                OfflinePlayer offlinePlayer = Bukkit.getOfflinePlayer(entry.getKey());
                meta.setOwningPlayer(offlinePlayer);
                String color = switch (entry.getValue().status()) {
                    case ACCEPTED -> "&a";
                    case DENIED -> "&c";
                    case PENDING -> "&e";
                };
                meta.setDisplayName(this.colorize(color + entry.getValue().playerName()));
                meta.setLore(List.of(this.colorize("&7Status: " + color + entry.getValue().status().name())));
                head.setItemMeta(meta);
            }
            int slot = invites.size() == 1 ? 22 : index;
            inventory.setItem(slot, head);
        }
        if (safePage > 0) {
            inventory.setItem(45, this.menus.item("menus.duel-lobby.buttons.previous-page",
                Material.ARROW, "&ePrevious Page", "&7Go to page " + safePage, new String[0]));
        }
        if (safePage + 1 < totalPages) {
            inventory.setItem(53, this.menus.item("menus.duel-lobby.buttons.next-page",
                Material.ARROW, "&eNext Page", "&7Go to page " + (safePage + 2), new String[0]));
        }
        inventory.setItem(49, this.menus.item("menus.duel-lobby.buttons.start-now",
            Material.LIME_CONCRETE, "&aStart Now", "&7Start with accepted players only.", new String[0]));
        if (this.menus.bool("menus.duel-lobby.filler.enabled", true)) {
            this.fillEmptyWithFiller(inventory, 0, size, "menus.duel-lobby.filler", 45, 49, 53);
        }
        host.openInventory(inventory);
    }

    public void handleDuelLobbyClick(Player host, DuelLobbyHolder holder, int slot) {
        DuelLobby lobby = this.duelLobbies.get(holder.getLobbyId());
        if (lobby == null || !lobby.getHostId().equals(host.getUniqueId())) {
            host.closeInventory();
            return;
        }
        if (slot == 45 && holder.getPage() > 0) {
            this.openDuelLobby(host, lobby.getId(), holder.getPage() - 1);
        } else if (slot == 53) {
            this.openDuelLobby(host, lobby.getId(), holder.getPage() + 1);
        } else if (slot == 49) {
            this.startDuelLobby(lobby, true);
        }
    }

    private void refreshDuelLobby(DuelLobby lobby) {
        Player host = Bukkit.getPlayer(lobby.getHostId());
        if (host == null || !host.isOnline()) {
            return;
        }
        InventoryHolder holder = host.getOpenInventory().getTopInventory().getHolder();
        if (holder instanceof DuelLobbyHolder lobbyHolder && lobbyHolder.getLobbyId().equals(lobby.getId())) {
            this.openDuelLobby(host, lobby.getId(), lobbyHolder.getPage());
        }
    }

    private void expireDuelLobby(UUID lobbyId) {
        DuelLobby lobby = this.duelLobbies.get(lobbyId);
        if (lobby == null) {
            return;
        }
        for (Map.Entry<UUID, DuelLobby.Invite> invite : lobby.getInvites().entrySet()) {
            if (invite.getValue().status() == DuelLobby.Status.PENDING) {
                lobby.setStatus(invite.getKey(), DuelLobby.Status.DENIED);
            }
        }
        this.refreshDuelLobby(lobby);
        this.startDuelLobby(lobby, false);
    }

    private void startDuelLobby(DuelLobby lobby, boolean hostClickedStartNow) {
        List<Player> acceptedPlayers = new ArrayList<>();
        for (Map.Entry<UUID, DuelLobby.Invite> invite : lobby.getInvites().entrySet()) {
            if (invite.getValue().status() != DuelLobby.Status.ACCEPTED) {
                continue;
            }
            Player player = Bukkit.getPlayer(invite.getKey());
            if (player != null && player.isOnline()) {
                acceptedPlayers.add(player);
            } else if (invite.getKey().equals(lobby.getHostId())) {
                this.removeDuelLobby(lobby);
                return;
            }
        }
        if (acceptedPlayers.size() < 2) {
            Player host = Bukkit.getPlayer(lobby.getHostId());
            if (host != null && host.isOnline()) {
                this.messages.send((CommandSender)host, "duel-lobby-not-enough-players", new String[0]);
            }
            if (!hostClickedStartNow) {
                this.removeDuelLobby(lobby);
            }
            return;
        }
        String arenaName = lobby.getArenaName();
        if (hostClickedStartNow) {
            for (Map.Entry<UUID, DuelLobby.Invite> invite : lobby.getInvites().entrySet()) {
                if (invite.getValue().status() != DuelLobby.Status.PENDING) {
                    continue;
                }
                Player invitedPlayer = Bukkit.getPlayer(invite.getKey());
                if (invitedPlayer != null && invitedPlayer.isOnline()) {
                    this.messages.send((CommandSender)invitedPlayer, "duel-lobby-not-included", new String[0]);
                }
            }
        }
        this.removeDuelLobby(lobby);
        this.startMatch(acceptedPlayers, lobby.getKitName(), arenaName, true, false);
    }

    private void removeDuelLobby(DuelLobby lobby) {
        this.duelLobbies.remove(lobby.getId());
        this.lobbiesByHost.remove(lobby.getHostId());
        for (UUID playerId : lobby.getInvites().keySet()) {
            this.lobbiesByInvitee.remove(playerId, lobby);
        }
        if (lobby.getExpirationTask() != null) {
            lobby.getExpirationTask().cancel();
        }
        Player host = Bukkit.getPlayer(lobby.getHostId());
        if (host != null && host.isOnline()
            && host.getOpenInventory().getTopInventory().getHolder() instanceof DuelLobbyHolder holder
            && holder.getLobbyId().equals(lobby.getId())) {
            host.closeInventory();
        }
    }

    public void acceptRequest(Player target) {
        if (this.acceptGroupInvite(target)) {
            return;
        }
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
            DuelLobby lobby = this.lobbiesByInvitee.get(viewer.getUniqueId());
            if (lobby == null) {
                this.messages.send((CommandSender)viewer, "no-pending-request", new String[0]);
                return false;
            }
            DuelKit invitedKit = this.kitManager.getKit(lobby.getKitName());
            if (invitedKit == null) {
                this.messages.send((CommandSender)viewer, "kit-not-found", new String[0]);
                return false;
            }
            this.openKitViewer(viewer, invitedKit, lobby.getKitName());
            return true;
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
        if (this.denyGroupInvite(target)) {
            return;
        }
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
        List<Player> players = secondPlayer == null ? List.of(firstPlayer) : List.of(firstPlayer, secondPlayer);
        this.startMatch(players, kitName, requestedArenaName, allowDisabledArena, secondPlayer == null);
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
        this.startMatch(List.of(player), kitName, requestedArenaName, true, true);
    }

    private void startMatch(List<Player> players, String kitName, String requestedArenaName, boolean allowDisabledArena, boolean testDuel) {
        int realPlayerCount = players.size();
        int sessionPlayerCount = realPlayerCount + (testDuel ? 1 : 0);
        List<Arena> arenas = this.freeArenas(allowDisabledArena, sessionPlayerCount);
        final Arena arena = requestedArenaName == null
            ? this.chooseArena(arenas)
            : arenas.stream().filter(candidate -> candidate.getName().equalsIgnoreCase(requestedArenaName)).findFirst().orElse(null);
        if (arena == null) {
            if (requestedArenaName != null) {
                this.sendToPlayers(players, "arena-unavailable", "%arena%", requestedArenaName);
                return;
            }
            if (this.arenaManager.getArenas().isEmpty()) {
                this.sendToPlayers(players, "no-arenas");
            } else {
                this.sendToPlayers(players, "no-free-arenas");
            }
            return;
        }
        DuelKit kit = this.kitManager.getKit(kitName);
        if (kit == null) {
            this.sendToPlayers(players, "kit-not-found");
            return;
        }
        Set<ArenaBlockPosition> originalArenaBlocks = this.regionSnapshots.capture(arena);
        if (originalArenaBlocks == null) {
            this.sendToPlayers(players, "arena-region-snapshot-failed", "%arena%", arena.getName());
            return;
        }
        List<UUID> playerIds = new ArrayList<>();
        Map<UUID, PlayerStateSnapshot> snapshots = new LinkedHashMap<>();
        for (int index = 0; index < players.size(); index++) {
            Player participant = players.get(index);
            playerIds.add(participant.getUniqueId());
            snapshots.put(participant.getUniqueId(), new PlayerStateSnapshot(participant));
        }
        UUID testingPlayerId = testDuel ? UUID.randomUUID() : null;
        if (testDuel) {
            playerIds.add(testingPlayerId);
        }
        DuelSession session = new DuelSession(playerIds, kitName, arena, snapshots, originalArenaBlocks, testDuel);
        for (int index = 0; index < players.size(); index++) {
            Player participant = players.get(index);
            this.sessionsByPlayer.put(participant.getUniqueId(), session);
            this.teleportForDuel(participant, arena.getPlayerSpawn(index + 1));
        }
        if (this.plugin.getConfig().getBoolean("duel.clear-inventory-before-duel", true)) {
            for (Player participant : players) {
                participant.getInventory().clear();
            }
        }
        for (Player participant : players) {
            kit.apply(participant);
            participant.setGameMode(GameMode.SURVIVAL);
            this.setFullHealth(participant);
            participant.setFoodLevel(20);
            participant.setSaturation(20.0f);
        }
        final int countdownSeconds = Math.max(0, this.plugin.getConfig().getInt("duel.countdown-seconds", 5));
        for (Player participant : players) {
            participant.setInvulnerable(true);
        }
        if (countdownSeconds <= 0) {
            this.startCombat(session, players, testingPlayerId, arena, kitName, testDuel);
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
                for (UUID participantId : session.getActivePlayers()) {
                    if (session.isTestingPlayer(participantId)) {
                        continue;
                    }
                    Player participant = Bukkit.getPlayer(participantId);
                    if (participant == null || !participant.isOnline()) {
                        DuelManager.this.endDuel(participantId, "quit");
                    }
                }
                boolean sessionStillActive = session.getPlayers().stream()
                    .anyMatch(id -> DuelManager.this.sessionsByPlayer.get(id) == session);
                long activeOnlinePlayers = session.getActivePlayers().stream()
                    .filter(id -> !session.isTestingPlayer(id))
                    .map(Bukkit::getPlayer)
                    .filter(player -> player != null && player.isOnline())
                    .count();
                if (!sessionStillActive || activeOnlinePlayers < (testDuel ? 1 : 2)) {
                    taskHolder[0].cancel();
                    return;
                }
                if (this.remaining <= 0) {
                    List<Player> activePlayers = session.getActivePlayers().stream()
                        .filter(id -> !session.isTestingPlayer(id))
                        .map(Bukkit::getPlayer)
                        .filter(player -> player != null && player.isOnline())
                        .toList();
                    DuelManager.this.startCombat(session, activePlayers, testingPlayerId, arena, kitName, testDuel);
                    taskHolder[0].cancel();
                    return;
                }
                for (UUID participantId : session.getActivePlayers()) {
                    if (session.isTestingPlayer(participantId)) {
                        continue;
                    }
                    Player participant = Bukkit.getPlayer(participantId);
                    if (participant != null && participant.isOnline()) {
                        DuelManager.this.sendCountdownTitle(participant, this.remaining);
                    }
                }
                --this.remaining;
            }
        }, 0L, 20L);
    }

    private void sendToPlayers(List<Player> players, String messageKey, String ... placeholders) {
        for (Player player : players) {
            this.messages.send((CommandSender)player, messageKey, placeholders);
        }
    }

    public void endDuel(UUID playerId, String reason) {
        DuelSession session = this.sessionsByPlayer.get(playerId);
        if (session == null) {
            return;
        }
        if (session.isFreeForAll() && !reason.equalsIgnoreCase("force") && !reason.equalsIgnoreCase("cancelled")) {
            this.eliminateDuelPlayer(session, playerId, reason);
            return;
        }
        UUID otherId = session.other(playerId);
        if (otherId != null) {
            this.endDuel(session, otherId, reason);
        }
    }

    public void endDuel(DuelSession session, UUID winnerId, String reason) {
        List<UUID> players = session.getPlayers();
        List<UUID> losers = players.stream()
            .filter(playerId -> !playerId.equals(winnerId) && !session.isTestingPlayer(playerId))
            .toList();
        for (UUID participantId : players) {
            this.sessionsByPlayer.remove(participantId, session);
        }
        boolean restoreOnEnd = this.plugin.getConfig().getBoolean("duel.restore-inventory-on-end", true);
        Map<UUID, Player> onlinePlayers = new LinkedHashMap<>();
        for (UUID participantId : players) {
            Player participant = Bukkit.getPlayer(participantId);
            if (participant == null || !participant.isOnline()) {
                continue;
            }
            onlinePlayers.put(participantId, participant);
            participant.setInvulnerable(false);
            PlayerStateSnapshot snapshot = session.getSnapshot(participantId);
            if (restoreOnEnd && snapshot != null) {
                snapshot.restore(participant);
            }
        }
        this.regionSnapshots.restore(session.getArena());
        this.expelSpectators(session);
        Player winner = winnerId == null ? null : onlinePlayers.get(winnerId);
        String winnerName = winnerId == null ? "Nobody" :
            (session.isTestingPlayer(winnerId) ? "TESTING" : this.playerName(winnerId));
        if (session.isTestDuel()) {
            Player testPlayer = onlinePlayers.get(session.getFirstPlayer());
            if (testPlayer != null) {
                String reasonLabel = this.reasonLabel(reason, winnerName, testPlayer.getName());
                if (winnerId != null && winnerId.equals(testPlayer.getUniqueId())) {
                    this.messages.send((CommandSender)testPlayer, "duel-ended-winner",
                        "%winner%", testPlayer.getName(), "%loser%", "TESTING", "%reason%", reasonLabel);
                } else {
                    this.messages.send((CommandSender)testPlayer, "duel-ended-loser",
                        "%winner%", "TESTING", "%loser%", testPlayer.getName(), "%reason%", reasonLabel);
                }
            }
        } else if (winnerId != null && !session.isTestingPlayer(winnerId)) {
            for (UUID loserId : losers) {
                Player loser = onlinePlayers.get(loserId);
                String loserName = this.playerName(loserId);
                String reasonLabel = this.reasonLabel(reason, winnerName, loserName);
                if (winner != null) {
                    this.messages.send((CommandSender)winner, "duel-ended-winner",
                        "%winner%", winnerName, "%loser%", loserName, "%reason%", reasonLabel);
                }
                if (loser != null) {
                    this.messages.send((CommandSender)loser, "duel-ended-loser",
                        "%winner%", winnerName, "%loser%", loserName, "%reason%", reasonLabel);
                    this.showEndTitle(loser, winnerId, winnerName, loserName, reason);
                    this.playConfiguredSound(loser, "duel.sounds.lose");
                }
                Bukkit.getPluginManager().callEvent((Event)new DuelEndEvent(
                    winnerId, loserId, session.getKitName(), session.getArena().getName(), reason
                ));
            }
        } else if (!session.isTestDuel() && winnerId != null) {
            UUID loserId = session.other(winnerId);
            String loserName = loserId == null ? "unknown" : this.playerName(loserId);
            String reasonLabel = this.reasonLabel(reason, winnerName, loserName);
            if (winner != null) {
                this.messages.send((CommandSender)winner, "duel-ended-winner",
                    "%winner%", winnerName, "%loser%", loserName, "%reason%", reasonLabel);
            }
        }
        if (winnerId == null) {
            for (Player participant : onlinePlayers.values()) {
                this.messages.send((CommandSender)participant, "duel-lobby-ended", new String[0]);
            }
        }
        if (winnerId != null) {
            for (Player participant : onlinePlayers.values()) {
                UUID participantId = participant.getUniqueId();
                if (participantId.equals(winnerId) || session.isTestingPlayer(participantId)) {
                    continue;
                }
                this.showEndTitle(participant, winnerId, winnerName, this.playerName(participantId), reason);
            }
        }
        this.playConfiguredSound(winner, "duel.sounds.win");
        if (winner != null && winner.isOnline() && this.plugin.getConfig().getBoolean("duel.fireworks-on-win", true)) {
            this.spawnWinFirework(winner.getLocation());
        }
        Arena arena = session.getArena();
        String kitName = session.getKitName();
        if (winnerId != null && !session.isTestDuel() && !losers.isEmpty()) {
            if (session.isFreeForAll()) {
                this.stats.recordFreeForAll(winnerId, losers, kitName, arena.getName(), reason,
                    session::getDamageDealt, session::getDamageTaken);
                for (UUID playerId : players) {
                    this.applyPostMatchCooldown(playerId);
                }
            } else {
                UUID loserId = losers.get(0);
                DuelEloUtil.EloResult eloPreview = null;
                if (this.plugin.getConfig().getBoolean("duel.elo.enabled", true)
                    && this.plugin.getConfig().getBoolean("duel.elo.announce-change", true)) {
                    eloPreview = this.stats.previewEloChange(winnerId, loserId);
                }
                this.stats.recordMatch(winnerId, loserId, kitName, arena.getName(), reason,
                    session.getDamageDealt(winnerId), session.getDamageTaken(winnerId),
                    session.getDamageDealt(loserId), session.getDamageTaken(loserId));
                this.storeRematchOffer(winnerId, loserId, kitName);
                this.applyPostMatchCooldown(winnerId, loserId);
                if (eloPreview != null) {
                    Player loser = onlinePlayers.get(loserId);
                    if (winner != null) {
                        this.messages.send((CommandSender)winner, "duel-elo-change",
                            "%delta%", this.formatSigned(eloPreview.winnerDelta()),
                            "%rating%", String.valueOf(eloPreview.winnerRating()));
                    }
                    if (loser != null) {
                        this.messages.send((CommandSender)loser, "duel-elo-change",
                            "%delta%", this.formatSigned(eloPreview.loserDelta()),
                            "%rating%", String.valueOf(eloPreview.loserRating()));
                    }
                }
            }
        }
        if (winnerId != null && !session.isTestingPlayer(winnerId)) {
            int endDelayTicks = Math.max(0, this.plugin.getConfig().getInt("duel.duel-end-command-delay-ticks", 20));
            for (UUID loserId : losers) {
                Player loser = onlinePlayers.get(loserId);
                String loserName = this.playerName(loserId);
                Runnable dispatchEndHooks = () -> this.runCommandList(
                    "duel.duel-end-command", winner, loser, arena, kitName, reason, winnerName, loserName);
                if (endDelayTicks > 0) {
                    Bukkit.getScheduler().runTaskLater((Plugin)this.plugin, dispatchEndHooks, (long)endDelayTicks);
                } else {
                    dispatchEndHooks.run();
                }
            }
        }
    }

    private void eliminateDuelPlayer(DuelSession session, UUID playerId, String reason) {
        if (!session.removeActivePlayer(playerId)) {
            return;
        }
        this.sessionsByPlayer.remove(playerId, session);
        Player player = Bukkit.getPlayer(playerId);
        if (player != null && player.isOnline()) {
            player.setInvulnerable(false);
            PlayerStateSnapshot snapshot = session.getSnapshot(playerId);
            if (snapshot != null && this.plugin.getConfig().getBoolean("duel.restore-inventory-on-end", true)) {
                snapshot.restore(player);
            }
            this.messages.send((CommandSender)player, "duel-ffa-eliminated", "%reason%", reason);
        }
        UUID lastPlayer = session.getLastActivePlayer();
        if (lastPlayer != null) {
            this.endDuel(session, lastPlayer, reason);
            return;
        }
        if (session.getActivePlayers().isEmpty()) {
            this.endDuel(session, null, reason);
            return;
        }
        for (UUID activeId : session.getActivePlayers()) {
            Player activePlayer = Bukkit.getPlayer(activeId);
            if (activePlayer != null && activePlayer.isOnline()) {
                this.messages.send((CommandSender)activePlayer, "duel-ffa-player-eliminated",
                    "%player%", this.playerName(playerId));
            }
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
        DuelLobby lobby = this.lobbiesByHost.get(requester.getUniqueId());
        if (lobby != null) {
            boolean invitedTarget = lobby.getInvites().values().stream()
                .anyMatch(invite -> invite.playerName().equalsIgnoreCase(targetName));
            if (invitedTarget) {
                this.removeDuelLobby(lobby);
                this.messages.send((CommandSender)requester, "cancelled-request", "%player%", targetName);
                return true;
            }
        }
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
        DuelLobby hostLobby = this.lobbiesByHost.get(player.getUniqueId());
        if (hostLobby != null) {
            this.removeDuelLobby(hostLobby);
        }
        DuelLobby inviteLobby = this.lobbiesByInvitee.get(player.getUniqueId());
        if (inviteLobby != null) {
            inviteLobby.markOffline(player.getUniqueId());
            Player host = Bukkit.getPlayer(inviteLobby.getHostId());
            if (host != null && host.isOnline()) {
                this.messages.send((CommandSender)host, "duel-lobby-player-response",
                    "%player%", player.getName(), "%status%", "Denied (offline)");
            }
            this.refreshDuelLobby(inviteLobby);
            if (!inviteLobby.hasPendingInvites()) {
                this.startDuelLobby(inviteLobby, false);
            }
        }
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
        return new LinkedHashSet<>(this.sessionsByPlayer.values()).size();
    }

    public int getDuelingUserCount() {
        return this.sessionsByPlayer.size();
    }

    public int getPendingRequestCount() {
        return this.requestsByTarget.size()
            + (int)this.duelLobbies.values().stream().mapToLong(lobby -> lobby.getInvites().values().stream()
                .filter(invite -> invite.status() == DuelLobby.Status.PENDING).count()).sum();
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
        return this.chooseArena(this.freeArenas());
    }

    private Arena chooseArena(List<Arena> arenas) {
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
        return this.freeArenas(false, 2);
    }

    private List<Arena> freeArenas(boolean includeDisabled) {
        return this.freeArenas(includeDisabled, 2);
    }

    private List<Arena> freeArenas(boolean includeDisabled, int requiredPlayers) {
        Set<String> occupied = this.sessionsByPlayer.values().stream()
            .map(session -> session.getArena().getName().toLowerCase())
            .collect(Collectors.toSet());
        occupied.addAll(this.duelLobbies.values().stream()
            .map(lobby -> lobby.getArenaName().toLowerCase())
            .collect(Collectors.toSet()));
        return this.arenaManager.getArenas().stream()
            .filter(arena -> arena.isReadyForPlayers(requiredPlayers))
            .filter(arena -> includeDisabled || !arena.isDisabled())
            .filter(arena -> !occupied.contains(arena.getName().toLowerCase()))
            .toList();
    }

    private boolean hasDuelAdminAccess(Player player) {
        return player.hasPermission("cduels.admin") || player.hasPermission("cduels.command.dueladmin");
    }

    private void startCombat(DuelSession session, List<Player> players, UUID testingPlayerId, Arena arena, String kitName, boolean testDuel) {
        this.finishCountdown(session, players, arena, kitName);
        Player firstPlayer = players.get(0);
        Player secondPlayer = players.size() > 1 ? players.get(1) : null;
        UUID secondPlayerId = secondPlayer == null ? testingPlayerId : secondPlayer.getUniqueId();
        Bukkit.getPluginManager().callEvent((Event)new DuelStartEvent(firstPlayer.getUniqueId(), secondPlayerId, kitName, arena.getName()));
        for (Player participant : players) {
            this.playConfiguredSound(participant, "duel.sounds.start");
        }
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

    private void finishCountdown(DuelSession session, List<Player> players, Arena arena, String kitName) {
        session.finishCountdown();
        for (Player participant : players) {
            if (!participant.isOnline()) {
                continue;
            }
            participant.setInvulnerable(false);
            this.messages.send((CommandSender)participant, "duel-started",
                "%arena%", arena.getName(), "%kit%", kitName);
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

    private void applyPostMatchCooldown(UUID... playerIds) {
        int seconds = this.plugin.getConfig().getInt("duel.cooldown-seconds", 0);
        if (seconds <= 0) {
            return;
        }
        long until = System.currentTimeMillis() + (long)seconds * 1000L;
        for (UUID playerId : playerIds) {
            this.duelCooldownUntil.put(playerId, until);
        }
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
            if (spectateSession == null || session.getPlayers().stream().noneMatch(spectateSession::watches)) continue;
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

