package capy.cduels.gui;

import java.util.UUID;
import java.util.List;

public class ArenaSelectionHolder extends BaseMenuHolder {
    private final UUID targetId;
    private final List<UUID> targetIds;
    private final String kitName;
    private final int page;
    private final boolean testDuel;
    private final boolean groupChallenge;

    public ArenaSelectionHolder(UUID targetId, String kitName, int page) {
        this(targetId, kitName, page, false);
    }

    public ArenaSelectionHolder(UUID targetId, String kitName, int page, boolean testDuel) {
        this(targetId, List.of(targetId), kitName, page, testDuel, false);
    }

    public ArenaSelectionHolder(List<UUID> targetIds, String kitName, int page, boolean groupChallenge) {
        this(targetIds.get(0), targetIds, kitName, page, false, groupChallenge);
    }

    private ArenaSelectionHolder(UUID targetId, List<UUID> targetIds, String kitName, int page, boolean testDuel, boolean groupChallenge) {
        this.targetId = targetId;
        this.targetIds = List.copyOf(targetIds);
        this.kitName = kitName;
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

    public String getKitName() {
        return this.kitName;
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
