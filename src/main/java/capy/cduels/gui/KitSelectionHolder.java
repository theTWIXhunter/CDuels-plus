/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.gui;

import capy.cduels.gui.BaseMenuHolder;
import java.util.List;
import java.util.UUID;

public class KitSelectionHolder
extends BaseMenuHolder {
    private final UUID targetId;
    private final List<UUID> targetIds;
    private final int page;
    private final boolean testDuel;
    private final boolean groupChallenge;

    public KitSelectionHolder(UUID targetId, int page) {
        this(targetId, page, false);
    }

    public KitSelectionHolder(UUID targetId, int page, boolean testDuel) {
        this(List.of(targetId), page, testDuel, false);
    }

    public KitSelectionHolder(List<UUID> targetIds, int page, boolean groupChallenge) {
        this(targetIds, page, false, groupChallenge);
    }

    private KitSelectionHolder(List<UUID> targetIds, int page, boolean testDuel, boolean groupChallenge) {
        this.targetIds = List.copyOf(targetIds);
        this.targetId = this.targetIds.get(0);
        this.page = page;
        this.testDuel = testDuel;
        this.groupChallenge = groupChallenge;
    }

    public UUID getTargetId() {
        return this.targetId;
    }

    public List<UUID> getTargetIds() {
        return this.targetIds;
    }

    public int getPage() {
        return this.page;
    }

    public boolean isTestDuel() {
        return this.testDuel;
    }

    public boolean isGroupChallenge() {
        return this.groupChallenge;
    }
}

