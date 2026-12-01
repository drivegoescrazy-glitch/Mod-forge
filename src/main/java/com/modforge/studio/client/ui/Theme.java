package com.modforge.studio.client.ui;

import net.minecraft.client.gui.GuiGraphics;

/** Dark developer-tool palette shared by the studio screens. */
public final class Theme {
    public static final int BG = 0xFF0E1117;
    public static final int PANEL = 0xFF171B24;
    public static final int PANEL_HI = 0xFF202633;
    public static final int PANEL_DEEP = 0xFF11151D;
    public static final int BORDER = 0xFF2A3140;
    public static final int ACCENT = 0xFF4C8DFF;
    public static final int ACCENT_DIM = 0xFF25406E;
    public static final int TEXT = 0xFFE6EAF2;
    public static final int MUTED = 0xFF8A93A6;
    public static final int SUCCESS = 0xFF4CD07D;
    public static final int WARN = 0xFFE8B84B;
    public static final int DANGER = 0xFFE05252;

    private Theme() {
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL);
        border(g, x, y, w, h, BORDER);
    }

    public static void border(GuiGraphics g, int x, int y, int w, int h, int color) {
        g.fill(x, y, x + w, y + 1, color);
        g.fill(x, y + h - 1, x + w, y + h, color);
        g.fill(x, y, x + 1, y + h, color);
        g.fill(x + w - 1, y, x + w, y + h, color);
    }

    public static void inset(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, PANEL_DEEP);
        border(g, x, y, w, h, BORDER);
    }

    public static int rgba(int r, int g, int b, int a) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
