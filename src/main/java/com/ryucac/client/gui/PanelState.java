package com.ryucac.client.gui;

/** Position, collapsed state and scroll offset of one ClickGUI panel. */
public final class PanelState {
    public int x;
    public int y;
    public int scroll;
    public boolean open = true;

    public PanelState(int x, int y) {
        this.x = x;
        this.y = y;
    }
}
