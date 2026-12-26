package dev.virtualclient.module;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import dev.virtualclient.gui.Draw;

public abstract class Setting<T> {
    public final String name;
    public T value;
    /** Shown under the name in the menu, and the tab the setting lives in. */
    public String desc = "", tab = "General";
    private final T def;

    protected Setting(String name, T value) { this.name = name; this.value = value; this.def = value; }

    public void reset() { value = def; }
    public boolean isDefault() { return java.util.Objects.equals(value, def); }

    public abstract JsonElement save();
    public abstract void load(JsonElement e);

    public static class Bool extends Setting<Boolean> {
        public Bool(String name, boolean v) { super(name, v); }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) { value = e.getAsBoolean(); }
    }

    /** A color picked from a palette. 0 means "follow the menu accent color". */
    public static class Color extends Setting<Integer> {
        public static final int[] PALETTE = {
                0, 0xFFFFFFFF, 0xFF000000, 0xFFFF5555, 0xFFFFAA33, 0xFFFFE066, 0xFF55FF77, 0xFF55DDFF, 0xFF7C8CFF, 0xFFFF77DD};
        public Color(String name, int v) { super(name, v); }
        public int get() { return value == 0 ? Draw.accent() : value; }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) { value = e.getAsInt(); }
    }

    /** A small pixel picture painted by hand, stored row by row as '0' and '1'. */
    public static class Drawing extends Setting<String> {
        public static final int SIZE = 15;
        public Drawing(String name) { super(name, "0".repeat(SIZE * SIZE)); }
        public boolean get(int x, int y) { return value.charAt(y * SIZE + x) == '1'; }
        public void set(int x, int y, boolean on) {
            if (x < 0 || y < 0 || x >= SIZE || y >= SIZE) return;
            char[] c = value.toCharArray();
            c[y * SIZE + x] = on ? '1' : '0';
            value = new String(c);
        }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) {
            String s = e.getAsString();
            if (s.matches("[01]{" + SIZE * SIZE + "}")) value = s;
        }
    }

    /** A row with a button that runs an action. Nothing is stored. */
    public static class Button extends Setting<String> {
        public final Runnable action;
        public Button(String name, String label, Runnable action) { super(name, label); this.action = action; }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) {}
    }

    public static class Num extends Setting<Double> {
        public final double min, max, step;
        public Num(String name, double v, double min, double max, double step) {
            super(name, v); this.min = min; this.max = max; this.step = step;
        }
        public void set(double v) {
            v = Math.max(min, Math.min(max, v));
            v = min + Math.round((v - min) / step) * step;
            value = Math.min(max, Math.round(v * 1000) / 1000.0);
        }
        public String text() { return step >= 1 ? String.valueOf((int) Math.round(value)) : String.format("%.1f", value); }
        public JsonElement save() { return new JsonPrimitive(value); }
        /** Loaded as-is (only clamped) so positions dragged freely keep their exact value. */
        public void load(JsonElement e) { value = Math.max(min, Math.min(max, e.getAsDouble())); }
        public void setExact(double v) { value = Math.max(min, Math.min(max, v)); }
    }

    public static class Mode extends Setting<String> {
        public final String[] modes;
        public Mode(String name, String v, String... modes) { super(name, v); this.modes = modes; }
        public void cycle(int dir) {
            int i = 0;
            for (int k = 0; k < modes.length; k++) if (modes[k].equals(value)) i = k;
            value = modes[(i + dir + modes.length) % modes.length];
        }
        public JsonElement save() { return new JsonPrimitive(value); }
        public void load(JsonElement e) {
            String s = e.getAsString();
            for (String m : modes) if (m.equals(s)) value = s;
        }
    }
}
