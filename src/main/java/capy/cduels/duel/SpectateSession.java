/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.GameMode
 *  org.bukkit.Location
 */
package capy.cduels.duel;

import java.util.UUID;
import org.bukkit.GameMode;
import org.bukkit.Location;

public class SpectateSession {
    private final Location returnLocation;
    private final GameMode previousGameMode;
    private final UUID watchedDuelPlayerId;

    public SpectateSession(Location returnLocation, GameMode previousGameMode, UUID watchedDuelPlayerId) {
        this.returnLocation = returnLocation;
        this.previousGameMode = previousGameMode;
        this.watchedDuelPlayerId = watchedDuelPlayerId;
    }

    public Location getReturnLocation() {
        return this.returnLocation;
    }

    public GameMode getPreviousGameMode() {
        return this.previousGameMode;
    }

    public UUID getWatchedDuelPlayerId() {
        return this.watchedDuelPlayerId;
    }

    public boolean watches(UUID duelParticipantId) {
        return duelParticipantId != null && duelParticipantId.equals(this.watchedDuelPlayerId);
    }
}

