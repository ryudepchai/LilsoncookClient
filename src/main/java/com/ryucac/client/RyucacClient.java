package com.ryucac.client;

import com.ryucac.client.config.ConfigManager;
import com.ryucac.client.config.Theme;
import com.ryucac.client.gui.RyucacClickGuiScreen;
import com.ryucac.client.module.ClientModules;
import com.ryucac.client.module.Module;
import com.ryucac.client.waypoint.WaypointStore;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.text.Text;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Clean-room client starter with local HUD utilities. */
public final class RyucacClient implements ClientModInitializer {
    private static final int ACCENT = 0xFFB56CFF;

    private static final int ZOOM_FOV = 30;

    private static KeyBinding clickGuiKey;
    private static KeyBinding zoomKey;
    private static boolean zooming;
    private static KeyBinding waypointAddKey;
    private static KeyBinding waypointClearKey;
    private static int savedFov;
    private static final Deque<Long> LEFT_CLICKS = new ArrayDeque<>();
    private static final Deque<Long> RIGHT_CLICKS = new ArrayDeque<>();
    private static boolean wasLeftDown;
    private static boolean wasRightDown;
    private static final DateTimeFormatter CLOCK_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private static final DateTimeFormatter CLOCK_12_FORMAT = DateTimeFormatter.ofPattern("hh:mm:ss a");
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final long SESSION_STARTED = System.currentTimeMillis();
    private static double previousX, previousY, previousZ;
    private static double horizontalSpeed, verticalSpeed, totalSpeed;
    private static double deltaX, deltaY, deltaZ;
    private static long previousSpeedSample;
    private static boolean hasSpeedSample;

