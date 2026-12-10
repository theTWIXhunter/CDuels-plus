/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.Bukkit
 *  org.bukkit.entity.Player
 *  org.bukkit.event.Event
 *  org.bukkit.event.HandlerList
 */
package capy.cduels.event;

import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.HandlerList;

public class DuelStartEvent
extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID firstPlayerId;
    private final UUID secondPlayerId;
    private final String kitName;
    private final String arenaName;

    public DuelStartEvent(UUID firstPlayerId, UUID secondPlayerId, String kitName, String arenaName) {
        this.firstPlayerId = firstPlayerId;
        this.secondPlayerId = secondPlayerId;
        this.kitName = kitName;
        this.arenaName = arenaName;
    }

    public UUID getFirstPlayerId() {
        return this.firstPlayerId;
    }

    public UUID getSecondPlayerId() {
        return this.secondPlayerId;
    }

    public String getKitName() {
        return this.kitName;
    }

    public String getArenaName() {
        return this.arenaName;
    }

    public Player getFirstPlayer() {
        return Bukkit.getPlayer((UUID)this.firstPlayerId);
    }

    public Player getSecondPlayer() {
        return Bukkit.getPlayer((UUID)this.secondPlayerId);
    }

    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

