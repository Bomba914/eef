package com.easyfind;

import net.minecraft.client.gui.DrawContext;

final class Theme {
    static final int HEADER = 0xFF11131A;
    static final int PANEL = 0xF0181B24;
    static final int BORDER = 0xFF2C3140;
    static final int ACCENT = 0xFF5BC0BE;
    static final int TEXT = 0xFFE6E9F0;
    static final int MUTED = 0xFF8A91A5;
    static final int OK = 0xFF7BD88F;
    static final int ERR = 0xFFFF6B6B;

    static void panel(DrawContext c, int x1, int y1, int x2, int y2) {
        c.fill(x1, y1, x2, y2, BORDER);
        c.fill(x1 + 1, y1 + 1, x2 - 1, y2 - 1, PANEL);
    }

    static void outline(DrawContext c, int x1, int y1, int x2, int y2, int color) {
        c.fill(x1, y1, x2, y1 + 1, color);
        c.fill(x1, y2 - 1, x2, y2, color);
        c.fill(x1, y1, x1 + 1, y2, color);
        c.fill(x2 - 1, y1, x2, y2, color);
    }

    private Theme() {
    }
}
