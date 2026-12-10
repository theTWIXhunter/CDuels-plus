/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.gui;

import capy.cduels.gui.BaseMenuHolder;

public class KitViewerHolder
extends BaseMenuHolder {
    private final String kitName;

    public KitViewerHolder(String kitName) {
        this.kitName = kitName;
    }

    public String getKitName() {
        return this.kitName;
    }
}

