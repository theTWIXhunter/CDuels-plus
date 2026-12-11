/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.gui;

import capy.cduels.gui.BaseMenuHolder;
import java.util.UUID;

public class KitSelectionHolder
extends BaseMenuHolder {
    private final UUID targetId;
    private final int page;
    private final boolean testDuel;

    public KitSelectionHolder(UUID targetId, int page) {
        this(targetId, page, false);
    }

    public KitSelectionHolder(UUID targetId, int page, boolean testDuel) {
        this.targetId = targetId;
        this.page = page;
        this.testDuel = testDuel;
    }

    public UUID getTargetId() {
        return this.targetId;
    }

    public int getPage() {
        return this.page;
    }

    public boolean isTestDuel() {
        return this.testDuel;
    }
}

