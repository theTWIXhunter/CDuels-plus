/*
 * Decompiled with CFR 0.152.
 */
package capy.cduels.gui;

import capy.cduels.gui.BaseMenuHolder;

public class KitEditorLayoutHolder
extends BaseMenuHolder {
    private final String kitName;

    public KitEditorLayoutHolder(String kitName) {
        this.kitName = kitName;
    }

    public String getKitName() {
        return this.kitName;
    }
}