    @Override
    public void onInitializeClient() {
        ConfigManager.load();

        clickGuiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ryucacclient.click_gui", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, KeyBinding.Category.MISC));

        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ryucacclient.zoom", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_C, KeyBinding.Category.MISC));

        waypointAddKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ryucacclient.waypoint_add", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_V, KeyBinding.Category.MISC));
        waypointClearKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.ryucacclient.waypoint_clear", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_B, KeyBinding.Category.MISC));

        ClientLifecycleEvents.CLIENT_STOPPING.register(RyucacClient::restoreFov);

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            updateZoom(client);
            updateWaypointKeys(client);
            while (clickGuiKey.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new RyucacClickGuiScreen());
            }
        });

        HudRenderCallback.EVENT.register((drawContext, tickCounter) -> {
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.options.hudHidden) return;
            updateClickCounters();
            updateMovementMetrics(client);
            renderLeftHud(drawContext, client);
            renderKeystrokes(drawContext, client);
            renderWaypoints(drawContext, client);
            renderArrayList(drawContext, client);
        });
    }

    private static void renderLeftHud(DrawContext ctx, MinecraftClient client) {
        int y = 8;
        if (ClientModules.WATERMARK.isEnabled()) {
            ctx.drawTextWithShadow(client.textRenderer, Text.literal("lilsoncook-ksmp client"), 8, y, ACCENT);
            y += 14;
        }
        if (ClientModules.COORDINATES.isEnabled()) {
            String xyz = String.format("XYZ: %.1f / %.1f / %.1f",
                    client.player.getX(), client.player.getY(), client.player.getZ());
            ctx.drawTextWithShadow(client.textRenderer, Text.literal(xyz), 8, y, Theme.hudColor());
            y += 12;
        }
        if (ClientModules.FPS.isEnabled()) {
            ctx.drawTextWithShadow(client.textRenderer, Text.literal("FPS: " + client.getCurrentFps()), 8, y, Theme.hudColor());
            y += 12;
        }
        if (ClientModules.PING.isEnabled()) {
            PlayerListEntry entry = client.getNetworkHandler() == null
                    ? null : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            String ping = entry == null ? "Ping: --" : "Ping: " + entry.getLatency() + " ms";
            ctx.drawTextWithShadow(client.textRenderer, Text.literal(ping), 8, y, Theme.hudColor());
            y += 12;
        }
        if (ClientModules.DIRECTION.isEnabled()) {
            float yaw = client.player.getYaw() % 360.0F;
            if (yaw < 0) yaw += 360.0F;
            String[] directions = {"South", "South-West", "West", "North-West", "North", "North-East", "East", "South-East"};
            int index = Math.round(yaw / 45.0F) % 8;
            ctx.drawTextWithShadow(client.textRenderer, Text.literal("Facing: " + directions[index]), 8, y, Theme.hudColor());
            y += 12;
        }
        if (ClientModules.CPS.isEnabled()) {
            ctx.drawTextWithShadow(client.textRenderer, Text.literal("CPS: " + LEFT_CLICKS.size() + " | " + RIGHT_CLICKS.size()), 8, y, Theme.hudColor());
            y += 12;
        }
        if (ClientModules.CLOCK.isEnabled()) {
            ctx.drawTextWithShadow(client.textRenderer, Text.literal("Time: " + LocalTime.now().format(CLOCK_FORMAT)), 8, y, Theme.hudColor());
            y += 12;
        }
        renderExtraHud(ctx, client, y);
    }

    private static void updateMovementMetrics(MinecraftClient client) {
        double x = client.player.getX();
        double y = client.player.getY();
        double z = client.player.getZ();
        long now = System.currentTimeMillis();
        if (hasSpeedSample) {
            double seconds = Math.max(0.001, (now - previousSpeedSample) / 1000.0);
            deltaX = x - previousX;
            deltaY = y - previousY;
            deltaZ = z - previousZ;
            horizontalSpeed = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) / seconds;
            verticalSpeed = deltaY / seconds;
            totalSpeed = Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ) / seconds;
        }
        previousX = x; previousY = y; previousZ = z;
        previousSpeedSample = now;
        hasSpeedSample = true;
    }

    private static void renderExtraHud(DrawContext ctx, MinecraftClient client, int y) {
        long window = GLFW.glfwGetCurrentContext();
        boolean w = keyDown(window, GLFW.GLFW_KEY_W);
        boolean a = keyDown(window, GLFW.GLFW_KEY_A);
        boolean s = keyDown(window, GLFW.GLFW_KEY_S);
        boolean d = keyDown(window, GLFW.GLFW_KEY_D);
        boolean jump = keyDown(window, GLFW.GLFW_KEY_SPACE);
        boolean sneak = keyDown(window, GLFW.GLFW_KEY_LEFT_SHIFT);
        boolean sprint = keyDown(window, GLFW.GLFW_KEY_LEFT_CONTROL);
        double x = client.player.getX();
        double py = client.player.getY();
        double z = client.player.getZ();
        float yaw = client.player.getYaw();
                float pitch = client.player.getPitch();
        float normalizedYaw = yaw % 360.0F;
        if (normalizedYaw < 0) normalizedYaw += 360.0F;
        long elapsed = Math.max(0L, System.currentTimeMillis() - SESSION_STARTED);
        String movement = (w ? "W" : "") + (a ? "A" : "") + (s ? "S" : "") + (d ? "D" : "");
        if (movement.isEmpty()) movement = "Idle";
        int mx = window == 0L ? 0 : GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT);
        int rx = window == 0L ? 0 : GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT);
        boolean focused = window != 0L && GLFW.glfwGetWindowAttrib(window, GLFW.GLFW_FOCUSED) == GLFW.GLFW_TRUE;
        String serverType = client.getNetworkHandler() == null ? "Singleplayer / Offline" : "Multiplayer";

        y = drawExtra(ctx, client, ClientModules.PITCH, "Pitch: " + String.format("%.1f", pitch), y);
        y = drawExtra(ctx, client, ClientModules.CHUNK_COORDS, "Chunk: " + ((int)Math.floor(x) >> 4) + ", " + ((int)Math.floor(z) >> 4), y);
        y = drawExtra(ctx, client, ClientModules.BLOCK_COORDS, "Block: " + (int)Math.floor(x) + ", " + (int)Math.floor(py) + ", " + (int)Math.floor(z), y);
        y = drawExtra(ctx, client, ClientModules.HORIZONTAL_SPEED, String.format("H-Speed: %.2f b/s", horizontalSpeed), y);
        y = drawExtra(ctx, client, ClientModules.VERTICAL_SPEED, String.format("V-Speed: %.2f b/s", verticalSpeed), y);
        y = drawExtra(ctx, client, ClientModules.TOTAL_SPEED, String.format("Speed: %.2f b/s", totalSpeed), y);
        y = drawExtra(ctx, client, ClientModules.MOVEMENT_STATE, "Movement: " + movement, y);
        y = drawExtra(ctx, client, ClientModules.MOUSE_BUTTONS, "Mouse: L" + (mx == GLFW.GLFW_PRESS ? " down" : " up") + " / R" + (rx == GLFW.GLFW_PRESS ? " down" : " up"), y);
        y = drawExtra(ctx, client, ClientModules.WINDOW_RESOLUTION, "Resolution: " + client.getWindow().getScaledWidth() + "x" + client.getWindow().getScaledHeight(), y);
        y = drawExtra(ctx, client, ClientModules.SCREEN_STATE, "Screen: " + (client.currentScreen == null ? "Gameplay" : "Menu / GUI"), y);
        y = drawExtra(ctx, client, ClientModules.SESSION_TIMER, "Session: " + formatDuration(elapsed), y);
        y = drawExtra(ctx, client, ClientModules.DATE, "Date: " + LocalDate.now().format(DATE_FORMAT), y);
        y = drawExtra(ctx, client, ClientModules.SERVER_INFO, "Server: " + serverType, y);
        y = drawExtra(ctx, client, ClientModules.CONNECTION_STATUS, "Connection: " + (client.getNetworkHandler() == null ? "Offline" : "Connected"), y);
        y = drawExtra(ctx, client, ClientModules.FACING_DEGREES, String.format("Facing: %.1f°", normalizedYaw), y);
        y = drawExtra(ctx, client, ClientModules.JUMP_STATE, "Jump: " + (jump ? "Pressed" : "Released"), y);
        y = drawExtra(ctx, client, ClientModules.SNEAK_STATE, "Sneak: " + (sneak ? "Pressed" : "Released"), y);
        y = drawExtra(ctx, client, ClientModules.SPRINT_STATE, "Sprint key: " + (sprint ? "Pressed" : "Released"), y);
        y = drawExtra(ctx, client, ClientModules.FORWARD_INPUT, "Forward: " + (w ? "W" : s ? "S" : "None"), y);
        y = drawExtra(ctx, client, ClientModules.STRAFE_INPUT, "Strafe: " + (a ? "Left" : d ? "Right" : "None"), y);
        y = drawExtra(ctx, client, ClientModules.POSITION_DELTA, String.format("Delta: %.2f / %.2f / %.2f", deltaX, deltaY, deltaZ), y);
        y = drawExtra(ctx, client, ClientModules.CLOCK_12H, "Time: " + LocalTime.now().format(CLOCK_12_FORMAT), y);
        y = drawExtra(ctx, client, ClientModules.YAW, String.format("Yaw: %.1f°", yaw), y);
        String[] compass = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        y = drawExtra(ctx, client, ClientModules.DIRECTION_ARROW, "Compass: " + compass[Math.round(normalizedYaw / 45.0F) % 8], y);
        y = drawExtra(ctx, client, ClientModules.PLAYER_HEIGHT, String.format("Height Y: %.2f", py), y);
        y = drawExtra(ctx, client, ClientModules.X_COORDINATE, String.format("X: %.2f", x), y);
        y = drawExtra(ctx, client, ClientModules.Z_COORDINATE, String.format("Z: %.2f", z), y);
        y = drawExtra(ctx, client, ClientModules.COORDINATE_FRACTION, String.format("XYZ precise: %.3f / %.3f / %.3f", x, py, z), y);
        y = drawExtra(ctx, client, ClientModules.WINDOW_FOCUS, "Window: " + (focused ? "Focused" : "Unfocused"), y);
        y = drawExtra(ctx, client, ClientModules.INPUT_SUMMARY, "Input: " + movement + (jump ? " + Jump" : ""), y);
        int bx = (int) Math.floor(x), by = (int) Math.floor(py), bz = (int) Math.floor(z);
        int chunkX = bx >> 4, chunkZ = bz >> 4;
        int localX = Math.floorMod(bx, 16), localZ = Math.floorMod(bz, 16);
        int regionX = Math.floorDiv(chunkX, 32), regionZ = Math.floorDiv(chunkZ, 32);
        String cardinal = compass[Math.round(normalizedYaw / 90.0F) % 4 * 2];
        String pitchDirection = pitch < -1.0F ? "Up" : pitch > 1.0F ? "Down" : "Level";
        String quadrant = normalizedYaw < 90 ? "I" : normalizedYaw < 180 ? "II" : normalizedYaw < 270 ? "III" : "IV";
        double originHorizontal = Math.sqrt(x * x + z * z);
        double origin3d = Math.sqrt(x * x + py * py + z * z);
        String altitude = py < 0 ? "Below Y0" : py < 64 ? "Low" : py < 128 ? "Mid" : "High";
        int fps = client.getCurrentFps();
        long pingValue = -1L;
        PlayerListEntry pingEntry = client.getNetworkHandler() == null ? null : client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
        if (pingEntry != null) pingValue = pingEntry.getLatency();
        long elapsedMinutes = elapsed / 60000L;
        LocalDateTime nowLocal = LocalDateTime.now();
        y = drawExtra(ctx, client, ClientModules.BLOCK_X, "Block X: " + bx, y);
        y = drawExtra(ctx, client, ClientModules.BLOCK_Y, "Block Y: " + by, y);
        y = drawExtra(ctx, client, ClientModules.BLOCK_Z, "Block Z: " + bz, y);
        y = drawExtra(ctx, client, ClientModules.CHUNK_X, "Chunk X: " + chunkX, y);
        y = drawExtra(ctx, client, ClientModules.CHUNK_Z, "Chunk Z: " + chunkZ, y);
        y = drawExtra(ctx, client, ClientModules.REGION_X, "Region X: " + regionX, y);
        y = drawExtra(ctx, client, ClientModules.REGION_Z, "Region Z: " + regionZ, y);
        y = drawExtra(ctx, client, ClientModules.LOCAL_CHUNK_X, "Local Chunk X: " + localX, y);
        y = drawExtra(ctx, client, ClientModules.LOCAL_CHUNK_Z, "Local Chunk Z: " + localZ, y);
        y = drawExtra(ctx, client, ClientModules.YAW_CARDINAL, "Cardinal: " + cardinal, y);
        y = drawExtra(ctx, client, ClientModules.PITCH_DIRECTION, "Look: " + pitchDirection, y);
        y = drawExtra(ctx, client, ClientModules.CAMERA_QUADRANT, "Yaw Quadrant: " + quadrant, y);
        y = drawExtra(ctx, client, ClientModules.ORIGIN_DISTANCE, String.format("Origin 2D: %.1f", originHorizontal), y);
        y = drawExtra(ctx, client, ClientModules.ORIGIN_DISTANCE_3D, String.format("Origin 3D: %.1f", origin3d), y);
        y = drawExtra(ctx, client, ClientModules.ALTITUDE_BAND, "Altitude: " + altitude, y);
        y = drawExtra(ctx, client, ClientModules.HEIGHT_ABOVE_ZERO, String.format("Above Y0: %.2f", Math.max(0, py)), y);
        y = drawExtra(ctx, client, ClientModules.HEIGHT_BELOW_ZERO, String.format("Below Y0: %.2f", Math.max(0, -py)), y);
        y = drawExtra(ctx, client, ClientModules.DIAGONAL_INPUT, "Diagonal: " + (((w || s) && (a || d)) ? "Yes" : "No"), y);
        y = drawExtra(ctx, client, ClientModules.FORWARD_BACK_INPUT, "Forward/Back: " + (w ? "W" : "-") + "/" + (s ? "S" : "-"), y);
        y = drawExtra(ctx, client, ClientModules.LEFT_RIGHT_INPUT, "Left/Right: " + (a ? "A" : "-") + "/" + (d ? "D" : "-"), y);
        y = drawExtra(ctx, client, ClientModules.FPS_FRAME_TIME, "Frame Time: " + (fps > 0 ? String.format("%.2f ms", 1000.0 / fps) : "--"), y);
        y = drawExtra(ctx, client, ClientModules.FPS_STATUS, "FPS Status: " + (fps >= 120 ? "Smooth" : fps >= 60 ? "Good" : fps >= 30 ? "Low" : "Very Low"), y);
        y = drawExtra(ctx, client, ClientModules.PING_STATUS, "Ping Status: " + (pingValue < 0 ? "Unavailable" : pingValue < 80 ? "Good" : pingValue < 160 ? "Fair" : "High"), y);
        y = drawExtra(ctx, client, ClientModules.SESSION_MINUTES, "Session Minutes: " + elapsedMinutes, y);
        y = drawExtra(ctx, client, ClientModules.SESSION_HOURS, String.format("Session Hours: %.2f", elapsed / 3600000.0), y);
        y = drawExtra(ctx, client, ClientModules.SYSTEM_HOUR, "Hour: " + nowLocal.getHour(), y);
        y = drawExtra(ctx, client, ClientModules.SYSTEM_MINUTE, "Minute: " + nowLocal.getMinute(), y);
        y = drawExtra(ctx, client, ClientModules.SYSTEM_SECOND, "Second: " + nowLocal.getSecond(), y);
        y = drawExtra(ctx, client, ClientModules.YAW_SIGN, "Yaw Sign: " + (yaw >= 0 ? "+" : "-") + String.format("%.1f", normalizedYaw), y);
        y = drawExtra(ctx, client, ClientModules.PITCH_SIGN, "Pitch Sign: " + (pitch >= 0 ? "+" : "") + String.format("%.1f", pitch), y);
        y = drawExtra(ctx, client, ClientModules.POSITION_SUMMARY, "Position: " + Math.round(x) + ", " + Math.round(py) + ", " + Math.round(z), y);
        if (ClientModules.ARMOR_STATUS.isEnabled()) y = drawExtra(ctx, client, ClientModules.ARMOR_STATUS, armorStatus(client), y);
        if (ClientModules.TOTEM_COUNTER.isEnabled()) y = drawExtra(ctx, client, ClientModules.TOTEM_COUNTER, "Totems: " + countTotems(client), y);
        y = drawExtra(ctx, client, ClientModules.SPEED, String.format("Speed: %.2f b/s", totalSpeed), y);
        if (ClientModules.BIOME.isEnabled()) y = drawExtra(ctx, client, ClientModules.BIOME, "Biome: " + biomeName(client), y);
        if (ClientModules.DURABILITY.isEnabled()) y = drawExtra(ctx, client, ClientModules.DURABILITY, "Durability: " + heldDurability(client), y);
        if (ClientModules.NETHER_COORDS.isEnabled()) y = drawExtra(ctx, client, ClientModules.NETHER_COORDS, netherCoords(client), y);
        if (ClientModules.MEMORY_USAGE.isEnabled()) y = drawExtra(ctx, client, ClientModules.MEMORY_USAGE, memoryUsage(), y);
        if (ClientModules.HELD_ITEM.isEnabled()) y = drawExtra(ctx, client, ClientModules.HELD_ITEM, "Item: " + heldItem(client), y);
        if (ClientModules.HEALTH.isEnabled()) y = drawExtra(ctx, client, ClientModules.HEALTH,
                String.format("Health: %.1f / %.1f", client.player.getHealth(), client.player.getMaxHealth()), y);
        if (ClientModules.HUNGER.isEnabled()) y = drawExtra(ctx, client, ClientModules.HUNGER,
                String.format("Food: %d  Saturation: %.1f", client.player.getHungerManager().getFoodLevel(),
                        client.player.getHungerManager().getSaturationLevel()), y);
        if (ClientModules.XP_LEVEL.isEnabled()) y = drawExtra(ctx, client, ClientModules.XP_LEVEL,
                String.format("XP: level %d (%.0f%%)", client.player.experienceLevel, client.player.experienceProgress * 100.0F), y);
        if (ClientModules.LIGHT_LEVEL.isEnabled() && client.world != null) y = drawExtra(ctx, client, ClientModules.LIGHT_LEVEL,
                "Light: " + client.world.getLightLevel(client.player.getBlockPos()), y);
        if (ClientModules.LOOKING_AT.isEnabled()) y = drawExtra(ctx, client, ClientModules.LOOKING_AT, "Looking at: " + lookingAt(client), y);
        if (ClientModules.TARGET_DISTANCE.isEnabled()) y = drawExtra(ctx, client, ClientModules.TARGET_DISTANCE, targetDistance(client), y);
        if (ClientModules.OFFHAND_ITEM.isEnabled()) y = drawExtra(ctx, client, ClientModules.OFFHAND_ITEM, "Offhand: " + offhandItem(client), y);
        if (ClientModules.AIR_SUPPLY.isEnabled()) y = drawExtra(ctx, client, ClientModules.AIR_SUPPLY,
                "Air: " + client.player.getAir() + " / " + client.player.getMaxAir(), y);
        if (ClientModules.FREE_SLOTS.isEnabled()) y = drawExtra(ctx, client, ClientModules.FREE_SLOTS, freeSlots(client), y);
        if (ClientModules.ITEM_COUNT.isEnabled()) drawExtra(ctx, client, ClientModules.ITEM_COUNT, "Count: " + heldCount(client), y);
    }

    private static void updateWaypointKeys(MinecraftClient client) {
        while (waypointAddKey.wasPressed()) {
            if (!ClientModules.WAYPOINTSMODULE.isEnabled() || client.player == null
                    || client.world == null || client.currentScreen != null) continue;
            WaypointStore.add(client.player.getX(), client.player.getY(), client.player.getZ(), dimensionOf(client));
            ConfigManager.save();
        }
        while (waypointClearKey.wasPressed()) {
            if (ClientModules.WAYPOINTSMODULE.isEnabled() && client.currentScreen == null) {
                WaypointStore.clear();
                ConfigManager.save();
            }
        }
    }

    private static String dimensionOf(MinecraftClient client) {
        return client.world == null ? "" : client.world.getRegistryKey().getValue().toString();
    }

    private static void renderWaypoints(DrawContext ctx, MinecraftClient client) {
        if (!ClientModules.WAYPOINTSMODULE.isEnabled() || WaypointStore.all().isEmpty() || client.world == null) return;
        String dimension = dimensionOf(client);
        String[] arrows = {"\u2191", "\u2197", "\u2192", "\u2198", "\u2193", "\u2199", "\u2190", "\u2196"};
        int y = client.getWindow().getScaledHeight() / 2 - 40;
        ctx.drawTextWithShadow(client.textRenderer, Text.literal("Waypoints"), 8, y, ACCENT);
        y += 12;
        for (WaypointStore.Waypoint wp : WaypointStore.all()) {
            String line;
            if (!wp.dimension().equals(dimension)) {
                line = wp.name() + ": other dimension";
            } else {
                double dx = wp.x() - client.player.getX();
                double dz = wp.z() - client.player.getZ();
                double distance = Math.sqrt(dx * dx + dz * dz);
                double targetYaw = Math.toDegrees(Math.atan2(-dx, dz));
                double relative = ((targetYaw - client.player.getYaw()) % 360.0 + 360.0) % 360.0;
                String arrow = arrows[(int) Math.round(relative / 45.0) % 8];
                line = String.format("%s: %s %.0f m", wp.name(), arrow, distance);
            }
            ctx.drawTextWithShadow(client.textRenderer, Text.literal(line), 8, y, Theme.hudColor());
            y += 12;
        }
    }

    private static String freeSlots(MinecraftClient client) {
        var inventory = client.player.getInventory();
        int slots = Math.min(36, inventory.size());
        int free = 0;
        for (int i = 0; i < slots; i++) {
            if (inventory.getStack(i).isEmpty()) free++;
        }
        return "Free slots: " + free + " / " + slots;
    }

    private static String heldCount(MinecraftClient client) {
        ItemStack held = client.player.getMainHandStack();
        if (held.isEmpty()) return "-";
        var inventory = client.player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(held.getItem())) total += stack.getCount();
        }
        return held.getName().getString() + ": " + total;
    }

    private static String lookingAt(MinecraftClient client) {
        HitResult hit = client.crosshairTarget;
        if (client.world == null || hit == null || hit.getType() != HitResult.Type.BLOCK) return "-";
        BlockPos pos = ((BlockHitResult) hit).getBlockPos();
        return client.world.getBlockState(pos).getBlock().getName().getString();
    }

    private static String targetDistance(MinecraftClient client) {
        HitResult hit = client.crosshairTarget;
        if (hit == null || hit.getType() == HitResult.Type.MISS) return "Target: -";
        return String.format("Target: %.1f m", client.player.getEyePos().distanceTo(hit.getPos()));
    }

    private static String offhandItem(MinecraftClient client) {
        ItemStack stack = client.player.getOffHandStack();
        if (stack.isEmpty()) return "-";
        String name = stack.getName().getString();
        return stack.getCount() > 1 ? name + " x" + stack.getCount() : name;
    }

    private static String memoryUsage() {
        Runtime runtime = Runtime.getRuntime();
        long used = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
        long max = runtime.maxMemory() / (1024L * 1024L);
        return "Memory: " + used + " / " + max + " MB";
    }

    private static String heldItem(MinecraftClient client) {
        ItemStack held = client.player.getMainHandStack();
        if (held.isEmpty()) return "-";
        String name = held.getName().getString();
        return held.getCount() > 1 ? name + " x" + held.getCount() : name;
    }

    private static String netherCoords(MinecraftClient client) {
        String dimension = dimensionOf(client);
        double x = client.player.getX();
        double z = client.player.getZ();
        if (dimension.endsWith("the_nether")) {
            return String.format("Overworld: %d, %d", (int) Math.floor(x * 8.0), (int) Math.floor(z * 8.0));
        }
        if (dimension.endsWith("overworld")) {
            return String.format("Nether: %d, %d", (int) Math.floor(x / 8.0), (int) Math.floor(z / 8.0));
        }
        return "Nether: n/a here";
    }

    private static String armorStatus(MinecraftClient client) {
        EquipmentSlot[] slots = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
        StringBuilder sb = new StringBuilder("Armor: ");
        for (int i = 0; i < slots.length; i++) {
            if (i > 0) sb.append(" | ");
            ItemStack stack = client.player.getEquippedStack(slots[i]);
            if (stack.isEmpty()) {
                sb.append("-");
            } else if (stack.isDamageable() && stack.getMaxDamage() > 0) {
                int left = stack.getMaxDamage() - stack.getDamage();
                sb.append(Math.round(100.0 * left / stack.getMaxDamage())).append("%");
            } else {
                sb.append("OK");
            }
        }
        return sb.toString();
    }

    private static int countTotems(MinecraftClient client) {
        int count = 0;
        var inventory = client.player.getInventory();
        for (int i = 0; i < inventory.size(); i++) {
            ItemStack stack = inventory.getStack(i);
            if (stack.isOf(Items.TOTEM_OF_UNDYING)) count += stack.getCount();
        }
        return count;
    }

    private static String biomeName(MinecraftClient client) {
        if (client.world == null) return "unknown";
        return client.world.getBiome(client.player.getBlockPos()).getKey()
                .map(key -> key.getValue().getPath().replace('_', ' '))
                .orElse("unknown");
    }

    private static String heldDurability(MinecraftClient client) {
        ItemStack held = client.player.getMainHandStack();
        if (held.isEmpty() || !held.isDamageable()) return "-";
        return (held.getMaxDamage() - held.getDamage()) + "/" + held.getMaxDamage();
    }

    private static void updateZoom(MinecraftClient client) {
        boolean want = ClientModules.ZOOM.isEnabled() && zoomKey.isPressed() && client.currentScreen == null;
        var fov = client.options.getFov();
        if (want && !zooming) {
            savedFov = fov.getValue();
            fov.setValue(ZOOM_FOV);
            zooming = true;
        } else if (!want && zooming) {
            fov.setValue(savedFov);
            zooming = false;
        }
    }

    private static void restoreFov(MinecraftClient client) {
        if (zooming) {
            client.options.getFov().setValue(savedFov);
            zooming = false;
        }
    }

    private static int drawExtra(DrawContext ctx, MinecraftClient client, Module module, String text, int y) {
        if (!module.isEnabled()) return y;
        ctx.drawTextWithShadow(client.textRenderer, Text.literal(text), 8, y, Theme.hudColor());
        return y + 12;
    }

    private static boolean keyDown(long window, int key) {
        return window != 0L && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    private static String formatDuration(long millis) {
        long seconds = millis / 1000L;
        return String.format("%02d:%02d", seconds / 60L, seconds % 60L);
    }


    private static void updateClickCounters() {
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0L) return;
        boolean left = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS;
        boolean right = GLFW.glfwGetMouseButton(window, GLFW.GLFW_MOUSE_BUTTON_RIGHT) == GLFW.GLFW_PRESS;
        long now = System.currentTimeMillis();
        if (left && !wasLeftDown) LEFT_CLICKS.addLast(now);
        if (right && !wasRightDown) RIGHT_CLICKS.addLast(now);
        wasLeftDown = left;
        wasRightDown = right;
        trimClicks(LEFT_CLICKS, now);
        trimClicks(RIGHT_CLICKS, now);
    }

    private static void trimClicks(Deque<Long> clicks, long now) {
        while (!clicks.isEmpty() && now - clicks.peekFirst() > 1000L) clicks.removeFirst();
    }

    private static void renderKeystrokes(DrawContext ctx, MinecraftClient client) {
        if (!ClientModules.KEYSTROKES.isEnabled()) return;
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0L) return;
        int x = 8;
        int y = client.getWindow().getScaledHeight() - 52;
        drawKey(ctx, client, window, "W", GLFW.GLFW_KEY_W, x + 22, y);
        drawKey(ctx, client, window, "A", GLFW.GLFW_KEY_A, x, y + 18);
        drawKey(ctx, client, window, "S", GLFW.GLFW_KEY_S, x + 22, y + 18);
        drawKey(ctx, client, window, "D", GLFW.GLFW_KEY_D, x + 44, y + 18);
        drawKey(ctx, client, window, "J", GLFW.GLFW_KEY_SPACE, x + 22, y + 36);
    }

    private static void drawKey(DrawContext ctx, MinecraftClient client, long window, String label, int key, int x, int y) {
        boolean down = GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
        ctx.fill(x, y, x + 20, y + 16, down ? 0xE05A397E : 0xB0181422);
        ctx.drawTextWithShadow(client.textRenderer, Text.literal(label), x + 6, y + 4,
                down ? 0xFFFFFFFF : Theme.hudColor());
    }

    private static void renderArrayList(DrawContext ctx, MinecraftClient client) {
        if (!ClientModules.ARRAY_LIST.isEnabled()) return;

        List<Module> active = new ArrayList<>();
        for (Module module : ClientModules.ALL) {
            if (module.isEnabled()) active.add(module);
        }
        active.sort(Comparator.comparingInt((Module m) -> client.textRenderer.getWidth(m.name())).reversed());

        int screenW = client.getWindow().getScaledWidth();
        int y = 4;
        for (Module module : active) {
            int w = client.textRenderer.getWidth(module.name());
            int x = screenW - w - 8;
            ctx.fill(x - 3, y - 1, screenW - 2, y + 10, 0x90121020);
            ctx.fill(screenW - 4, y - 1, screenW - 2, y + 10, ACCENT);
            ctx.drawTextWithShadow(client.textRenderer, Text.literal(module.name()), x, y + 1, Theme.hudColor());
            y += 11;
        }
    }
}
