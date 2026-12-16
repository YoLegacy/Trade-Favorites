package com.example.tradefavorites.compat;

import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

/**
 * All drawing goes through here. DrawContext changed a lot in 1.21.x (1.21.6 reworked the GUI
 * renderer); only the primitives fill() and drawText() are used, which survived every change.
 * Colours are always full ARGB (0xFF......): since 1.21.6 an alpha of 0 means "invisible".
 */
public final class RenderCompat {

    private RenderCompat() {
    }

    public static void fill(DrawContext ctx, int x1, int y1, int x2, int y2, int argb) {
        ctx.fill(x1, y1, x2, y2, argb);
    }

    /** 1px inner border of the rectangle (x, y, w, h). */
    public static void border(DrawContext ctx, int x, int y, int w, int h, int argb) {
        ctx.fill(x, y, x + w, y + 1, argb);
        ctx.fill(x, y + h - 1, x + w, y + h, argb);
        ctx.fill(x, y + 1, x + 1, y + h - 1, argb);
        ctx.fill(x + w - 1, y + 1, x + w, y + h - 1, argb);
    }

    public static void text(DrawContext ctx, TextRenderer tr, String s, int x, int y, int argb, boolean shadow) {
        ctx.drawText(tr, Text.literal(s), x, y, argb, shadow);
    }

    public static void centered(DrawContext ctx, TextRenderer tr, String s, int centerX, int y, int argb, boolean shadow) {
        ctx.drawText(tr, Text.literal(s), centerX - tr.getWidth(s) / 2, y, argb, shadow);
    }
}
