/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.duel;

import capy.cduels.data.Arena;
import capy.cduels.data.ArenaBlockPosition;
import capy.cduels.data.PlayerStateSnapshot;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.block.Block;

public class DuelSession {
    private final UUID firstPlayer;
    private final UUID secondPlayer;
    private final String kitName;
    private final Arena arena;
    private final Set<ArenaBlockPosition> originalArenaBlocks;
    private final PlayerStateSnapshot firstSnapshot;
    private final PlayerStateSnapshot secondSnapshot;
    private final boolean testDuel;
    private boolean countdownActive;
    private boolean combatStarted;
    private final Map<UUID, Double> damageDealt = new HashMap<UUID, Double>();
    private final Map<UUID, Double> damageTaken = new HashMap<UUID, Double>();

    public DuelSession(UUID firstPlayer, UUID secondPlayer, String kitName, Arena arena, PlayerStateSnapshot firstSnapshot, PlayerStateSnapshot secondSnapshot, Set<ArenaBlockPosition> originalArenaBlocks) {
        this(firstPlayer, secondPlayer, kitName, arena, firstSnapshot, secondSnapshot, originalArenaBlocks, false);
    }

    public DuelSession(UUID firstPlayer, UUID secondPlayer, String kitName, Arena arena, PlayerStateSnapshot firstSnapshot, PlayerStateSnapshot secondSnapshot, Set<ArenaBlockPosition> originalArenaBlocks, boolean testDuel) {
        this.firstPlayer = firstPlayer;
        this.secondPlayer = secondPlayer;
        this.kitName = kitName;
        this.arena = arena;
        this.originalArenaBlocks = Set.copyOf(originalArenaBlocks);
        this.firstSnapshot = firstSnapshot;
        this.secondSnapshot = secondSnapshot;
        this.testDuel = testDuel;
    }

    public UUID getFirstPlayer() {
        return this.firstPlayer;
    }

    public UUID getSecondPlayer() {
        return this.secondPlayer;
    }

    public String getKitName() {
        return this.kitName;
    }

    public Arena getArena() {
        return this.arena;
    }

    public boolean isTestDuel() {
        return this.testDuel;
    }

    public boolean isTestingPlayer(UUID playerId) {
        return this.testDuel && this.secondPlayer.equals(playerId);
    }

    public boolean isCountdownActive() {
        return this.countdownActive;
    }

    public boolean isCombatStarted() {
        return this.combatStarted;
    }

    public void startCountdown() {
        this.countdownActive = true;
    }

    public void finishCountdown() {
        this.countdownActive = false;
        this.combatStarted = true;
    }

    public boolean isOriginalArenaBlock(Block block) {
        return this.originalArenaBlocks.contains(ArenaBlockPosition.from(block));
    }

    public PlayerStateSnapshot getFirstSnapshot() {
        return this.firstSnapshot;
    }

    public PlayerStateSnapshot getSecondSnapshot() {
        return this.secondSnapshot;
    }

    public boolean contains(UUID playerId) {
        return this.firstPlayer.equals(playerId) || this.secondPlayer.equals(playerId);
    }

    public void recordDamage(UUID attacker, UUID victim, double damage) {
        if (attacker == null || victim == null || damage <= 0.0) {
            return;
        }
        if (!this.contains(attacker) || !this.contains(victim) || attacker.equals(victim)) {
            return;
        }
        this.damageDealt.put(attacker, this.damageDealt.getOrDefault(attacker, 0.0) + damage);
        this.damageTaken.put(victim, this.damageTaken.getOrDefault(victim, 0.0) + damage);
    }

    public double getDamageDealt(UUID playerId) {
        if (playerId == null) {
            return 0.0;
        }
        return this.damageDealt.getOrDefault(playerId, 0.0);
    }

    public double getDamageTaken(UUID playerId) {
        if (playerId == null) {
            return 0.0;
        }
        return this.damageTaken.getOrDefault(playerId, 0.0);
    }

    public UUID other(UUID playerId) {
        if (this.firstPlayer.equals(playerId)) {
            return this.secondPlayer;
        }
        if (this.secondPlayer.equals(playerId)) {
            return this.firstPlayer;
        }
        return null;
    }
}

