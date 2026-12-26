package dev.virtualclient.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.KeyBinding;
import dev.virtualclient.VirtualClient;
import dev.virtualclient.module.Module;
import dev.virtualclient.module.ModuleManager;
import dev.virtualclient.module.Modules;
import dev.virtualclient.module.Setting;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleConsumer;

/** Right Shift menu: sidebar, tabs, search and a card grid. Right click a card for its settings. */
public class ClickGui extends Screen {
    private interface Click { void on(double mx, int button); }
    private record Hit(int x, int y, int w, int h, boolean clip, Click click, DoubleConsumer drag) {
        boolean in(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private static final int SIDE = 110, CARD_H = 70, GAP = 8, SET = 26;
    private static final String[] TABS = {"All", "Favorites", "HUD", "Render", "Movement", "Client", "Performance"};

    private final List<Hit> hits = new ArrayList<>();
    private String tab = "All", query = "", filter = "", stab = "General";
    private boolean filterFocus;
    private Module selected, listening;
    private float scroll, maxScroll;
    private Hit dragging;
    private int cx, cy, cw, ch;

    // small animation state: values ease towards their target every frame
    private final java.util.HashMap<String, Float> anim = new java.util.HashMap<>();
    private final long openedAt = System.currentTimeMillis();
    private long lastNs = System.nanoTime();
    private float dt;
    private int hmx, hmy;

    private float ease(String key, float target) {
        float v = anim.getOrDefault(key, target);
        v += (target - v) * Math.min(1f, dt * 16f);
        if (Math.abs(target - v) < 0.003f) v = target;
        anim.put(key, v);
        return v;
    }

    private static void toggle(DrawContext c, int right, int m, float t) {
        Draw.round(c, right - 24, m - 6, 24, 12, 6, Draw.mix(Draw.OFF, Draw.accent(), t));
        Draw.round(c, right - 22 + (int) (12 * t), m - 4, 8, 8, 4, 0xFFFFFFFF);
    }

    /** Draws a tab label (pill when selected, soft highlight on hover) and returns its width. */
    private int tabBtn(DrawContext c, TextRenderer tr, String t, int tx, int wy, boolean sel, int mx, int my) {
        int tw = Draw.width(tr, t) + 14;
        boolean hov = mx >= tx && mx < tx + tw && my >= wy + 32 && my < wy + 54;
        float h = ease("t:" + t + selected, hov ? 1 : 0);
        if (sel) Draw.round(c, tx + 1, wy + 33, tw - 2, 18, 6, Draw.alpha(Draw.accent(), 0x30));
        else if (h > 0) Draw.round(c, tx + 1, wy + 33, tw - 2, 18, 6, Draw.alpha(0xFFFFFF, (int) (0x12 * h)));
        Draw.text(c, tr, t, tx + 7, wy + 38, sel ? Draw.TEXT : Draw.mix(Draw.MUTED, Draw.TEXT, h));
        if (sel) c.fill(tx + 6, wy + 51, tx + tw - 6, wy + 53, Draw.accent());
        return tw;
    }

    public ClickGui() { super(Text.literal("Virtual Client")); }

    @Override public boolean shouldPause() { return false; }
    @Override public void removed() { ModuleManager.save(); }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        // Without batching every fill() is its own draw call, and the rounded shapes use thousands of them.
        c.draw(() -> paint(c, mx, my, delta));
    }

