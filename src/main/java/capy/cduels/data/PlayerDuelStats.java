/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.data;

import java.util.Locale;
import java.util.UUID;

public class PlayerDuelStats {
    private final UUID playerId;
    private long battlesPlayed;
    private long wins;
    private long losses;
    private double damageDealt;
    private double damageTaken;
    private int eloRating;

    public PlayerDuelStats(UUID playerId) {
        this.playerId = playerId;
        this.eloRating = 1000;
    }

    public UUID getPlayerId() {
        return this.playerId;
    }

    public long getBattlesPlayed() {
        return this.battlesPlayed;
    }

    public long getWins() {
        return this.wins;
    }

    public long getLosses() {
        return this.losses;
    }

    public double getDamageDealt() {
        return this.damageDealt;
    }

    public double getDamageTaken() {
        return this.damageTaken;
    }

    public int getEloRating() {
        return this.eloRating;
    }

    public void setBattlesPlayed(long battlesPlayed) {
        this.battlesPlayed = Math.max(0L, battlesPlayed);
    }

    public void setWins(long wins) {
        this.wins = Math.max(0L, wins);
    }

    public void setLosses(long losses) {
        this.losses = Math.max(0L, losses);
    }

    public void setDamageDealt(double damageDealt) {
        this.damageDealt = Math.max(0.0, damageDealt);
    }

    public void setDamageTaken(double damageTaken) {
        this.damageTaken = Math.max(0.0, damageTaken);
    }

    public void setEloRating(int eloRating) {
        this.eloRating = Math.max(0, eloRating);
    }

    public void addWin(double dealt, double taken) {
        ++this.battlesPlayed;
        ++this.wins;
        this.damageDealt += Math.max(0.0, dealt);
        this.damageTaken += Math.max(0.0, taken);
    }

    public void addLoss(double dealt, double taken) {
        ++this.battlesPlayed;
        ++this.losses;
        this.damageDealt += Math.max(0.0, dealt);
        this.damageTaken += Math.max(0.0, taken);
    }

    public double winRatePercent() {
        if (this.battlesPlayed <= 0L) {
            return 0.0;
        }
        return (double)this.wins * 100.0 / (double)this.battlesPlayed;
    }

    public String winRatePercentText() {
        return String.format(Locale.US, "%.2f", this.winRatePercent());
    }
}

