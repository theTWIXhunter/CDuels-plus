/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.command.CommandSender
 *  org.bukkit.entity.Entity
 *  org.bukkit.entity.HumanEntity
 *  org.bukkit.entity.LivingEntity
 *  org.bukkit.entity.Player
 *  org.bukkit.entity.Projectile
 *  org.bukkit.event.EventHandler
 *  org.bukkit.event.EventPriority
 *  org.bukkit.event.Listener
 *  org.bukkit.event.block.BlockBreakEvent
 *  org.bukkit.event.block.BlockPlaceEvent
 *  org.bukkit.event.entity.EntityDamageByEntityEvent
 *  org.bukkit.event.entity.EntityPickupItemEvent
 *  org.bukkit.event.entity.FoodLevelChangeEvent
 *  org.bukkit.event.player.PlayerCommandPreprocessEvent
 *  org.bukkit.event.player.PlayerDropItemEvent
 *  org.bukkit.event.player.PlayerTeleportEvent
 *  org.bukkit.event.player.PlayerTeleportEvent$TeleportCause
 *  org.bukkit.projectiles.ProjectileSource
 */
package capy.cduels.listener;

import capy.cduels.CDuels;
import capy.cduels.duel.DuelManager;
import capy.cduels.duel.DuelSession;
import capy.cduels.util.CommandAccessUtil;
import java.util.List;
import java.util.Locale;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Entity;
import org.bukkit.entity.HumanEntity;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityPickupItemEvent;
import org.bukkit.event.entity.FoodLevelChangeEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.projectiles.ProjectileSource;

