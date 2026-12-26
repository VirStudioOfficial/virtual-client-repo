package dev.virtualclient.gui;

import dev.virtualclient.module.Module;
import dev.virtualclient.module.ModuleManager;
import dev.virtualclient.module.Setting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

/** Paint a crosshair with the mouse: left button draws, right button erases. */
public class CrosshairEditor extends Screen {
    private static final int N = Setting.Drawing.SIZE, CELL = 12, GRID = N * CELL, BW = 58;

    private final Screen parent;
    private final Module module;
    private final Setting.Drawing drawing;
    private boolean mirror = true;
    private int lastX, lastY, painting = -1;

    CrosshairEditor(Screen parent, Module module, Setting.Drawing drawing) {
        super(Text.literal("Crosshair panel"));
        this.parent = parent;
        this.module = module;
        this.drawing = drawing;
    }

    private int left() { return (width - GRID) / 2; }
    private int top() { return (height - GRID) / 2 - 8; }
    private int buttonX(int i) { return left() + i * (BW + 3); }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        // Without batching every fill() is its own draw call, and the rounded shapes use thousands of them.
        c.draw(() -> paint(c, mx, my, delta));
    }

    private void paint(DrawContext c, int mx, int my, float delta) {
        int l = left(), t = top();
        c.fill(0, 0, width, height, 0xA0000000);
        Draw.panel(c, l - 10, t - 24, GRID + 20, GRID + 58, 8, Draw.BASE2, Draw.LINE);
        Draw.text(c, textRenderer, "Left: draw  -  Right: erase", l, t - 16, Draw.TEXT);
        for (int y = 0; y < N; y++)
            for (int x = 0; x < N; x++) {
                int px = l + x * CELL, py = t + y * CELL;
                int bg = x == N / 2 || y == N / 2 ? 0xFF303844 : 0xFF1C222A;
                c.fill(px, py, px + CELL - 1, py + CELL - 1, drawing.get(x, y) ? Draw.accent() : bg);
            }
        String[] labels = {mirror ? "Mirror: On" : "Mirror: Off", "Clear", "Done"};
        for (int i = 0; i < 3; i++) {
            int bx = buttonX(i), by = t + GRID + 8;
            boolean hover = mx >= bx && mx < bx + BW && my >= by && my < by + 18;
            Draw.panel(c, bx, by, BW, 18, 5, Draw.CARD, hover ? Draw.accent() : Draw.LINE);
            Draw.text(c, textRenderer, labels[i], bx + (BW - Draw.width(textRenderer, labels[i])) / 2, by + 5, Draw.TEXT);
        }
    }

    private int cellX(double mx) { return (int) Math.floor((mx - left()) / CELL); }
    private int cellY(double my) { return (int) Math.floor((my - top()) / CELL); }

    private void dot(int x, int y) {
        boolean on = painting == 0;
        drawing.set(x, y, on);
        if (!mirror) return;
        drawing.set(N - 1 - x, y, on);
        drawing.set(x, N - 1 - y, on);
        drawing.set(N - 1 - x, N - 1 - y, on);
    }

    /** Fills every cell between two points, so fast mouse moves leave no holes. */
    private void stroke(int x, int y) {
        int steps = Math.max(1, Math.max(Math.abs(x - lastX), Math.abs(y - lastY)));
        for (int i = 0; i <= steps; i++) {
            int sx = lastX + Math.round((x - lastX) * i / (float) steps);
            int sy = lastY + Math.round((y - lastY) * i / (float) steps);
            if (sx >= 0 && sy >= 0 && sx < N && sy < N) dot(sx, sy);
        }
        lastX = x;
        lastY = y;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button > 1) return false;
        int x = cellX(mx), y = cellY(my);
        if (x >= 0 && y >= 0 && x < N && y < N) {
            painting = button;
            lastX = x;
            lastY = y;
            stroke(x, y);
            useCustom();
            return true;
        }
        int by = top() + GRID + 8;
        if (button == 0 && my >= by && my < by + 18) {
            for (int i = 0; i < 3; i++) {
                if (mx < buttonX(i) || mx >= buttonX(i) + BW) continue;
                if (i == 0) mirror = !mirror;
                else if (i == 1) drawing.reset();
                else close();
                return true;
            }
        }
        return false;
    }

    /** Painting switches the style to Custom and turns the crosshair on. */
    private void useCustom() {
        for (Setting<?> s : module.settings)
            if (s instanceof Setting.Mode mode && s.name.equals("Style")) mode.value = "Custom";
        module.setEnabled(true);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (painting < 0) return false;
        stroke(cellX(mx), cellY(my));
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        painting = -1;
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (key == GLFW.GLFW_KEY_ESCAPE) { close(); return true; }
        return super.keyPressed(key, scan, mods);
    }

    @Override
    public void close() {
        ModuleManager.save();
        client.setScreen(parent);
    }
}
