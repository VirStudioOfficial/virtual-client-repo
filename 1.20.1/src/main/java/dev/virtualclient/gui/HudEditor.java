package dev.virtualclient.gui;

import dev.virtualclient.module.Module;
import dev.virtualclient.module.ModuleManager;
import dev.virtualclient.module.Modules;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Drag the HUD elements around. The real HUD is drawn behind this screen, we only add outlines. */
public class HudEditor extends Screen {
    private Modules.Hud drag;
    private double offX, offY;

    // The OS cursor is drawn by the hardware with no delay, but everything we draw reaches the screen a few
    // frames later. So we hide it and draw our own cursor in the same frame as the HUD: they can't drift apart.
    private static final String[] CURSOR = {
            "#.........", "##........", "#@#.......", "#@@#......", "#@@@#.....", "#@@@@#....", "#@@@@@#...",
            "#@@@@@@#..", "#@@@@@@@#.", "#@@@@@####", "#@@#@@#...", "#@#.#@@#..", "##..#@@#..", "#....#@@#.", ".....#@@#.", "......##.."};

    public HudEditor() { super(Text.literal("Edit HUD")); }

    @Override
    protected void init() {
        GLFW.glfwSetInputMode(client.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_HIDDEN);
    }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() {
        GLFW.glfwSetInputMode(client.getWindow().getHandle(), GLFW.GLFW_CURSOR, GLFW.GLFW_CURSOR_NORMAL);
        ModuleManager.save();
    }

    /** Bounds of a HUD element; a small placeholder when it currently draws nothing. */
    private static int[] box(Modules.Hud h) {
        if (h.bw > 0) return new int[]{h.bx, h.by, h.bw, h.bh};
        return new int[]{h.px(70), h.py(14), 70, 14};
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        // Without batching every fill() is its own draw call, and the rounded shapes use thousands of them.
        c.draw(() -> paint(c, mx, my, delta));
    }

    private void paint(DrawContext c, int mx, int my, float delta) {
        TextRenderer tr = textRenderer;
        c.fill(0, 0, width, height, 0x40000000);
        if (drag != null) {
            c.fill(width / 2, 0, width / 2 + 1, height, 0x30FFFFFF);
            c.fill(0, height / 2, width, height / 2 + 1, 0x30FFFFFF);
        }
        // draw the HUD right here, with the current positions, then outline what was drawn
        for (Module m : ModuleManager.ALL) {
            if (m instanceof Modules.Hud h && h.enabled) { h.bw = 0; h.onHud(c, delta); }
        }
        for (Module m : ModuleManager.ALL) {
            if (!(m instanceof Modules.Hud h) || !h.enabled) continue;
            int[] b = box(h);
            boolean on = h == drag, hover = mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3];
            int col = on ? Draw.accentHi() : hover ? Draw.accent() : 0x80FFFFFF;
            if (on || hover) c.fill(b[0], b[1], b[0] + b[2], b[1] + b[3], Draw.alpha(Draw.accent(), on ? 0x30 : 0x1C));
            for (int k = 0; k < 4; k++) {   // corner handles
                int hx = b[0] + (k % 2) * b[2], hy = b[1] + (k / 2) * b[3];
                c.fill(hx - 2, hy - 2, hx + 2, hy + 2, col);
            }
            c.fill(b[0] - 1, b[1] - 1, b[0] + b[2] + 1, b[1], col);
            c.fill(b[0] - 1, b[1] + b[3], b[0] + b[2] + 1, b[1] + b[3] + 1, col);
            c.fill(b[0] - 1, b[1], b[0], b[1] + b[3], col);
            c.fill(b[0] + b[2], b[1], b[0] + b[2] + 1, b[1] + b[3], col);
            if (hover || on) {
                int ty = b[1] > 12 ? b[1] - 11 : b[1] + b[3] + 3;
                int tw = Draw.width(tr, h.name);
                Draw.round(c, b[0] - 1, ty - 3, tw + 10, 14, 4, Draw.alpha(0x0D1014, 0xE0));
                Draw.text(c, tr, h.name, b[0] + 4, ty, 0xFFFFFFFF);
            }
        }
        String hint = "Drag HUD elements to move them  -  Esc to finish";
        int hx = (width - Draw.width(tr, hint)) / 2;
        Draw.panel(c, hx - 18, 8, Draw.width(tr, hint) + 36, 20, 8, Draw.BASE2, Draw.LINE);
        Draw.round(c, hx - 8, 15, 6, 6, 3, Draw.accent());
        Draw.text(c, tr, hint, hx + 2, 14, Draw.TEXT);

        for (int r = 0; r < CURSOR.length; r++)
            for (int i = 0; i < CURSOR[r].length(); i++) {
                char ch = CURSOR[r].charAt(i);
                if (ch == '.') continue;
                c.fill(mx + i, my + r, mx + i + 1, my + r + 1, ch == '#' ? 0xFF000000 : 0xFFFFFFFF);
            }
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0) {
            for (int i = ModuleManager.ALL.size() - 1; i >= 0; i--) {
                if (!(ModuleManager.ALL.get(i) instanceof Modules.Hud h) || !h.enabled) continue;
                int[] b = box(h);
                if (mx >= b[0] && mx < b[0] + b[2] && my >= b[1] && my < b[1] + b[3]) {
                    drag = h; offX = mx - b[0]; offY = my - b[1];
                    return true;
                }
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (drag == null) return super.mouseDragged(mx, my, button, dx, dy);
        int[] b = box(drag);
        double nx = mx - offX, ny = my - offY;
        double freeX = width - b[2], freeY = height - b[3];
        if (freeX > 0) {
            if (Math.abs(nx + b[2] / 2.0 - width / 2.0) < 4) nx = (width - b[2]) / 2.0;
            drag.x.setExact(nx / freeX * 100);
        }
        if (freeY > 0) {
            if (Math.abs(ny + b[3] / 2.0 - height / 2.0) < 4) ny = (height - b[3]) / 2.0;
            drag.y.setExact(ny / freeY * 100);
        }
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (drag != null) { drag = null; ModuleManager.save(); }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