    private void paint(DrawContext c, int mx, int my, float delta) {
        TextRenderer tr = textRenderer;
        hits.clear();
        long now = System.nanoTime();
        dt = Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        hmx = mx; hmy = my;

        float op = Math.min(1f, (System.currentTimeMillis() - openedAt) / 170f);
        float eo = 1f - (1f - op) * (1f - op) * (1f - op);
        c.fill(0, 0, width, height, Draw.alpha(0x05070A, (int) (Modules.THEME.dim.value * 2.55 * eo)));

        int ww = Math.min(Modules.THEME.menuW.value.intValue(), width - 20), wh = Math.min(Modules.THEME.menuH.value.intValue(), height - 20);
        int wx = (width - ww) / 2, wy = (height - wh) / 2;
        int r = (int) Math.round(Modules.THEME.radius.value) + 2;

        boolean pop = op < 1f;
        if (pop) {
            float sc = 0.95f + 0.05f * eo;
            var ms = c.getMatrices();
            ms.push();
            ms.translate(width / 2f, height / 2f, 0f);
            ms.scale(sc, sc, 1f);
            ms.translate(-width / 2f, -height / 2f, 0f);
        }

        // soft shadow, window, glow along the top edge
        for (int i = 1; i <= 7; i++) Draw.round(c, wx - i, wy - i + 3, ww + 2 * i, wh + 2 * i, r + i, Draw.alpha(0x000000, 26 - i * 3));
        Draw.panel(c, wx, wy, ww, wh, r, Draw.BASE2, Draw.LINE);
        c.fillGradient(wx + SIDE + 2, wy + 2, wx + ww - r, wy + 56, Draw.alpha(Draw.accent(), 0x1C), Draw.alpha(Draw.accent(), 0));
        c.fill(wx + r + 6, wy + 1, wx + ww - r - 6, wy + 2, Draw.alpha(Draw.accentHi(), 0xA0));
        sidebar(c, tr, wx, wy, wh, mx, my);

        int left = wx + SIDE + 12, right = wx + ww - 12;
        if (selected == null) {
            // search box: just start typing
            int sw = Math.min(170, right - left - 50), sx = right - sw;
            Draw.panel(c, sx, wy + 10, sw, 18, 6, Draw.BASE, query.isEmpty() ? Draw.LINE : Draw.accent());
            Draw.text(c, tr, query.isEmpty() ? "Type to search" : Draw.trim(tr, query + "_", sw - 12),
                    sx + 7, wy + 15, query.isEmpty() ? Draw.MUTED : Draw.TEXT);
            Draw.bold(c, tr, "Mods", left, wy + 15, Draw.TEXT);
            Draw.text(c, tr, visible().size() + " available", left + Draw.boldWidth(tr, "Mods") + 8, wy + 15, Draw.MUTED);

            int tx = left;
            for (String t : TABS) {
                int tw = tabBtn(c, tr, t, tx, wy, t.equals(tab), mx, my);
                hits.add(new Hit(tx, wy + 32, tw, 22, false, (x, b) -> { tab = t; scroll = 0; }, null));
                tx += tw + 2;
            }
            c.fill(left, wy + 53, right, wy + 54, Draw.LINE_FAINT);
        } else {
            boolean bh = mx >= left && mx < left + 44 && my >= wy + 10 && my < wy + 28;
            float bt = ease("back", bh ? 1 : 0);
            Draw.panel(c, left, wy + 10, 44, 18, 6, Draw.mix(Draw.CARD, 0xFF222A34, bt), Draw.mix(Draw.LINE, Draw.accentHi(), bt));
            Draw.text(c, tr, "< Back", left + 7, wy + 15, Draw.TEXT);
            hits.add(new Hit(left, wy + 10, 44, 18, false, (x, b) -> back(), null));
            Draw.bold(c, tr, selected.name, left + 54, wy + 15, Draw.TEXT);

            int fw = Math.max(80, Math.min(170, right - left - 230)), fx = right - fw;
            Draw.panel(c, fx, wy + 10, fw, 18, 6, Draw.BASE, filterFocus ? Draw.accent() : Draw.LINE);
            Draw.text(c, tr, filter.isEmpty() ? "Filter this mod" : Draw.trim(tr, filter + (filterFocus ? "_" : ""), fw - 12),
                    fx + 7, wy + 15, filter.isEmpty() ? Draw.MUTED : Draw.TEXT);
            hits.add(new Hit(fx, wy + 10, fw, 18, false, (x, b) -> { filterFocus = true; listening = null; }, null));

            int dx = left + 62 + Draw.boldWidth(tr, selected.name);
            Draw.text(c, tr, Draw.trim(tr, selected.description, Math.max(0, fx - dx - 8)), dx, wy + 15, Draw.MUTED);

            int tx = left;
            for (String t : tabsOf(selected)) {
                int tw = tabBtn(c, tr, t, tx, wy, t.equals(stab) && filter.isEmpty(), mx, my);
                hits.add(new Hit(tx, wy + 32, tw, 22, false, (x, b) -> { stab = t; filter = ""; scroll = 0; }, null));
                tx += tw + 2;
            }
            c.fill(left, wy + 53, right, wy + 54, Draw.LINE_FAINT);
        }

        cx = left; cy = wy + 62; cw = right - left; ch = wh - 72;
        scroll = Math.max(0, Math.min(maxScroll, scroll));
        c.enableScissor(cx, cy, cx + cw, cy + ch);
        int total = selected == null ? grid(c, tr, mx, my) : page(c, tr, mx, my);
        c.disableScissor();
        maxScroll = Math.max(0, total - ch);
        if (maxScroll > 0) {
            // fade the content out where it is cut off, and draw a slim scrollbar
            if (scroll > 1) c.fillGradient(cx, cy, cx + cw, cy + 10, Draw.BASE2, Draw.alpha(Draw.BASE2, 0));
            if (scroll < maxScroll - 1) c.fillGradient(cx, cy + ch - 10, cx + cw, cy + ch, Draw.alpha(Draw.BASE2, 0), Draw.BASE2);
            int bar = Math.max(20, (int) (ch * ch / (ch + maxScroll)));
            Draw.round(c, right + 4, cy, 3, ch, 1, 0x10FFFFFF);
            Draw.round(c, right + 4, cy + (int) ((ch - bar) * (scroll / maxScroll)), 3, bar, 1, Draw.alpha(Draw.accentHi(), 0xB0));
        }
        if (pop) c.getMatrices().pop();
    }

