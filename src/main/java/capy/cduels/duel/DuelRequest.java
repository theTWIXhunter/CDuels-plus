/*
 * Decompiled with CFR 0.152.
 * 
 * Could not load the following classes:
 *  org.bukkit.scheduler.BukkitTask
 */
package capy.cduels.duel;

import java.util.UUID;
import org.bukkit.scheduler.BukkitTask;

public class DuelRequest {
    private final UUID requester;
    private final UUID target;
    private final String targetName;
    private final String kitName;
    private final String arenaName;
    private final long createdAt;
    private BukkitTask expirationTask;

    public DuelRequest(UUID requester, UUID target, String targetName, String kitName) {
        this(requester, target, targetName, kitName, null);
    }

    public DuelRequest(UUID requester, UUID target, String targetName, String kitName, String arenaName) {
        this.requester = requester;
        this.target = target;
        this.targetName = targetName;
        this.kitName = kitName;
        this.arenaName = arenaName;
        this.createdAt = System.currentTimeMillis();
    }

    public UUID getRequester() {
        return this.requester;
    }

    public UUID getTarget() {
        return this.target;
    }

    public String getTargetName() {
        return this.targetName;
    }

    public String getKitName() {
        return this.kitName;
    }

    public String getArenaName() {
        return this.arenaName;
    }

    public long getCreatedAt() {
        return this.createdAt;
    }

    public BukkitTask getExpirationTask() {
        return this.expirationTask;
    }

    public void setExpirationTask(BukkitTask expirationTask) {
        this.expirationTask = expirationTask;
    }
}

