package com.ryucac.client.gui;

import com.ryucac.client.config.ConfigManager;
import com.ryucac.client.config.Theme;
import com.ryucac.client.module.Category;
import com.ryucac.client.module.ClientModules;
import com.ryucac.client.module.Module;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.Click;
import net.minecraft.text.Text;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;

/** Responsive, scrollable ClickGUI for lilsoncook-ksmp client. */
public final class RyucacClickGuiScreen extends Screen {
    private static final int PANEL_W = 178;
    private static final int HEADER_H = 22;
    private static final int ROW_H = 16;
    private static final int GAP = 8;
    private static final int TOP = 34;
    private static final int FOOTER_H = 20;

    private static final int ACCENT = 0xFFB77CFF;
    private static final int ACCENT_SOFT = 0xFF7650A8;
    private static final int BACKDROP = 0xB8070610;
    private static final int HEADER_BG = 0xF01B1428;
    private static final int PANEL_BG = 0xE90E0B16;
    private static final int ROW_OFF = 0xA51A1523;
    private static final int ROW_ON = 0xD0372450;
    private static final int ROW_HOVER = 0x35FFFFFF;
    private static final int TEXT = 0xFFF4EFFA;
    private static final int MUTED = 0xFF9E93AD;
    private static final int DISABLED = 0xFF746C7D;

    private static final Map<Category, PanelState> STATE = PanelStore.STATE;
    private PanelState dragging;
    private int columns = 1;
    private int panelHeight = 150;
    private int visibleRows = 1;

    public RyucacClickGuiScreen() {
        super(Text.literal("lilsoncook-ksmp client"));
    }