    private void sidebar(DrawContext c, TextRenderer tr, int wx, int wy, int wh, int mx, int my) {
        Draw.round(c, wx + 1, wy + 1, SIDE, wh - 2, 6, Draw.BASE);
        c.fill(wx + SIDE + 1, wy + 10, wx + SIDE + 2, wy + wh - 10, Draw.LINE_FAINT);

        // logo
        Draw.round(c, wx + 12, wy + 13, 4, 19, 2, Draw.accent());
        Draw.bold(c, tr, "VIRTUAL", wx + 22, wy + 14, Draw.accentHi());
        Draw.bold(c, tr, "CLIENT", wx + 22, wy + 25, Draw.TEXT);

        Draw.text(c, tr, "MENU", wx + 14, wy + 42, Draw.MUTED);
        navButton(c, tr, 0, "Mods", wx + 8, wy + 54, selected != Modules.THEME, mx, my, () -> { selected = null; listening = null; scroll = 0; });
        navButton(c, tr, 1, "Appearance", wx + 8, wy + 78, selected == Modules.THEME, mx, my, () -> open(Modules.THEME));
        navButton(c, tr, 2, "Edit HUD", wx + 8, wy + 102, false, mx, my, () -> { ModuleManager.save(); client.setScreen(new HudEditor()); });

        var mc = client;
        int y = wy + wh - 34;
        Draw.panel(c, wx + 8, y - 2, SIDE - 16, 28, 6, Draw.CARD, Draw.LINE_FAINT);
        var skin = mc.getSkinProvider().getSkinTextures(mc.getGameProfile());
        if (dev.virtualclient.skin.SkinModule.INSTANCE.enabled)
            skin = dev.virtualclient.skin.SkinService.apply(mc.getSession().getUsername(), skin);
        c.draw(); // flush the panel first so it cannot end up on top of the head
        com.mojang.blaze3d.systems.RenderSystem.enableBlend();
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
        c.drawTexture(skin.texture(), wx + 13, y + 2, 20, 20, 8f, 8f, 8, 8, 64, 64);   // face
        c.drawTexture(skin.texture(), wx + 13, y + 2, 20, 20, 40f, 8f, 8, 8, 64, 64);  // hat layer
        com.mojang.blaze3d.systems.RenderSystem.disableBlend();
        Draw.text(c, tr, Draw.trim(tr, mc.getSession().getUsername(), SIDE - 52), wx + 39, y + 8, Draw.TEXT);
    }

