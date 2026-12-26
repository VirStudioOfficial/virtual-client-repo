package dev.virtualclient.gui;

import dev.virtualclient.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

/** Small drawing helpers and the launcher's deepslate palette. */
public final class Draw {
    private Draw() {}

    public static final int BASE = 0xFF0D1014, BASE2 = 0xFF12161B, CARD = 0xFF171C22, OFF = 0xFF2A313A;
    public static final int LINE = 0x24FFFFFF, LINE_FAINT = 0x14FFFFFF;
    public static final int TEXT = 0xFFEEF1F5, MUTED = 0xFF8791A0;

    public static int accent() {
        float hue = (float) (Modules.THEME.hue.value / 360.0);
        if (Modules.THEME.rainbow.value) hue = (System.currentTimeMillis() % 8000L) / 8000f;
        return 0xFF000000 | MathHelper.hsvToRgb(hue, (float) (Modules.THEME.sat.value / 100.0), 1f);
    }
    public static int accentHi() { return mix(accent(), 0xFFFFFFFF, 0.22f); }

    public static int alpha(int rgb, int a) { return (rgb & 0xFFFFFF) | (a << 24); }

    public static int mix(int a, int b, float t) {
        int r = 0;
        for (int s = 0; s <= 24; s += 8) {
            int ca = (a >> s) & 0xFF, cb = (b >> s) & 0xFF;
            r |= ((int) (ca + (cb - ca) * t) & 0xFF) << s;
        }
        return r;
    }

    private static int scale() { return Math.max(1, (int) Math.round(MinecraftClient.getInstance().getWindow().getScaleFactor())); }

    /** Rounded rectangle in real screen pixels, with anti-aliased corners. */
    private static void roundPx(DrawContext c, int x, int y, int w, int h, int r, int color) {
        r = Math.max(0, Math.min(r, Math.min(w, h) / 2));
        if (w <= 0 || h <= 0) return;
        if (r == 0) { c.fill(x, y, x + w, y + h, color); return; }
        int a = color >>> 24;
        c.fill(x, y + r, x + w, y + h - r, color);
        for (int i = 0; i < r; i++) {
            double dy = r - i - 0.5;
            double inset = r - Math.sqrt((double) r * r - dy * dy);
            int full = (int) Math.ceil(inset);
            double cov = full - inset;
            int yt = y + i, yb = y + h - 1 - i;
            c.fill(x + full, yt, x + w - full, yt + 1, color);
            c.fill(x + full, yb, x + w - full, yb + 1, color);
            if (full > 0 && cov > 0.03) {
                int aa = (color & 0xFFFFFF) | ((int) (a * cov) << 24);
                c.fill(x + full - 1, yt, x + full, yt + 1, aa);
                c.fill(x + w - full, yt, x + w - full + 1, yt + 1, aa);
                c.fill(x + full - 1, yb, x + full, yb + 1, aa);
                c.fill(x + w - full, yb, x + w - full + 1, yb + 1, aa);
            }
        }
    }

    public static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        int s = scale();
        var ms = c.getMatrices();
        ms.push();
        ms.scale(1f / s, 1f / s, 1f);
        roundPx(c, x * s, y * s, w * s, h * s, r * s, color);
        ms.pop();
    }

    public static void outline(DrawContext c, int x, int y, int w, int h, int color) {
        c.fill(x, y, x + w, y + 1, color);
        c.fill(x, y + h - 1, x + w, y + h, color);
        c.fill(x, y + 1, x + 1, y + h - 1, color);
        c.fill(x + w - 1, y + 1, x + w, y + h - 1, color);
    }

    /** Fill with a 1 pixel border (one real pixel, so it stays thin at any GUI scale). */
    public static void panel(DrawContext c, int x, int y, int w, int h, int r, int fill, int border) {
        int s = scale();
        var ms = c.getMatrices();
        ms.push();
        ms.scale(1f / s, 1f / s, 1f);
        roundPx(c, x * s, y * s, w * s, h * s, r * s, border);
        roundPx(c, x * s + 1, y * s + 1, w * s - 2, h * s - 2, Math.max(0, r * s - 1), fill);
        ms.pop();
    }

    /** An outlined rounded rectangle; the inside is painted with bg. thick is in GUI pixels. */
    public static void ring(DrawContext c, int x, int y, int w, int h, int r, float thick, int color, int bg) {
        int s = scale(), t = Math.max(2, Math.round(thick * s));
        var ms = c.getMatrices();
        ms.push();
        ms.scale(1f / s, 1f / s, 1f);
        roundPx(c, x * s, y * s, w * s, h * s, r * s, color);
        roundPx(c, x * s + t, y * s + t, w * s - 2 * t, h * s - 2 * t, Math.max(0, r * s - t), bg);
        ms.pop();
    }

    // ------------------------------------------------------------------ fonts
    // one font per GUI scale (1-4), rasterised at exactly that scale so the glyphs stay crisp
    private static final Identifier[] UIS = new Identifier[4], BOLDS = new Identifier[4];
    static {
        for (int i = 0; i < 4; i++) {
            UIS[i] = new Identifier("virtualclient", "ui" + (i + 1));
            BOLDS[i] = new Identifier("virtualclient", "bold" + (i + 1));
        }
    }

    public static Text ui(String s) { return Text.literal(s).setStyle(Style.EMPTY.withFont(UIS[Math.min(4, scale()) - 1])); }
    private static Text bt(String s) { return Text.literal(s).setStyle(Style.EMPTY.withFont(BOLDS[Math.min(4, scale()) - 1])); }

    public static int text(DrawContext c, TextRenderer tr, String s, int x, int y, int color) { return c.drawText(tr, ui(s), x, y, color, false); }
    public static int bold(DrawContext c, TextRenderer tr, String s, int x, int y, int color) { return c.drawText(tr, bt(s), x, y, color, false); }
    public static int width(TextRenderer tr, String s) { return tr.getWidth(ui(s)); }
    public static int boldWidth(TextRenderer tr, String s) { return tr.getWidth(bt(s)); }

    public static String trim(TextRenderer tr, String s, int w) {
        if (width(tr, s) <= w) return s;
        int n = s.length();
        while (n > 0 && width(tr, s.substring(0, n) + "...") > w) n--;
        return n == 0 ? "" : s.substring(0, n) + "...";
    }
}
