package dev.virtualclient.gui;

import dev.virtualclient.module.Module;
import net.minecraft.client.gui.DrawContext;

/** Tiny pixel icons drawn in code, so no textures are needed. */
final class Icons {
    private Icons() {}

    private static final String[] HUD = {"#########", "#.......#", "#.###...#", "#.......#", "#.##....#", "#.......#", "#########", "...###...", "..#####.."};
    private static final String[] EYE = {".........", "..#####..", ".#.....#.", "#..###..#", "#..###..#", "#..###..#", ".#.....#.", "..#####..", "........."};
    private static final String[] RUN = {".....##..", ".....##..", "...###...", "..#.##...", "....#.##.", "...##....", "..#..#...", ".#...#...", "#....##.."};
    private static final String[] GEAR = {"...###...", ".#.###.#.", "..#####..", "###...###", "###...###", "###...###", "..#####..", ".#.###.#.", "...###..."};
    private static final String[] STAR = {"...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#."};

    /** 20x20 category icon at x,y. bg is the color behind it (needed for the outlined shapes). */
    static void draw(DrawContext c, Module m, int x, int y, int color, int bg) {
        switch (m.category) {
            case HUD -> {
                Draw.ring(c, x + 1, y + 3, 18, 14, 4, 1.5f, color, bg);
                Draw.round(c, x + 5, y + 7, 7, 2, 1, color);
                Draw.round(c, x + 5, y + 11, 10, 2, 1, color);
            }
            case RENDER -> {
                Draw.ring(c, x, y + 4, 20, 12, 6, 1.5f, color, bg);
                Draw.round(c, x + 7, y + 7, 6, 6, 3, color);
            }
            case MOVEMENT -> {
                Draw.round(c, x + 2, y + 4, 13, 3, 1, color);
                Draw.round(c, x + 6, y + 9, 12, 3, 1, color);
                Draw.round(c, x + 2, y + 14, 9, 3, 1, color);
            }
            case PERFORMANCE -> {
                Draw.round(c, x + 3, y + 12, 3, 6, 1, color);
                Draw.round(c, x + 9, y + 7, 3, 11, 1, color);
                Draw.round(c, x + 15, y + 2, 3, 16, 1, color);
            }
            case CLIENT -> {
                Draw.ring(c, x + 3, y + 3, 14, 14, 7, 1.5f, color, bg);
                Draw.round(c, x + 7, y + 7, 6, 6, 3, color);
                Draw.round(c, x + 9, y, 2, 3, 1, color);
                Draw.round(c, x + 9, y + 17, 2, 3, 1, color);
                Draw.round(c, x, y + 9, 3, 2, 1, color);
                Draw.round(c, x + 17, y + 9, 3, 2, 1, color);
            }
        }
    }

    /** 0 = mods, 1 = appearance, 2 = edit hud. Roughly 12x12. */
    static void nav(DrawContext c, int which, int x, int y, int color) {
        switch (which) {
            case 0 -> {
                Draw.round(c, x, y, 5, 5, 2, color);
                Draw.round(c, x + 7, y, 5, 5, 2, color);
                Draw.round(c, x, y + 7, 5, 5, 2, color);
                Draw.round(c, x + 7, y + 7, 5, 5, 2, color);
            }
            case 1 -> {
                Draw.round(c, x, y + 2, 12, 2, 1, color);
                Draw.round(c, x + 7, y, 5, 6, 2, color);
                Draw.round(c, x, y + 8, 12, 2, 1, color);
                Draw.round(c, x, y + 6, 5, 6, 2, color);
            }
            default -> {
                Draw.round(c, x + 5, y, 2, 12, 1, color);
                Draw.round(c, x, y + 5, 12, 2, 1, color);
                Draw.round(c, x + 3, y + 3, 6, 6, 3, color);
            }
        }
    }

    private static final String[] RESET = {"..###..", ".#...#.", "#....##", "#...#.#", "#.....#", ".#...#.", "..###.."};
    static void reset(DrawContext c, int x, int y, int color) { paint(c, RESET, x, y, 1, color); }

    static void star(DrawContext c, int x, int y, int color) { paint(c, STAR, x, y, 1, color); }

    private static void paint(DrawContext c, String[] rows, int x, int y, int size, int color) {
        for (int r = 0; r < rows.length; r++)
            for (int i = 0; i < rows[r].length(); i++)
                if (rows[r].charAt(i) == '#') c.fill(x + i * size, y + r * size, x + (i + 1) * size, y + (r + 1) * size, color);
    }
}