    private void navButton(DrawContext c, TextRenderer tr, int icon, String label, int x, int y, boolean sel, int mx, int my, Runnable run) {
        Hit h = new Hit(x, y, SIDE - 16, 20, false, (a, b) -> run.run(), null);
        float hv = ease("n:" + label, h.in(mx, my) ? 1 : 0), st = ease("ns:" + label, sel ? 1 : 0);
        if (hv > 0) Draw.round(c, x, y, h.w, h.h, 6, Draw.alpha(0xFFFFFF, (int) (0x14 * hv * (1 - st))));
        if (st > 0) {
            Draw.round(c, x, y, h.w, h.h, 6, Draw.alpha(Draw.accent(), (int) (0x38 * st)));
            Draw.round(c, x, y + 4, 2, h.h - 8, 1, Draw.alpha(Draw.accentHi(), (int) (0xFF * st)));
        }
        int col = Draw.mix(Draw.mix(Draw.MUTED, Draw.TEXT, hv), 0xFFFFFFFF, st);
        Icons.nav(c, icon, x + 9, y + 4, col);
        Draw.text(c, tr, label, x + 24, y + 6, col);
        hits.add(h);
    }

    private List<Module> visible() {
        String q = query.toLowerCase();
        return ModuleManager.ALL.stream().filter(m -> {
            if (!q.isEmpty()) return (m.name + " " + m.description).toLowerCase().contains(q);
            if (tab.equals("All")) return true;
            if (tab.equals("Favorites")) return m.favorite;
            return m.category.label.equals(tab);
        }).toList();
    }

    /** Draws the cards and returns the height of the whole grid. */
    private int grid(DrawContext c, TextRenderer tr, int mx, int my) {
        List<Module> list = visible();
        if (list.isEmpty()) {
            Draw.text(c, tr, tab.equals("Favorites") && query.isEmpty() ? "Star a mod to pin it here." : "Nothing found.", cx, cy + 6, Draw.MUTED);
            return 0;
        }
        int accent = Draw.accent();
        int cols = Math.max(2, Math.min(4, cw / 108));
        int w = (cw - GAP * (cols - 1)) / cols;
        for (int i = 0; i < list.size(); i++) {
            Module m = list.get(i);
            int x = cx + (i % cols) * (w + GAP), y = cy - (int) scroll + (i / cols) * (CARD_H + GAP);
            if (y + CARD_H < cy || y > cy + ch) continue;
            boolean hover = mx >= x && mx < x + w && my >= Math.max(y, cy) && my < Math.min(y + CARD_H, cy + ch);
            boolean on = m.enabled && !m.alwaysOn();
            float ht = ease("h:" + m.name, hover ? 1 : 0), ot = ease("o:" + m.name, on ? 1 : 0);

            Draw.panel(c, x, y, w, CARD_H, 6, Draw.mix(Draw.CARD, 0xFF1E2530, ht), Draw.mix(Draw.LINE, Draw.accentHi(), ht));
            if (ot > 0) c.fillGradient(x + 1, y + 1, x + w - 1, y + 30, Draw.alpha(accent, (int) (0x34 * ot)), Draw.alpha(accent, 0));
            Draw.round(c, x + 1, y + CARD_H - 21, w - 2, 20, 5, Draw.mix(Draw.OFF, accent, ot));

            // status dot and keybind
            Draw.round(c, x + 7, y + 7, 5, 5, 2, Draw.mix(0xFF3A424D, 0xFF55FF77, ot));
            if (m.key > 0) {
                String k = Draw.trim(tr, keyName(m.key), 34);
                Draw.text(c, tr, k, x + 16, y + 6, Draw.MUTED);
            }

            Icons.draw(c, m, x + w / 2 - 10, y + 12 - Math.round(ht * 2), Draw.mix(Draw.MUTED, Draw.TEXT, Math.max(ot, ht * 0.6f)),
                    Draw.mix(Draw.CARD, 0xFF1E2530, ht));
            String name = Draw.trim(tr, m.name, w - 8);
            Draw.text(c, tr, name, x + (w - Draw.width(tr, name)) / 2, y + CARD_H - 15, Draw.mix(Draw.MUTED, 0xFFFFFFFF, ot));
            Icons.star(c, x + w - 14, y + 5, m.favorite ? 0xFFFFD166 : Draw.mix(0x50FFFFFF, 0xB0FFFFFF, ht));

            hits.add(new Hit(x, y, w, CARD_H, true, (px, b) -> {
                if (m.openDirectly()) return;
                if (b == 1 || m.alwaysOn()) open(m);
                else if (b == 0) m.toggle();
            }, null));
            // added after the card so it wins the click
            hits.add(new Hit(x + w - 18, y + 1, 17, 17, true, (px, b) -> m.favorite = !m.favorite, null));
        }
        return ((list.size() + cols - 1) / cols) * (CARD_H + GAP) - GAP;
    }

