package com.ryucac.client.config;

import com.ryucac.client.gui.PanelState;
import com.ryucac.client.gui.PanelStore;
import com.ryucac.client.module.Category;
import com.ryucac.client.module.ClientModules;
import com.ryucac.client.module.Module;
import com.ryucac.client.waypoint.WaypointStore;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

/** Saves and loads module states and waypoints in config/ryucacclient.properties. */
public final class ConfigManager {
    private ConfigManager() {}

    private static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("ryucacclient.properties");
    }

    public static void load() {
        Path path = file();
        if (!Files.exists(path)) return;
        Properties props = new Properties();
        try (InputStream in = Files.newInputStream(path)) {
            props.load(in);
        } catch (IOException ignored) {
            return;
        }
        for (Module module : ClientModules.ALL) {
            String value = props.getProperty("module." + module.name());
            if (value != null) module.setEnabled(Boolean.parseBoolean(value));
        }
        loadWaypoints(props);
        loadPanels(props);
        Theme.setIndex(parseInt(props.getProperty("theme.hud"), 0));
    }

    public static void save() {
        Properties props = new Properties();
        for (Module module : ClientModules.ALL) {
            props.setProperty("module." + module.name(), Boolean.toString(module.isEnabled()));
        }
        props.setProperty("theme.hud", Integer.toString(Theme.index()));
        List<WaypointStore.Waypoint> waypoints = WaypointStore.all();
        props.setProperty("waypoint.next", Integer.toString(WaypointStore.nextId()));
        props.setProperty("waypoint.count", Integer.toString(waypoints.size()));
        for (int i = 0; i < waypoints.size(); i++) {
            WaypointStore.Waypoint wp = waypoints.get(i);
            props.setProperty("waypoint." + i,
                    wp.name() + "|" + wp.x() + "|" + wp.y() + "|" + wp.z() + "|" + wp.dimension());
        }
        for (Map.Entry<Category, PanelState> entry : PanelStore.STATE.entrySet()) {
            PanelState panel = entry.getValue();
            props.setProperty("panel." + entry.getKey().name(), panel.x + "," + panel.y + "," + panel.open);
        }
        try (OutputStream out = Files.newOutputStream(file())) {
            props.store(out, "lilsoncook-ksmp client settings");
        } catch (IOException ignored) {
            // Settings simply will not persist this time.
        }
    }

    private static void loadPanels(Properties props) {
        for (Category category : Category.values()) {
            String raw = props.getProperty("panel." + category.name());
            if (raw == null) continue;
            String[] parts = raw.split(",");
            if (parts.length != 3) continue;
            try {
                PanelState state = new PanelState(Integer.parseInt(parts[0].trim()), Integer.parseInt(parts[1].trim()));
                state.open = Boolean.parseBoolean(parts[2].trim());
                PanelStore.STATE.put(category, state);
            } catch (NumberFormatException ignored) {
                // Skip a damaged entry.
            }
        }
    }

    private static void loadWaypoints(Properties props) {
        List<WaypointStore.Waypoint> loaded = new ArrayList<>();
        int count = parseInt(props.getProperty("waypoint.count"), 0);
        for (int i = 0; i < Math.min(count, WaypointStore.MAX); i++) {
            String raw = props.getProperty("waypoint." + i);
            if (raw == null) continue;
            String[] parts = raw.split("\\|", -1);
            if (parts.length != 5) continue;
            try {
                loaded.add(new WaypointStore.Waypoint(parts[0],
                        Double.parseDouble(parts[1]), Double.parseDouble(parts[2]),
                        Double.parseDouble(parts[3]), parts[4]));
            } catch (NumberFormatException ignored) {
                // Skip a damaged entry.
            }
        }
        WaypointStore.restore(loaded, parseInt(props.getProperty("waypoint.next"), loaded.size() + 1));
    }

    private static int parseInt(String value, int fallback) {
        if (value == null) return fallback;
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return fallback;
        }
    }
}
