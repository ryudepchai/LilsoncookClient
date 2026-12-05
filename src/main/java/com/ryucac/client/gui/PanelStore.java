package com.ryucac.client.gui;

import com.ryucac.client.module.Category;

import java.util.EnumMap;
import java.util.Map;

/** Panel states kept for the whole session and saved in the config file. */
public final class PanelStore {
    public static final Map<Category, PanelState> STATE = new EnumMap<>(Category.class);

    private PanelStore() {}
}