    private void open(Module m) {
        selected = m; scroll = 0; filter = ""; filterFocus = false; listening = null; zoomWait = false;
        stab = tabsOf(m).get(0);
    }

    private static List<String> tabsOf(Module m) {
        List<String> t = new ArrayList<>();
        for (Setting<?> s : m.settings) if (!t.contains(s.tab)) t.add(s.tab);
        if (t.remove("General")) t.add(0, "General");
        if (t.isEmpty()) t.add("General");
        return t;
    }

    /** Draws the card of one row (name + description) and returns the row height. */
    private int base(DrawContext c, TextRenderer tr, String name, String desc, int y, int ctrlW) {
        int rh = desc.isEmpty() ? 26 : 40;
        boolean hov = hmx >= cx && hmx < cx + cw && hmy >= Math.max(y, cy) && hmy < Math.min(y + rh - 4, cy + ch);
        float t = ease("r:" + (selected == null ? "" : selected.name) + name, hov ? 1 : 0);
        Draw.panel(c, cx, y, cw, rh - 4, 6, Draw.mix(Draw.CARD, 0xFF1C222A, t), Draw.mix(Draw.LINE, Draw.alpha(Draw.accent(), 0x70), t));
        Draw.text(c, tr, name, cx + 10, y + 7, Draw.TEXT);
        if (!desc.isEmpty()) Draw.text(c, tr, Draw.trim(tr, desc, Math.max(40, cw - 20 - ctrlW - 30)), cx + 10, y + 21, Draw.MUTED);
        return rh;
    }