    @Override
    protected void init() {
        int usable = Math.max(1, width - 20);
        columns = Math.max(1, Math.min(4, (usable + GAP) / (PANEL_W + GAP)));
        List<Category> categories = ClientModules.visibleCategories();
        int rows = Math.max(1, (categories.size() + columns - 1) / columns);
        int availableHeight = Math.max(HEADER_H + ROW_H + 2,
                height - TOP - FOOTER_H - 12 - (rows - 1) * GAP);
        panelHeight = Math.max(HEADER_H + ROW_H + 2, Math.min(availableHeight / rows, 300));
        visibleRows = Math.max(1, (panelHeight - HEADER_H - 2) / ROW_H);

        for (int i = 0; i < categories.size(); i++) {
            int col = i % columns;
            int row = i / columns;
            int x = 10 + col * (PANEL_W + GAP);
            int y = TOP + row * (panelHeight + GAP);
            PanelState panel = STATE.computeIfAbsent(categories.get(i), c -> new PanelState(x, y));
            panel.x = clamp(panel.x, 4, Math.max(4, width - PANEL_W - 4));
            panel.y = clamp(panel.y, TOP, Math.max(TOP, height - FOOTER_H - HEADER_H - 4));
            clampScroll(panel, categories.get(i));
        }
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        context.fill(0, 0, width, height, BACKDROP);

        // Small title strip.
        String titleText = "LILSONCOOK-KSMP CLIENT";
        String subtitle = "1.21.11  \u2022  MODULES";
        int titleW = textRenderer.getWidth(titleText);
        int stripRight = Math.min(width - 10, 19 + titleW + 12 + textRenderer.getWidth(subtitle) + 10);
        context.fill(10, 9, stripRight, 28, 0xD51A1326);
        context.fill(10, 9, 12, 28, ACCENT);
        context.drawTextWithShadow(textRenderer, Text.literal(titleText), 19, 15, TEXT);
        context.drawTextWithShadow(textRenderer, Text.literal(subtitle), 19 + titleW + 12, 15, MUTED);

        // Toolbar buttons (top right): HUD color, Reset layout, All off.
        List<ToolButton> buttons = toolButtons();
        int right = width - 10;
        for (ToolButton btn : buttons) {
            int w = buttonWidth(btn);
            int left = right - w;
            boolean over = inside(mouseX, mouseY, left, 9, right, 28);
            context.fill(left, 9, right, 28, over ? 0xF03A2452 : 0xD51A1326);
            context.fill(left, 9, left + 2, 28, ACCENT);
            int textX = left + 9;
            if (btn.swatch()) {
                context.fill(left + 9, 14, left + 21, 23, Theme.hudColor());
                textX = left + 27;
            }
            context.drawTextWithShadow(textRenderer, Text.literal(btn.label()), textX, 15, TEXT);
            right = left - 6;
        }

        Module hovered = null;
        for (Category category : ClientModules.visibleCategories()) {
            PanelState panel = STATE.get(category);
            if (panel == null) continue;
            List<Module> modules = ClientModules.inCategory(category);
            clampScroll(panel, category);
            int enabled = (int) modules.stream().filter(Module::isEnabled).count();
            int bottom = panel.open
                    ? panel.y + HEADER_H + Math.min(modules.size(), visibleRows) * ROW_H + 2
                    : panel.y + HEADER_H;

            context.fill(panel.x + 2, panel.y + 3, panel.x + PANEL_W + 2, bottom + 3, 0x55000000);
            context.fill(panel.x, panel.y, panel.x + PANEL_W, bottom, PANEL_BG);
            context.fill(panel.x, panel.y, panel.x + PANEL_W, panel.y + HEADER_H, HEADER_BG);
            context.fill(panel.x, panel.y + HEADER_H - 2, panel.x + PANEL_W, panel.y + HEADER_H, ACCENT_SOFT);
            context.drawTextWithShadow(textRenderer, Text.literal(category.displayName().toUpperCase()),
                    panel.x + 8, panel.y + 7, TEXT);
            String count = enabled + "/" + modules.size();
            int countWidth = textRenderer.getWidth(count);
            context.fill(panel.x + PANEL_W - countWidth - 25, panel.y + 4,
                    panel.x + PANEL_W - 19, panel.y + 18, 0xFF2B203B);
            context.drawTextWithShadow(textRenderer, Text.literal(count),
                    panel.x + PANEL_W - countWidth - 22, panel.y + 7, ACCENT);
            context.drawTextWithShadow(textRenderer, Text.literal(panel.open ? "−" : "+"),
                    panel.x + PANEL_W - 12, panel.y + 7, MUTED);

            if (!panel.open) continue;
            int start = panel.scroll;
            int end = Math.min(modules.size(), start + visibleRows);
            int y = panel.y + HEADER_H;
            for (int i = start; i < end; i++) {
                Module module = modules.get(i);
                boolean over = inside(mouseX, mouseY, panel.x, y, panel.x + PANEL_W, y + ROW_H);
                boolean implemented = module.isImplemented();
                context.fill(panel.x, y, panel.x + PANEL_W, y + ROW_H,
                        module.isEnabled() ? ROW_ON : ROW_OFF);
                if (over) {
                    context.fill(panel.x, y, panel.x + PANEL_W, y + ROW_H, ROW_HOVER);
                    hovered = module;
                }
                if (module.isEnabled()) context.fill(panel.x, y, panel.x + 2, y + ROW_H, ACCENT);
                String label = trimToWidth(module.name(), PANEL_W - 52);
                context.drawTextWithShadow(textRenderer, Text.literal(label),
                        panel.x + 8, y + 5, !implemented ? DISABLED : (module.isEnabled() ? TEXT : MUTED));
                String state = !implemented ? "SOON" : (module.isEnabled() ? "ON" : "OFF");
                int stateWidth = textRenderer.getWidth(state);
                int stateColor = !implemented ? DISABLED : (module.isEnabled() ? ACCENT : MUTED);
                context.drawTextWithShadow(textRenderer, Text.literal(state),
                        panel.x + PANEL_W - stateWidth - 7, y + 5, stateColor);
                y += ROW_H;
            }

            // Scroll position indicator.
            if (modules.size() > visibleRows) {
                int trackX = panel.x + PANEL_W - 3;
                int trackTop = panel.y + HEADER_H + 2;
                int trackBottom = Math.max(trackTop + 2, bottom - 2);
                context.fill(trackX, trackTop, trackX + 1, trackBottom, 0xFF30283A);
                int thumbH = Math.max(8, (trackBottom - trackTop) * visibleRows / modules.size());
                int maxScroll = Math.max(1, modules.size() - visibleRows);
                int thumbY = trackTop + (trackBottom - trackTop - thumbH) * panel.scroll / maxScroll;
                context.fill(trackX - 1, thumbY, trackX + 2, thumbY + thumbH, ACCENT);
            }
        }

        if (hovered != null) {
            String tip = hovered.description();
            String display = trimToWidth(tip, Math.max(80, width - 32));
            int w = textRenderer.getWidth(display);
            int tx = Math.max(8, Math.min(width - w - 8, mouseX + 12));
            int ty = Math.max(32, Math.min(height - 34, mouseY + 12));
            context.fill(tx - 5, ty - 4, tx + w + 5, ty + 13, 0xF01A1425);
            context.fill(tx - 5, ty - 4, tx + w + 5, ty - 3, ACCENT);
            context.drawTextWithShadow(textRenderer, Text.literal(display), tx, ty, TEXT);
        }

        int footerY = height - 19;
        context.fill(10, footerY, Math.max(11, width - 10), height - 6, 0xC9110D19);
        context.drawTextWithShadow(textRenderer,
                Text.literal("LMB Toggle  •  RMB Header Collapse  •  Drag Header Move  •  Wheel Scroll  •  ESC Close"),
                16, footerY + 6, 0xFFD0C5DF);
    }

