package capy.cduels.duel;

import java.util.LinkedHashMap;
import java.util.Collections;
import java.util.Map;
import java.util.UUID;
import org.bukkit.scheduler.BukkitTask;

public final class DuelLobby {
    public enum Status {
        PENDING,
        ACCEPTED,
        DENIED
    }

    public record Invite(String playerName, Status status) {
    }

    private final UUID id = UUID.randomUUID();
    private final UUID hostId;
    private final String kitName;
    private final String arenaName;
    private final Map<UUID, Invite> invites = new LinkedHashMap<>();
    private BukkitTask expirationTask;

    public DuelLobby(UUID hostId, String hostName, String kitName, String arenaName) {
        this.hostId = hostId;
        this.kitName = kitName;
        this.arenaName = arenaName;
        this.invites.put(hostId, new Invite(hostName, Status.ACCEPTED));
    }

    public UUID getId() {
        return this.id;
    }

    public UUID getHostId() {
        return this.hostId;
    }

    public String getKitName() {
        return this.kitName;
    }

    public String getArenaName() {
        return this.arenaName;
    }

    public Map<UUID, Invite> getInvites() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(this.invites));
    }

    public void addInvite(UUID playerId, String playerName) {
        this.invites.put(playerId, new Invite(playerName, Status.PENDING));
    }

    public Invite getInvite(UUID playerId) {
        return this.invites.get(playerId);
    }

    public boolean setStatus(UUID playerId, Status status) {
        Invite invite = this.invites.get(playerId);
        if (invite == null || invite.status() != Status.PENDING) {
            return false;
        }
        this.invites.put(playerId, new Invite(invite.playerName(), status));
        return true;
    }

    public void markOffline(UUID playerId) {
        Invite invite = this.invites.get(playerId);
        if (invite != null && !playerId.equals(this.hostId)) {
            this.invites.put(playerId, new Invite(invite.playerName(), Status.DENIED));
        }
    }

    public boolean hasPendingInvites() {
        return this.invites.values().stream().anyMatch(invite -> invite.status() == Status.PENDING);
    }

    public long acceptedCount() {
        return this.invites.values().stream().filter(invite -> invite.status() == Status.ACCEPTED).count();
    }

    public BukkitTask getExpirationTask() {
        return this.expirationTask;
    }

    public void setExpirationTask(BukkitTask expirationTask) {
        this.expirationTask = expirationTask;
    }
}
