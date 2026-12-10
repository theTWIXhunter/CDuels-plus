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
import capy.cduels.data.MessageService;
import capy.cduels.duel.DuelManager;
import capy.cduels.duel.DuelSession;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.projectiles.ProjectileSource;

public class DuelMatchListener
implements Listener {
    private final CDuels plugin;
    private final DuelManager duelManager;

    public DuelMatchListener(CDuels plugin, DuelManager duelManager, MessageService messages) {
        this.plugin = plugin;
        this.duelManager = duelManager;
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        Player player = event.getPlayer();
        this.duelManager.handleQuit(player);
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

