/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.util;

public final class DuelEloUtil {
    public static final int DEFAULT_ELO = 1000;

    private DuelEloUtil() {
    }

    public static EloResult calculate(int winnerElo, int loserElo, int kFactor) {
        int safeWinner = Math.max(0, winnerElo);
        int safeLoser = Math.max(0, loserElo);
        int safeK = Math.max(1, kFactor);
        double expectedWinner = DuelEloUtil.expectedScore(safeWinner, safeLoser);
        double expectedLoser = DuelEloUtil.expectedScore(safeLoser, safeWinner);
        int winnerDelta = (int)Math.round((double)safeK * (1.0 - expectedWinner));
        int loserDelta = (int)Math.round((double)safeK * (0.0 - expectedLoser));
        return new EloResult(safeWinner + winnerDelta, safeLoser + loserDelta, winnerDelta, loserDelta);
    }

    private static double expectedScore(int rating, int opponentRating) {
        return 1.0 / (1.0 + Math.pow(10.0, (double)(opponentRating - rating) / 400.0));
    }

    public record EloResult(int winnerRating, int loserRating, int winnerDelta, int loserDelta) {
    }
}