    /** The settings of the selected module. */
    private int page(DrawContext c, TextRenderer tr, int mx, int my) {
        Module mod = selected;
        int top = cy - (int) scroll, y = top, accent = Draw.accent(), rr = cx + cw - 32, edge = cx + cw - 12;
        String q = filter.toLowerCase();
        boolean filtering = !q.isEmpty();

        if (!mod.alwaysOn() && !filtering && tabsOf(mod).get(0).equals(stab)) {
            int rh = base(c, tr, "Enabled", "Turn this mod on or off.", y, 40);
            int m = y + (rh - 4) / 2;
            toggle(c, edge, m, ease("e:" + mod.name, mod.enabled ? 1 : 0));
            hits.add(new Hit(cx, y, cw, rh - 4, true, (x, b) -> mod.toggle(), null));
            y += rh;

            rh = base(c, tr, "On/Off key", "Turns the whole mod on or off. Right click clears it.", y, 100);
            m = y + (rh - 4) / 2;
            boolean wait = listening == mod;
            String txt = wait ? "Press a key..." : (mod.key > 0 ? keyName(mod.key) : "None");
            int tw = Draw.width(tr, txt) + 14;
            Draw.panel(c, edge - tw, m - 8, tw, 16, 4, Draw.BASE, wait ? accent : Draw.LINE);
            Draw.text(c, tr, txt, edge - tw + 7, m - 4, wait ? Draw.TEXT : Draw.accentHi());
            hits.add(new Hit(cx, y, cw, rh - 4, true, (x, b) -> {
                if (b == 1) { mod.key = -1; listening = null; }
                else listening = wait ? null : mod;
                zoomWait = false;
            }, null));
            y += rh;

            if (mod == Modules.ZOOM) {
                rh = base(c, tr, "Zoom key (hold)", "Hold this key to zoom. Right click sets it back to C.", y, 100);
                m = y + (rh - 4) / 2;
                String zt = zoomWait ? "Press a key..." : VirtualClient.zoomKey.getBoundKeyLocalizedText().getString().toUpperCase();
                int zw = Draw.width(tr, zt) + 14;
                Draw.panel(c, edge - zw, m - 8, zw, 16, 4, Draw.BASE, zoomWait ? accent : Draw.LINE);
                Draw.text(c, tr, zt, edge - zw + 7, m - 4, zoomWait ? Draw.TEXT : Draw.accentHi());
                hits.add(new Hit(cx, y, cw, rh - 4, true, (x, b) -> {
                    listening = null;
                    if (b == 1) { setZoomKey(VirtualClient.zoomKey.getDefaultKey()); zoomWait = false; }
                    else zoomWait = !zoomWait;
                }, null));
                y += rh;
            }
        }

        int shown = 0;
        for (Setting<?> s : mod.settings) {
            if (filtering ? !(s.name + " " + s.desc).toLowerCase().contains(q) : !s.tab.equals(stab)) continue;
            shown++;
            int ctrlW = s instanceof Setting.Bool ? 40 : s instanceof Setting.Num ? 150 : s instanceof Setting.Color ? 240 : 140;
            int rh = base(c, tr, s.name, s.desc, y, ctrlW);
            int m = y + (rh - 4) / 2;

            if (s instanceof Setting.Bool b) {
                toggle(c, rr, m, ease("b:" + mod.name + s.name, b.value ? 1 : 0));
                hits.add(new Hit(cx, y, cw - 26, rh - 4, true, (x, btn) -> b.value = !b.value, null));
            } else if (s instanceof Setting.Num n) {
                String txt = n.text();
                Draw.text(c, tr, txt, rr - Draw.width(tr, txt), m - 4, Draw.TEXT);
                int tx = rr - 134, ty = m - 2;
                int fill = (int) (100 * (n.value - n.min) / (n.max - n.min));
                Draw.round(c, tx, ty, 100, 4, 2, Draw.OFF);
                Draw.round(c, tx, ty, Math.max(4, fill), 4, 2, accent);
                Draw.round(c, tx + fill - 4, ty - 2, 8, 8, 4, 0xFFFFFFFF);
                DoubleConsumer set = v -> n.set(n.min + (n.max - n.min) * Math.max(0, Math.min(1, (v - tx) / 100.0)));
                hits.add(new Hit(tx - 4, m - 8, 108, 16, true, (x, btn) -> set.accept(x), set));
            } else if (s instanceof Setting.Mode md) {
                String txt = "<  " + md.value + "  >";
                Draw.text(c, tr, txt, rr - Draw.width(tr, txt), m - 4, Draw.accentHi());
                hits.add(new Hit(cx, y, cw - 26, rh - 4, true, (x, btn) -> md.cycle(btn == 1 ? -1 : 1), null));
            } else if (s instanceof Setting.Drawing d) {
                String txt = "Open panel";
                int tw = Draw.width(tr, txt) + 14;
                Draw.panel(c, rr - tw, m - 8, tw, 16, 4, Draw.BASE, Draw.LINE);
                Draw.text(c, tr, txt, rr - tw + 7, m - 4, Draw.accentHi());
                hits.add(new Hit(cx, y, cw - 26, rh - 4, true,
                        (x, btn) -> MinecraftClient.getInstance().setScreen(new CrosshairEditor(this, mod, d)), null));
            } else if (s instanceof Setting.Button bt) {
                int tw = Draw.width(tr, bt.value) + 14;
                Draw.panel(c, rr - tw, m - 8, tw, 16, 4, Draw.BASE, Draw.LINE);
                Draw.text(c, tr, bt.value, rr - tw + 7, m - 4, Draw.accentHi());
                hits.add(new Hit(cx, y, cw - 26, rh - 4, true, (x, btn) -> bt.action.run(), null));
            } else if (s instanceof Setting.Color col) {
                int[] pal = Setting.Color.PALETTE;
                int sx = rr - pal.length * 16 + 2;
                String hex = col.value == 0 ? "Accent" : String.format("#%06X", col.value & 0xFFFFFF);
                Draw.text(c, tr, hex, sx - 10 - Draw.width(tr, hex), m - 4, Draw.MUTED);
                for (int i = 0; i < pal.length; i++) {
                    final int pc = pal[i];
                    int x0 = sx + i * 16;
                    if (col.value == pc) Draw.round(c, x0 - 2, m - 8, 16, 16, 4, 0xFFFFFFFF);
                    Draw.round(c, x0, m - 6, 12, 12, 3, pc == 0 ? accent : pc);
                    if (pc == 0) Draw.text(c, tr, "A", x0 + 3, m - 4, 0xFF000000);
                    hits.add(new Hit(x0 - 2, m - 8, 16, 16, true, (x, btn) -> col.value = pc, null));
                }
            }
            if (!s.isDefault()) {
                Icons.reset(c, cx + cw - 24, m - 3, Draw.MUTED);
                hits.add(new Hit(cx + cw - 28, y, 28, rh - 4, true, (x, btn) -> s.reset(), null));
            }
            y += rh;
        }

        if (shown == 0 && filtering) Draw.text(c, tr, "No settings match.", cx, y + 6, Draw.MUTED);
        else if (!filtering && mod.settings.isEmpty() && mod.alwaysOn()) Draw.text(c, tr, "This mod has no settings.", cx, y + 6, Draw.MUTED);

        if (!mod.settings.isEmpty()) {
            Draw.panel(c, cx, y, 130, 22, 5, Draw.CARD, Draw.LINE);
            Draw.text(c, tr, "Reset all settings", cx + 10, y + 7, Draw.MUTED);
            hits.add(new Hit(cx, y, 130, 22, true, (x, b) -> mod.resetSettings(), null));
            y += 26;
        }
        return y - top;
    }

