/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.data;

import java.util.UUID;

public record DuelHistoryEntry(long timestamp, UUID winnerId, UUID loserId, String kit, String arena, String reason, double winnerDamageDealt, double loserDamageDealt) {
}

