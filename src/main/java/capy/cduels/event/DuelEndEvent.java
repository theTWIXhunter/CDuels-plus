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

public class DuelEndEvent
extends Event {
    private static final HandlerList HANDLERS = new HandlerList();
    private final UUID winnerId;
    private final UUID loserId;
    private final String kitName;
    private final String arenaName;
    private final String reason;

    public DuelEndEvent(UUID winnerId, UUID loserId, String kitName, String arenaName, String reason) {
        this.winnerId = winnerId;
        this.loserId = loserId;
        this.kitName = kitName;
        this.arenaName = arenaName;
        this.reason = reason;
    }

    public UUID getWinnerId() {
        return this.winnerId;
    }

    public UUID getLoserId() {
        return this.loserId;
    }

    public String getKitName() {
        return this.kitName;
    }

    public String getArenaName() {
        return this.arenaName;
    }

    public String getReason() {
        return this.reason;
    }

    public Player getWinner() {
        return Bukkit.getPlayer((UUID)this.winnerId);
    }

    public Player getLoser() {
        return Bukkit.getPlayer((UUID)this.loserId);
    }

    public HandlerList getHandlers() {
        return HANDLERS;
    }

    public static HandlerList getHandlerList() {
        return HANDLERS;
    }
}

