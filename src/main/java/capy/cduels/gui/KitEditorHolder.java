/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.gui;

import capy.cduels.gui.BaseMenuHolder;

public class KitEditorHolder
extends BaseMenuHolder {
    private final String kitName;

    public KitEditorHolder(String kitName) {
        this.kitName = kitName;
    }

    public String getKitName() {
        return this.kitName;
    }
}

