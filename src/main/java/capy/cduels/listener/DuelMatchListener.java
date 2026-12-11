/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.Listener
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.EntityDamageEvent
 *  org.bukkit.event.entity.PlayerDeathEvent
 *  org.bukkit.event.player.PlayerQuitEvent
 *  org.bukkit.projectiles.ProjectileSource
 */
package capy.cduels.listener;

import capy.cduels.CDuels;
import capy.cduels.data.Arena;
import capy.cduels.data.MessageService;
import capy.cduels.duel.DuelManager;
import capy.cduels.duel.DuelSession;
import java.util.Locale;
import org.bukkit.Location;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

public class DuelMatchListener
implements Listener {
    private enum WalkOutAction {
        TP_TO_SPAWN,
        END_GAME,
        NOTHING
    }

    private final CDuels plugin;
    private final DuelManager duelManager;
    private String warnedInvalidWalkOutAction;
    private String warnedMissingSpawnArena;

    public DuelMatchListener(CDuels plugin, DuelManager duelManager, MessageService messages) {
        this.plugin = plugin;
        this.duelManager = duelManager;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        this.duelManager.handleQuit(player);
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onMove(PlayerMoveEvent event) {
        Player player = event.getPlayer();
        DuelSession session = this.duelManager.getSession(player.getUniqueId());
        if (session == null) {
            return;
        }

        Location from = event.getFrom();
        Location to = event.getTo();
        if (to == null) {
            return;
        }
        if (session.isCountdownActive()) {
            if (from.getX() != to.getX() || from.getY() != to.getY() || from.getZ() != to.getZ()) {
                Location stopped = from.clone();
                stopped.setYaw(to.getYaw());
                stopped.setPitch(to.getPitch());
                event.setTo(stopped);
            }
            return;
        }
        if (!session.isCombatStarted()) {
            return;
        }

        Arena arena = session.getArena();
        if (arena == null || !arena.hasRegion()) {
            return;
        }
        boolean fromInside = arena.contains(from);
        boolean toInside = arena.contains(to);
        if (fromInside && toInside) {
            return;
        }
        if (!fromInside && toInside) {
            return;
        }
        if (fromInside) {
            if (this.plugin.getConfig().getBoolean("duel.prevent-walking-out", true)) {
                if (arena.isBelowRegion(to)) {
                    this.applyWalkOutAction(player, session, event);
                    return;
                }
                event.setCancelled(true);
                return;
            }
            this.plugin.getServer().getScheduler().runTask(this.plugin, () -> {
                if (!player.isOnline()
                    || this.duelManager.getSession(player.getUniqueId()) != session
                    || arena.contains(player.getLocation())) {
                    return;
                }
                this.applyWalkOutAction(player, session, null);
            });
            return;
        }
        this.applyWalkOutAction(player, session, event);
    }

    @EventHandler
    public void onDamage(EntityDamageEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player)) {
            return;
        }
        Player player = (Player)entity;
        if (!this.plugin.getConfig().getBoolean("behavior.end-match-on-lethal-damage", true)) {
            return;
        }
        DuelSession session = this.duelManager.getSession(player.getUniqueId());
        if (session == null) {
            return;
        }
        if (player.getHealth() - event.getFinalDamage() > 0.0) {
            return;
        }
        event.setCancelled(true);
        this.duelManager.handleLethalDamage(player);
    }

    @EventHandler
    public void onDamageByEntity(EntityDamageByEntityEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player)) {
            return;
        }
        Player victim = (Player)entity;
        Player attacker = this.resolveAttacker(event.getDamager());
        if (attacker == null) {
            return;
        }
        this.duelManager.recordCombatDamage(attacker.getUniqueId(), victim.getUniqueId(), event.getFinalDamage());
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        Player player = event.getEntity();
        if (this.duelManager.getSession(player.getUniqueId()) == null) {
            return;
        }
        event.setKeepInventory(true);
        event.getDrops().clear();
        event.setDroppedExp(0);
        this.duelManager.handleDeath(player);
    }

    private void applyWalkOutAction(Player player, DuelSession session, PlayerMoveEvent event) {
        switch (this.walkOutAction()) {
            case TP_TO_SPAWN:
                Arena arena = session.getArena();
                Location spawn = session.getFirstPlayer().equals(player.getUniqueId())
                    ? arena.getSpawnOne()
                    : arena.getSpawnTwo();
                if (spawn == null || spawn.getWorld() == null) {
                    if (!arena.getName().equals(this.warnedMissingSpawnArena)) {
                        this.plugin.getLogger().warning("Cannot return player '" + player.getName()
                            + "' to their duel spawn: arena '" + arena.getName() + "' has no valid spawn.");
                        this.warnedMissingSpawnArena = arena.getName();
                    }
                    if (event != null) {
                        event.setCancelled(true);
                    }
                    return;
                }
                if (event == null) {
                    if (!player.teleport(spawn.clone())) {
                        this.plugin.getLogger().warning("Could not return player '" + player.getName()
                            + "' to their duel spawn in arena '" + arena.getName() + "'.");
                    }
                } else {
                    event.setTo(spawn.clone());
                }
                return;
            case END_GAME:
                if (event != null) {
                    event.setCancelled(true);
                }
                this.duelManager.endDuel(session, session.other(player.getUniqueId()), "walked-out");
                return;
            case NOTHING:
                return;
        }
    }

    private WalkOutAction walkOutAction() {
        String configuredAction = this.plugin.getConfig().getString("duel.walk-out-action", "TP-to-spawn");
        String action = configuredAction == null ? "" : configuredAction.trim().toLowerCase(Locale.ROOT);
        switch (action) {
            case "tp-to-spawn":
            case "tp_to_spawn":
                return WalkOutAction.TP_TO_SPAWN;
            case "end game":
            case "end-game":
            case "end_game":
                return WalkOutAction.END_GAME;
            case "nothing":
                return WalkOutAction.NOTHING;
        }
        if (!action.equals(this.warnedInvalidWalkOutAction)) {
            this.plugin.getLogger().warning("Invalid duel.walk-out-action value '" + configuredAction
                + "'; expected TP-to-spawn, End game, or nothing. Using TP-to-spawn.");
            this.warnedInvalidWalkOutAction = action;
        }
        return WalkOutAction.TP_TO_SPAWN;
    }

    private Player resolveAttacker(Entity damager) {
        Projectile projectile;
        ProjectileSource source;
        if (damager instanceof Player) {
            Player player = (Player)damager;
            return player;
        }
        if (damager instanceof Projectile && (source = (projectile = (Projectile)damager).getShooter()) instanceof Player) {
            Player player = (Player)source;
            return player;
        }
        return null;
    }
}

