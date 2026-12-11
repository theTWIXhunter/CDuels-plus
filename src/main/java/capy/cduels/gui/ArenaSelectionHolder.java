package capy.cduels.gui;

import java.util.UUID;

public class ArenaSelectionHolder extends BaseMenuHolder {
    private final UUID targetId;
    private final String kitName;
    private final int page;
    private final boolean testDuel;

    public ArenaSelectionHolder(UUID targetId, String kitName, int page) {
        this(targetId, kitName, page, false);
    }

    public ArenaSelectionHolder(UUID targetId, String kitName, int page, boolean testDuel) {
        this.targetId = targetId;
        this.kitName = kitName;
        this.page = page;
        this.testDuel = testDuel;
    }

    public UUID getTargetId() {
        return this.targetId;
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
}
