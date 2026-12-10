package capy.cduels.gui;

import java.util.UUID;

public class ArenaSelectionHolder extends BaseMenuHolder {
    private final UUID targetId;
    private final String kitName;
    private final int page;

    public ArenaSelectionHolder(UUID targetId, String kitName, int page) {
        this.targetId = targetId;
        this.kitName = kitName;
        this.page = page;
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
}
