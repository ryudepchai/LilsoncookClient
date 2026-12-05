package com.ryucac.client.waypoint;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** In-memory list of local waypoints; persisted by ConfigManager. */
public final class WaypointStore {
    public record Waypoint(String name, double x, double y, double z, String dimension) {}

    public static final int MAX = 8;

    private static final List<Waypoint> LIST = new ArrayList<>();
    private static int nextId = 1;

    private WaypointStore() {}

    public static List<Waypoint> all() { return Collections.unmodifiableList(LIST); }

    public static int nextId() { return nextId; }

    public static void add(double x, double y, double z, String dimension) {
        if (LIST.size() >= MAX) LIST.remove(0);
        LIST.add(new Waypoint("WP " + nextId++, x, y, z, dimension));
    }

    public static void clear() { LIST.clear(); }

    /** Replace the contents (used when loading the config file). */
    public static void restore(List<Waypoint> waypoints, int next) {
        LIST.clear();
        for (Waypoint waypoint : waypoints) {
            if (LIST.size() < MAX) LIST.add(waypoint);
        }
        nextId = Math.max(1, next);
    }
}
