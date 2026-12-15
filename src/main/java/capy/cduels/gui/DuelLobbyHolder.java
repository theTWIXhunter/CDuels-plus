package capy.cduels.gui;

import java.util.UUID;

public final class DuelLobbyHolder extends BaseMenuHolder {
    private final UUID lobbyId;
    private final int page;

    public DuelLobbyHolder(UUID lobbyId, int page) {
        this.lobbyId = lobbyId;
        this.page = page;
    }

    public UUID getLobbyId() {
        return this.lobbyId;
    }

    public int getPage() {
        return this.page;
    }
}