    @Override
    public boolean mouseClicked(Click click, boolean doubled) {
        double mx = click.x();
        double my = click.y();
        int button = click.button();

        if (button == 0) {
            int right = width - 10;
            for (ToolButton btn : toolButtons()) {
                int left = right - buttonWidth(btn);
                if (inside(mx, my, left, 9, right, 28)) {
                    btn.action().run();
                    return true;
                }
                right = left - 6;
            }
        }

        for (Category category : ClientModules.visibleCategories()) {
            PanelState panel = STATE.get(category);
            if (panel == null) continue;
            if (inside(mx, my, panel.x, panel.y, panel.x + PANEL_W, panel.y + HEADER_H)) {
                if (button == 0) dragging = panel;
                else if (button == 1) panel.open = !panel.open;
                return true;
            }
            if (!panel.open || button != 0) continue;
            List<Module> modules = ClientModules.inCategory(category);
            int start = panel.scroll;
            int end = Math.min(modules.size(), start + visibleRows);
            int y = panel.y + HEADER_H;
            for (int i = start; i < end; i++) {
                Module module = modules.get(i);
                if (inside(mx, my, panel.x, y, panel.x + PANEL_W, y + ROW_H)) {
                    if (module.isImplemented()) {
                        module.toggle();
                        ConfigManager.save();
                    }
                    return true;
                }
                y += ROW_H;
            }
        }
        return super.mouseClicked(click, doubled);
    }

    @Override
    public boolean mouseDragged(Click click, double offsetX, double offsetY) {
        if (dragging != null && click.button() == 0) {
            dragging.x = clamp(dragging.x + (int) Math.round(offsetX), 4, Math.max(4, width - PANEL_W - 4));
            dragging.y = clamp(dragging.y + (int) Math.round(offsetY), TOP, Math.max(TOP, height - FOOTER_H - HEADER_H));
            return true;
        }
        return super.mouseDragged(click, offsetX, offsetY);
    }

    @Override
    public boolean mouseReleased(Click click) {
        dragging = null;
        return super.mouseReleased(click);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        if (verticalAmount == 0) return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
        for (Category category : ClientModules.visibleCategories()) {
            PanelState panel = STATE.get(category);
            if (panel == null || !panel.open) continue;
            List<Module> modules = ClientModules.inCategory(category);
            int bottom = panel.y + HEADER_H + Math.min(modules.size(), visibleRows) * ROW_H + 2;
            if (inside(mouseX, mouseY, panel.x, panel.y, panel.x + PANEL_W, bottom)) {
                panel.scroll = clamp(panel.scroll - (int) Math.signum(verticalAmount) * 3,
                        0, Math.max(0, modules.size() - visibleRows));
                return true;
            }
        }
        return super.mouseScrolled(mouseX, mouseY, horizontalAmount, verticalAmount);
    }

    @Override
    public void removed() {
        dragging = null;
        ConfigManager.save();
        super.removed();
    }

    @Override
    public boolean shouldPause() { return false; }

    private record ToolButton(String label, Runnable action, boolean swatch) {}

    private List<ToolButton> toolButtons() {
        return List.of(
                new ToolButton("HUD color: " + Theme.name(), () -> {
                    Theme.next();
                    ConfigManager.save();
                }, true),
                new ToolButton("Reset layout", this::resetLayout, false),
                new ToolButton("All off", this::allOff, false));
    }

    private int buttonWidth(ToolButton btn) {
        return textRenderer.getWidth(btn.label()) + (btn.swatch() ? 34 : 18);
    }

    private void resetLayout() {
        STATE.clear();
        dragging = null;
        init();
        ConfigManager.save();
    }

    private void allOff() {
        for (Module module : ClientModules.ALL) module.setEnabled(false);
        ConfigManager.save();
    }

    private void clampScroll(PanelState panel, Category category) {
        panel.scroll = clamp(panel.scroll, 0,
                Math.max(0, ClientModules.inCategory(category).size() - visibleRows));
    }

    private String trimToWidth(String text, int maxWidth) {
        if (textRenderer.getWidth(text) <= maxWidth) return text;
        String value = text;
        while (!value.isEmpty() && textRenderer.getWidth(value + "…") > maxWidth) {
            value = value.substring(0, value.length() - 1);
        }
        return value + "…";
    }

    private static boolean inside(double mx, double my, int left, int top, int right, int bottom) {
        return mx >= left && mx <= right && my >= top && my <= bottom;
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

}