    private boolean zoomWait;

    /** Stored in Minecraft's own controls, so it matches the vanilla key bindings screen. */
    private static void setZoomKey(InputUtil.Key key) {
        VirtualClient.zoomKey.setBoundKey(key);
        KeyBinding.updateKeysByCode();
        MinecraftClient.getInstance().options.write();
    }

    private static String keyName(int key) {
        try {
            // use the key's fixed name (not the keyboard layout's letter) so it always shows in plain latin
            String t = InputUtil.fromKeyCode(key, 0).getTranslationKey();
            if (t.startsWith("key.keyboard.")) return t.substring(13).replace('.', ' ').toUpperCase();
            return InputUtil.fromKeyCode(key, 0).getLocalizedText().getString();
        } catch (Exception e) { return "Key " + key; }
    }

    private void back() { selected = null; listening = null; zoomWait = false; filterFocus = false; scroll = 0; ModuleManager.save(); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        filterFocus = false;
        boolean inContent = mx >= cx && mx < cx + cw && my >= cy && my < cy + ch;
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            if (!h.in(mx, my) || (h.clip && !inContent)) continue;
            h.click.on(mx, button);
            if (h.drag != null && button == 0) dragging = h;
            return true;
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (dragging != null) { dragging.drag.accept(mx); return true; }
        return super.mouseDragged(mx, my, button, dx, dy);
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        if (dragging != null) { dragging = null; ModuleManager.save(); }
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double h, double v) {
        scroll -= (float) v * 24;
        return true;
    }

    @Override
    public boolean charTyped(char chr, int mods) {
        if (selected != null && filterFocus) {
            if (filter.length() < 24 && (Character.isLetterOrDigit(chr) || (chr == ' ' && !filter.isEmpty()))) { filter += chr; scroll = 0; }
            return true;
        }
        if (selected == null && query.length() < 24 && (Character.isLetterOrDigit(chr) || (chr == ' ' && !query.isEmpty()))) {
            query += chr;
            scroll = 0;
            return true;
        }
        return super.charTyped(chr, mods);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (zoomWait) {
            if (key != GLFW.GLFW_KEY_ESCAPE) setZoomKey(InputUtil.fromKeyCode(key, scan));
            zoomWait = false;
            return true;
        }
        if (listening != null) {
            if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_DELETE) listening.key = -1;
            else if (key != GLFW.GLFW_KEY_ESCAPE) listening.key = key;
            listening = null;
            return true;
        }
        if (filterFocus) {
            if (key == GLFW.GLFW_KEY_BACKSPACE && !filter.isEmpty()) filter = filter.substring(0, filter.length() - 1);
            else if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER) filterFocus = false;
            return true;
        }
        if (VirtualClient.guiKey.matchesKey(key, scan)) { close(); return true; }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !query.isEmpty()) {
            query = query.substring(0, query.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && selected != null) { back(); return true; }
        return super.keyPressed(key, scan, mods);
    }
}
