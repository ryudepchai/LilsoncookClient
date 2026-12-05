package com.ryucac.client.module;

/** Module categories shown as panels in the ClickGUI (empty ones are hidden). */
public enum Category {
    HUD("HUD"),
    POSITION("Position"), FACING("Facing"), MOTION("Motion"), INPUT("Input"),
    TIME("Time"), STATUS("Status"), PLAYER_STATS("Player Stats"),
    CLIENT("Client"),
    COMBAT("Combat"), MOVEMENT("Movement"), PLAYER("Player"),
    RENDER("Render"), WORLD("World"), MISC("Misc");

    private final String displayName;
    Category(String displayName) { this.displayName = displayName; }
    public String displayName() { return displayName; }
}