public class DuelProtectionListener
implements Listener {
    private enum BlockBuildingMode {
        BLOCK_ALL,
        NONE,
        PROTECT_ARENA
    }

    private final CDuels plugin;
    private final DuelManager duelManager;
    private String warnedInvalidBlockBuildingMode;

    public DuelProtectionListener(CDuels plugin, DuelManager duelManager) {
        this.plugin = plugin;
        this.duelManager = duelManager;
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onCommand(PlayerCommandPreprocessEvent event) {
        if (!this.plugin.getConfig().getBoolean("protection.block-commands", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (!this.duelManager.isInDuel(player.getUniqueId())) {
            return;
        }
        if (player.hasPermission("cduels.bypass.protection")) {
            return;
        }
        List alwaysAllowed = this.plugin.getConfig().getStringList("protection.allowed-commands");
        List blocked = this.plugin.getConfig().getStringList("protection.blocked-commands");
        boolean allowlist = this.plugin.getConfig().getBoolean("protection.command-allowlist-mode", false);
        String commandLine = event.getMessage();
        if (CommandAccessUtil.isCommandBlocked(commandLine, blocked, alwaysAllowed, allowlist)) {
            event.setCancelled(true);
            this.plugin.messages().send((CommandSender)player, "duel-command-blocked", new String[0]);
        }
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onTeleport(PlayerTeleportEvent event) {
        if (!this.plugin.getConfig().getBoolean("protection.block-teleports", true)) {
            return;
        }
        Player player = event.getPlayer();
        if (!this.duelManager.isInDuel(player.getUniqueId())) {
            return;
        }
        if (player.hasPermission("cduels.bypass.protection")) {
            return;
        }
        PlayerTeleportEvent.TeleportCause cause = event.getCause();
        if (cause == PlayerTeleportEvent.TeleportCause.PLUGIN) {
            return;
        }
        if (cause == PlayerTeleportEvent.TeleportCause.COMMAND || cause == PlayerTeleportEvent.TeleportCause.CHORUS_FRUIT || cause == PlayerTeleportEvent.TeleportCause.ENDER_PEARL) {
            event.setCancelled(true);
            this.plugin.messages().send((CommandSender)player, "duel-teleport-blocked", new String[0]);
        }
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onDamage(EntityDamageByEntityEvent event) {
        Entity entity = event.getEntity();
        if (!(entity instanceof Player)) {
            return;
        }
        Player victim = (Player)entity;
        Player attacker = this.resolveAttacker(event.getDamager());
        DuelSession victimSession = this.duelManager.getSession(victim.getUniqueId());
        if (victimSession == null && attacker != null && this.duelManager.isInDuel(attacker.getUniqueId())) {
            if (this.plugin.getConfig().getBoolean("protection.block-external-damage", true)) {
                event.setCancelled(true);
            }
            return;
        }
        if (victimSession == null) {
            return;
        }
        if (attacker == null) {
            return;
        }
        DuelSession attackerSession = this.duelManager.getSession(attacker.getUniqueId());
        if (attackerSession != victimSession && this.plugin.getConfig().getBoolean("protection.block-external-damage", true)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onBreak(BlockBreakEvent event) {
        if (!this.canModifyBlock(event.getPlayer(), event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onPlace(BlockPlaceEvent event) {
        if (!this.canModifyBlock(event.getPlayer(), event.getBlockPlaced())) {
            event.setCancelled(true);
        }
    }

    private boolean canModifyBlock(Player player, Block block) {
        BlockBuildingMode mode = this.blockBuildingMode();
        if (mode == BlockBuildingMode.NONE) {
            return true;
        }
        DuelSession playerSession = this.duelManager.getSession(player.getUniqueId());
        if (mode == BlockBuildingMode.BLOCK_ALL) {
            return playerSession == null && this.duelManager.getSessionAt(block.getLocation()) == null;
        }
        if (playerSession != null) {
            if (!playerSession.getArena().hasRegion()) {
                return false;
            }
            return playerSession.getArena().contains(block.getLocation()) && !playerSession.isOriginalArenaBlock(block);
        }
        return this.duelManager.getSessionAt(block.getLocation()) == null;
    }

    private BlockBuildingMode blockBuildingMode() {
        Object configuredMode = this.plugin.getConfig().get("protection.block-building", "protect-arena");
        if (configuredMode instanceof Boolean) {
            return (Boolean)configuredMode ? BlockBuildingMode.BLOCK_ALL : BlockBuildingMode.NONE;
        }
        if (configuredMode instanceof String) {
            String mode = ((String)configuredMode).trim().toLowerCase(Locale.ROOT);
            switch (mode) {
                case "true":
                    return BlockBuildingMode.BLOCK_ALL;
                case "false":
                    return BlockBuildingMode.NONE;
                case "protect-arena":
                    return BlockBuildingMode.PROTECT_ARENA;
            }
        }
        String invalidMode = String.valueOf(configuredMode);
        if (!invalidMode.equals(this.warnedInvalidBlockBuildingMode)) {
            this.plugin.getLogger().warning("Invalid protection.block-building value '" + invalidMode
                + "'; expected true, false, or protect-arena. Using protect-arena.");
            this.warnedInvalidBlockBuildingMode = invalidMode;
        }
        return BlockBuildingMode.PROTECT_ARENA;
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onDrop(PlayerDropItemEvent event) {
        if (!this.plugin.getConfig().getBoolean("protection.block-item-drop", true)) {
            return;
        }
        if (this.duelManager.isInDuel(event.getPlayer().getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority=EventPriority.HIGH, ignoreCancelled=true)
    public void onPickup(EntityPickupItemEvent event) {
        Player player;
        if (!this.plugin.getConfig().getBoolean("protection.block-item-pickup", true)) {
            return;
        }
        LivingEntity livingEntity = event.getEntity();
        if (livingEntity instanceof Player && this.duelManager.isInDuel((player = (Player)livingEntity).getUniqueId())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(ignoreCancelled=true)
    public void onFoodChange(FoodLevelChangeEvent event) {
        HumanEntity humanEntity = event.getEntity();
        if (!(humanEntity instanceof Player)) {
            return;
        }
        Player player = (Player)humanEntity;
        if (!this.plugin.getConfig().getBoolean("protection.freeze-hunger", false)) {
            return;
        }
        if (this.duelManager.isInDuel(player.getUniqueId())) {
            event.setCancelled(true);
        }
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

