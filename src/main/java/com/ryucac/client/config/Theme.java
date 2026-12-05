package com.ryucac.client.config;

/** HUD text color presets, cycled from the ClickGUI and saved in the config. */
public final class Theme {
    private static final String[] NAMES = {"Lavender", "White", "Cyan", "Green", "Orange", "Pink"};
    private static final int[] COLORS = {0xFFE8D6FF, 0xFFFFFFFF, 0xFF7FE8FF, 0xFF8CFF9E, 0xFFFFB45C, 0xFFFF8CC8};
    private static int index;

    private Theme() {}

    public static int hudColor() { return COLORS[index]; }
    public static String name() { return NAMES[index]; }
    public static int index() { return index; }

    public static void setIndex(int value) {
        index = (value >= 0 && value < COLORS.length) ? value : 0;
    }

    public static void next() { index = (index + 1) % COLORS.length; }
}
