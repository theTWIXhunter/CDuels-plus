/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.duel;

import java.util.UUID;

public record RematchOffer(UUID opponentId, String kitName, long expiresAtMillis) {
    public boolean isExpired(long nowMillis) {
        return nowMillis >= this.expiresAtMillis;
    }
}

