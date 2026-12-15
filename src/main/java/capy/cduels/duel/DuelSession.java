/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.duel;

import capy.cduels.data.Arena;
import capy.cduels.data.ArenaBlockPosition;
import capy.cduels.data.PlayerStateSnapshot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.bukkit.block.Block;

public class DuelSession {
    private final List<UUID> players;
    private final Set<UUID> activePlayers;
    private final String kitName;
    private final Arena arena;
    private final Set<ArenaBlockPosition> originalArenaBlocks;
    private final Map<UUID, PlayerStateSnapshot> snapshots;
    private final Map<UUID, Integer> spawnNumbers;
    private final boolean testDuel;
    private boolean countdownActive;
    private boolean combatStarted;
    private final Map<UUID, Double> damageDealt = new HashMap<UUID, Double>();
    private final Map<UUID, Double> damageTaken = new HashMap<UUID, Double>();

    public DuelSession(UUID firstPlayer, UUID secondPlayer, String kitName, Arena arena, PlayerStateSnapshot firstSnapshot, PlayerStateSnapshot secondSnapshot, Set<ArenaBlockPosition> originalArenaBlocks) {
        this(List.of(firstPlayer, secondPlayer), kitName, arena, snapshots(firstPlayer, secondPlayer, firstSnapshot, secondSnapshot), originalArenaBlocks, false);
    }

    public DuelSession(UUID firstPlayer, UUID secondPlayer, String kitName, Arena arena, PlayerStateSnapshot firstSnapshot, PlayerStateSnapshot secondSnapshot, Set<ArenaBlockPosition> originalArenaBlocks, boolean testDuel) {
        this(List.of(firstPlayer, secondPlayer), kitName, arena, snapshots(firstPlayer, secondPlayer, firstSnapshot, secondSnapshot), originalArenaBlocks, testDuel);
    }

    public DuelSession(List<UUID> players, String kitName, Arena arena, Map<UUID, PlayerStateSnapshot> snapshots, Set<ArenaBlockPosition> originalArenaBlocks) {
        this(players, kitName, arena, snapshots, originalArenaBlocks, false);
    }

    public DuelSession(List<UUID> players, String kitName, Arena arena, Map<UUID, PlayerStateSnapshot> snapshots, Set<ArenaBlockPosition> originalArenaBlocks, boolean testDuel) {
        if (players.size() < 2 || new LinkedHashSet<>(players).size() != players.size()) {
            throw new IllegalArgumentException("A duel session needs at least two unique players.");
        }
        this.players = List.copyOf(players);
        this.activePlayers = new LinkedHashSet<>(players);
        this.kitName = kitName;
        this.arena = arena;
        this.originalArenaBlocks = Set.copyOf(originalArenaBlocks);
        this.snapshots = new LinkedHashMap<>(snapshots);
        this.spawnNumbers = new LinkedHashMap<>();
        for (int index = 0; index < players.size(); index++) {
            this.spawnNumbers.put(players.get(index), index + 1);
        }
        this.testDuel = testDuel;
    }

    public UUID getFirstPlayer() {
        return this.players.get(0);
    }

    public UUID getSecondPlayer() {
        return this.players.get(1);
    }

    public List<UUID> getPlayers() {
        return this.players;
    }

    public Set<UUID> getActivePlayers() {
        return Set.copyOf(this.activePlayers);
    }

    public int getSpawnNumber(UUID playerId) {
        return this.spawnNumbers.getOrDefault(playerId, 1);
    }

    public boolean isFreeForAll() {
        return this.players.size() > 2;
    }

    public boolean isActivePlayer(UUID playerId) {
        return this.activePlayers.contains(playerId);
    }

    public boolean removeActivePlayer(UUID playerId) {
        return this.activePlayers.remove(playerId);
    }

    public UUID getLastActivePlayer() {
        return this.activePlayers.size() == 1 ? this.activePlayers.iterator().next() : null;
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
        return this.testDuel && this.players.get(1).equals(playerId);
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
        return this.snapshots.get(this.getFirstPlayer());
    }

    public PlayerStateSnapshot getSecondSnapshot() {
        return this.snapshots.get(this.getSecondPlayer());
    }

    public PlayerStateSnapshot getSnapshot(UUID playerId) {
        return this.snapshots.get(playerId);
    }

    public boolean contains(UUID playerId) {
        return this.players.contains(playerId);
    }

    public void recordDamage(UUID attacker, UUID victim, double damage) {
        if (attacker == null || victim == null || damage <= 0.0) {
            return;
        }
        if (!this.isActivePlayer(attacker) || !this.isActivePlayer(victim) || attacker.equals(victim)) {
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
        for (UUID candidate : this.activePlayers) {
            if (!candidate.equals(playerId)) {
                return candidate;
            }
        }
        return null;
    }

    private static Map<UUID, PlayerStateSnapshot> snapshots(UUID firstPlayer, UUID secondPlayer,
        PlayerStateSnapshot firstSnapshot, PlayerStateSnapshot secondSnapshot) {
        Map<UUID, PlayerStateSnapshot> snapshots = new LinkedHashMap<>();
        if (firstSnapshot != null) {
            snapshots.put(firstPlayer, firstSnapshot);
        }
        if (secondSnapshot != null) {
            snapshots.put(secondPlayer, secondSnapshot);
        }
        return snapshots;
    }
}

