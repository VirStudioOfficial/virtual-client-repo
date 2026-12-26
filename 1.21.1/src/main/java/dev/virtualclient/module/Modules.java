package dev.virtualclient.module;

import dev.virtualclient.VirtualClient;
import dev.virtualclient.gui.Draw;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.PostEffectProcessor;
import net.minecraft.util.Identifier;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.util.InputUtil;
import net.minecraft.item.ItemStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.lwjgl.glfw.GLFW;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

public final class Modules {
    private Modules() {}

    public static final Theme THEME = new Theme();
    public static final Zoom ZOOM = new Zoom();
    public static final Fullbright FULLBRIGHT = new Fullbright();
    public static final ToggleSprint SPRINT = new ToggleSprint();
    public static final FpsHud FPS = new FpsHud();
    public static final PingHud PING = new PingHud();
    public static final CpsHud CPS = new CpsHud();
    public static final ClockHud CLOCK = new ClockHud();
    public static final CoordsHud COORDS = new CoordsHud();
    public static final Keystrokes KEYS = new Keystrokes();
    public static final ArmorHud ARMOR = new ArmorHud();
    public static final SpeedHud SPEED = new SpeedHud();
    public static final SaturationHud SATURATION = new SaturationHud();
    public static final MemoryHud MEMORY = new MemoryHud();
    public static final PlayTimeHud PLAYTIME = new PlayTimeHud();
    public static final FacingHud FACING = new FacingHud();
    public static final InGameTimeHud IGT = new InGameTimeHud();
    public static final DayHud DAY = new DayHud();
    public static final BiomeHud BIOME = new BiomeHud();
    public static final EntityHud ENTITIES = new EntityHud();
    public static final ServerHud SERVER = new ServerHud();
    public static final ComboHud COMBO = new ComboHud();
    public static final ReachHud REACH = new ReachHud();
    public static final PotionHud POTIONS = new PotionHud();
    public static final ItemCounter ITEMCOUNT = new ItemCounter();
    public static final Compass COMPASS = new Compass();
    public static final Hitboxes HITBOXES = new Hitboxes();
    public static final TimeChanger TIME = new TimeChanger();
    public static final WeatherChanger WEATHER = new WeatherChanger();
    public static final FovChanger FOVMOD = new FovChanger();
    public static final MotionBlur MOTIONBLUR = new MotionBlur();
    private static final long START = System.currentTimeMillis();

    // ---------------------------------------------------------------- client

    public static class Theme extends Module {
        public final Setting.Num hue = add("Colors", "The main color of the menu and of HUD accents.", new Setting.Num("Accent hue", 231, 0, 360, 1));
        public final Setting.Num sat = add("Colors", "How vivid the accent color is.", new Setting.Num("Accent saturation", 82, 30, 100, 1));
        public final Setting.Bool rainbow = add("Colors", "Slowly cycles the accent color through the rainbow.", new Setting.Bool("Rainbow accent", false));
        public final Setting.Num dim = add("Layout", "How dark the game gets behind the menu.", new Setting.Num("Background dim", 60, 0, 100, 5));
        public final Setting.Num radius = add("Layout", "Roundness of the menu and its panels.", new Setting.Num("Corner radius", 6, 0, 8, 1));
        public final Setting.Num menuW = add("Layout", "Width of the menu window.", new Setting.Num("Menu width", 620, 480, 900, 10));
        public final Setting.Num menuH = add("Layout", "Height of the menu window.", new Setting.Num("Menu height", 380, 300, 560, 10));
        Theme() { super("ClickGUI", "Colors and look of this menu", Category.CLIENT); enabled = true; }
        @Override public boolean alwaysOn() { return true; }
        @Override public void setEnabled(boolean e) { /* always on */ }
    }

    // ---------------------------------------------------------------- render

    public static class Zoom extends Module {
        final Setting.Num factor = add("General", "How much the view is magnified while you hold the zoom key.", new Setting.Num("Zoom level", 4, 1.5, 10, 0.5));
        final Setting.Bool smooth = add("General", "Ease in and out instead of jumping to the zoom level.", new Setting.Bool("Smooth", true));
        final Setting.Num smoothness = add("General", "How fast the smooth zoom moves. Higher is snappier.", new Setting.Num("Smooth speed", 14, 4, 30, 1));
        final Setting.Bool cinematic = add("General", "Slows down mouse movement while zoomed, like cinematic camera.", new Setting.Bool("Cinematic camera", false));
        final Setting.Bool hideHud = add("General", "Hides every HUD element while you are zoomed in.", new Setting.Bool("Hide HUD while zooming", false));
        private float cur = 1;
        private boolean cine;
        Zoom() { super("Zoom", "Hold C to zoom in", Category.RENDER); enabled = true; }

        boolean holding() { return VirtualClient.zoomKey != null && VirtualClient.zoomKey.isPressed(); }
        public double mult() { return enabled ? cur : 1; }
        public boolean hidesHud() { return enabled && hideHud.value && cur > 1.05f; }

        @Override public void onFrame(float dt) {
            float t = holding() ? factor.value.floatValue() : 1f;
            cur = smooth.value ? cur + (t - cur) * (1 - (float) Math.exp(-dt * smoothness.value.floatValue())) : t;
        }
        @Override public void onTick() {
            boolean want = holding() && cinematic.value;
            if (want != cine) { mc().options.smoothCameraEnabled = want; cine = want; }
        }
        @Override public void onDisable() {
            cur = 1;
            if (cine) { mc().options.smoothCameraEnabled = false; cine = false; }
        }
    }

    public static class Fullbright extends Module {
        /** True while options.txt is written, so the fake gamma never ends up in the file. */
        public static boolean saving;
        public final Setting.Num level = add("General", "How bright the world is. 16 is the maximum.", new Setting.Num("Brightness", 16, 2, 16, 1));
        Fullbright() { super("Fullbright", "Everything is fully lit", Category.RENDER); }
    }

    // -------------------------------------------------------------- movement

    public static class ToggleSprint extends Module {
        final Setting.Bool hunger = add("General", "Stop sprinting automatically when your hunger bar is too low to sprint.", new Setting.Bool("Respect hunger", true));
        ToggleSprint() { super("Toggle Sprint", "Sprints automatically while you walk forward", Category.MOVEMENT); enabled = true; }
        @Override public void onTick() {
            var p = mc().player;
            if (p == null) return;
            var o = mc().options;
            if (o.forwardKey.isPressed() && !p.isSneaking() && (!hunger.value || p.getHungerManager().getFoodLevel() > 6)) o.sprintKey.setPressed(true);
        }
        @Override public void onDisable() { mc().options.sprintKey.setPressed(false); }
    }

    // ------------------------------------------------------------------- hud

    public abstract static class Hud extends Module {
        public final Setting.Num x, y, scale, opacity, padding, spacing, radius;
        public final Setting.Bool bg, bar, shadow, outline, rainbowText;
        public final Setting.Color barColor, textColor, bgCol, outlineColor;
        public final Setting.Mode textCase, font;
        /** Screen bounds of the last drawn frame (bw == 0 means nothing was drawn). */
        public int bx, by, bw, bh;

        Hud(String name, String desc, double dx, double dy, boolean on) {
            super(name, desc, Category.HUD);
            x = add("Layout", "Horizontal position on the screen, in percent. You can also drag it in Edit HUD.", new Setting.Num("Position X", dx, 0, 100, 0.5));
            y = add("Layout", "Vertical position on the screen, in percent. You can also drag it in Edit HUD.", new Setting.Num("Position Y", dy, 0, 100, 0.5));
            scale = add("Layout", "Makes this element bigger or smaller.", new Setting.Num("Scale", 1, 0.5, 2, 0.1));
            padding = add("Layout", "Space between the text and the edge of the box.", new Setting.Num("Padding", 6, 2, 12, 1));
            spacing = add("Layout", "Distance between lines of text.", new Setting.Num("Line spacing", 11, 9, 16, 1));
            bg = add("Style", "Draws a box behind the text.", new Setting.Bool("Background", true));
            bgCol = add("Style", "Color of the background box.", new Setting.Color("Background color", 0xFF000000));
            opacity = add("Style", "How see-through the background box is.", new Setting.Num("Background opacity", 47, 0, 100, 1));
            radius = add("Style", "Roundness of the box corners.", new Setting.Num("Corner radius", 3, 0, 8, 1));
            outline = add("Style", "Draws a thin line around the box.", new Setting.Bool("Outline", false));
            outlineColor = add("Style", "Color of the outline.", new Setting.Color("Outline color", 0));
            bar = add("Style", "Draws a small colored bar on the left side.", new Setting.Bool("Accent bar", true));
            barColor = add("Style", "Color of the bar. Also used for pressed keys.", new Setting.Color("Bar color", 0));
            textColor = add("Style", "Color of the text.", new Setting.Color("Text color", 0xFFFFFFFF));
            rainbowText = add("Style", "Cycles the text color through the rainbow. Overrides the text color.", new Setting.Bool("Rainbow text", false));
            shadow = add("Style", "Draws a drop shadow behind the text, like vanilla.", new Setting.Bool("Text shadow", true));
            font = add("Style", "Minecraft keeps the vanilla look. Modern uses a smooth font.", new Setting.Mode("Font", "Modern", "Minecraft", "Modern"));
            textCase = add("Style", "Changes the capital letters of the text.", new Setting.Mode("Text case", "Normal", "Normal", "UPPERCASE", "lowercase"));
            enabled = on;
        }

        List<String> lines() { return List.of(); }

        public int px(int w) { return (int) ((mc().getWindow().getScaledWidth() - w) * x.value / 100); }
        public int py(int h) { return (int) ((mc().getWindow().getScaledHeight() - h) * y.value / 100); }

        int bgColor() { return Draw.alpha(bgCol.get(), Math.min(255, Math.round(opacity.value.floatValue() * 2.55f))); }
        int tc() {
            if (rainbowText.value) return 0xFF000000 | MathHelper.hsvToRgb((System.currentTimeMillis() % 6000L) / 6000f, 0.7f, 1f);
            return textColor.get();
        }
        String fmt(String s) {
            return switch (textCase.value) { case "UPPERCASE" -> s.toUpperCase(); case "lowercase" -> s.toLowerCase(); default -> s; };
        }
        boolean modern() { return font.value.equals("Modern"); }
        int tw(TextRenderer tr, String s) { return modern() ? Draw.width(tr, fmt(s)) : tr.getWidth(fmt(s)); }
        void text(DrawContext c, TextRenderer tr, String s, int x, int y) {
            if (modern()) c.drawText(tr, Draw.ui(fmt(s)), x, y, tc(), shadow.value);
            else c.drawText(tr, fmt(s), x, y, tc(), shadow.value);
        }
        void box(DrawContext c, int w, int h) {
            if (bg.value) Draw.round(c, 0, 0, w, h, radius.value.intValue(), bgColor());
            if (outline.value) Draw.outline(c, 0, 0, w, h, outlineColor.get());
        }

        /** Starts drawing a w*h box (unscaled size) at this module's position; draw from (0,0). */
        void begin(DrawContext c, int w, int h) {
            float s = scale.value.floatValue();
            bw = Math.round(w * s); bh = Math.round(h * s);
            bx = px(bw); by = py(bh);
            var m = c.getMatrices();
            m.push();
            m.translate((float) bx, (float) by, 0f);
            m.scale(s, s, 1f);
        }
        void end(DrawContext c) { c.getMatrices().pop(); }

        @Override public void onHud(DrawContext c, float delta) { panel(c, lines()); }

        void panel(DrawContext c, List<String> lines) {
            TextRenderer tr = mc().textRenderer;
            int w = 0;
            int pad = padding.value.intValue(), ls = spacing.value.intValue();
            for (String l : lines) w = Math.max(w, tw(tr, l));
            w += pad * 2;
            int h = lines.size() * ls + 5;
            begin(c, w, h);
            box(c, w, h);
            if (bar.value) Draw.round(c, 0, 2, 2, h - 4, 1, barColor.get());
            for (int i = 0; i < lines.size(); i++) text(c, tr, lines.get(i), pad + 1, 4 + i * ls);
            end(c);
        }
    }

    public static class FpsHud extends Hud {
        final Setting.Bool label = add("General", "Shows the word FPS after the number.", new Setting.Bool("Show label", true));
        FpsHud() { super("FPS", "Frames per second", 1, 1, true); }
        @Override List<String> lines() { return List.of(mc().getCurrentFps() + (label.value ? " FPS" : "")); }
    }

    public static class PingHud extends Hud {
        final Setting.Bool label = add("General", "Shows ms after the number.", new Setting.Bool("Show label", true));
        PingHud() { super("Ping", "Latency to the server", 1, 6, false); }
        @Override List<String> lines() {
            var h = mc().getNetworkHandler();
            var e = (h == null || mc().player == null) ? null : h.getPlayerListEntry(mc().player.getUuid());
            return List.of((e == null ? 0 : e.getLatency()) + (label.value ? " ms" : ""));
        }
    }

    public static class CpsHud extends Hud {
        final Setting.Bool right = add("General", "Also shows your right click speed.", new Setting.Bool("Show right click", true));
        final Setting.Bool label = add("General", "Shows the word CPS after the numbers.", new Setting.Bool("Show label", true));
        CpsHud() { super("CPS", "Clicks per second", 1, 11, false); }
        @Override List<String> lines() {
            return List.of(Cps.get(0) + (right.value ? " | " + Cps.get(1) : "") + (label.value ? " CPS" : ""));
        }
    }

    public static class ClockHud extends Hud {
        private static final DateTimeFormatter F = DateTimeFormatter.ofPattern("HH:mm");
        private static final DateTimeFormatter FS = DateTimeFormatter.ofPattern("HH:mm:ss");
        private static final DateTimeFormatter F12 = DateTimeFormatter.ofPattern("hh:mm a");
        private static final DateTimeFormatter FS12 = DateTimeFormatter.ofPattern("hh:mm:ss a");
        final Setting.Bool seconds = add("General", "Also shows the seconds.", new Setting.Bool("Show seconds", false));
        final Setting.Bool h24 = add("General", "Use a 24 hour clock. Turn off for AM/PM.", new Setting.Bool("24 hour clock", true));
        ClockHud() { super("Clock", "Your local time", 99, 1, false); }
        @Override List<String> lines() {
            var f = h24.value ? (seconds.value ? FS : F) : (seconds.value ? FS12 : F12);
            return List.of(LocalTime.now().format(f));
        }
    }

    public static class CoordsHud extends Hud {
        final Setting.Bool facing = add("General", "Shows which way you are looking under the numbers.", new Setting.Bool("Show direction", true));
        final Setting.Num decimals = add("General", "How many digits after the dot.", new Setting.Num("Decimals", 1, 0, 3, 1));
        CoordsHud() { super("Coordinates", "Your position and direction", 1, 99, true); }
        @Override List<String> lines() {
            var p = mc().player;
            if (p == null) return List.of();
            List<String> l = new ArrayList<>();
            String f = "%." + decimals.value.intValue() + "f";
            l.add(String.format("X " + f + "  Y " + f + "  Z " + f, p.getX(), p.getY(), p.getZ()));
            if (facing.value) {
                String d = p.getHorizontalFacing().asString();
                l.add(Character.toUpperCase(d.charAt(0)) + d.substring(1));
            }
            return l;
        }
    }

    public static class Keystrokes extends Hud {
        final Setting.Bool showCps = add("General", "Shows your click speed on the mouse buttons.", new Setting.Bool("Show CPS", true));
        final Setting.Bool mouse = add("General", "Shows the left and right mouse buttons.", new Setting.Bool("Show mouse buttons", true));
        final Setting.Bool space = add("General", "Shows the space bar.", new Setting.Bool("Show space bar", true));
        Keystrokes() { super("Keystrokes", "WASD, space and mouse buttons", 99, 50, true); }

        @Override public void onHud(DrawContext c, float delta) {
            var o = mc().options;
            int total = 46 + (mouse.value ? 24 : 0) + (space.value ? 16 : 0);
            begin(c, 70, total);
            key(c, 24, 0, 22, 22, "W", o.forwardKey.isPressed());
            key(c, 0, 24, 22, 22, "A", o.leftKey.isPressed());
            key(c, 24, 24, 22, 22, "S", o.backKey.isPressed());
            key(c, 48, 24, 22, 22, "D", o.rightKey.isPressed());
            int yy = 46;
            if (mouse.value) {
                yy += 2;
                key(c, 0, yy, 34, 22, showCps.value ? "L " + Cps.get(0) : "LMB", Cps.down(0));
                key(c, 36, yy, 34, 22, showCps.value ? "R " + Cps.get(1) : "RMB", Cps.down(1));
                yy += 22;
            }
            if (space.value) {
                yy += 2;
                key(c, 0, yy, 70, 14, "", o.jumpKey.isPressed());
                Draw.round(c, 20, yy + 6, 30, 2, 1, tc());
            }
            end(c);
        }

        private void key(DrawContext c, int x, int y, int w, int h, String label, boolean down) {
            TextRenderer tr = mc().textRenderer;
            Draw.round(c, x, y, w, h, 3, down ? Draw.alpha(barColor.get(), 0xD0) : (bg.value ? bgColor() : 0x30000000));
            if (!label.isEmpty()) text(c, tr, label, x + (w - tw(tr, label)) / 2, y + (h - 8) / 2);
        }
    }

    public static class ArmorHud extends Hud {
        final Setting.Mode layout = add("General", "Stack the armor pieces up and down, or side by side.", new Setting.Mode("Layout", "Vertical", "Vertical", "Horizontal"));
        final Setting.Bool durability = add("General", "Shows how much durability each piece has left (vertical layout only).", new Setting.Bool("Durability %", true));
        final Setting.Mode durMode = add("General", "Show durability as a percent or as points left.", new Setting.Mode("Durability as", "Percent", "Percent", "Value"));
        ArmorHud() { super("Armor HUD", "Shows your armor and its durability", 1, 40, true); }

        @Override public void onHud(DrawContext c, float delta) {
            var p = mc().player;
            if (p == null) return;
            List<ItemStack> items = new ArrayList<>();
            for (int i = 3; i >= 0; i--) {
                ItemStack s = p.getInventory().armor.get(i);
                if (!s.isEmpty()) items.add(s);
            }
            if (items.isEmpty()) return;
            TextRenderer tr = mc().textRenderer;
            boolean vert = layout.value.equals("Vertical");
            int n = items.size();
            int w = vert ? 18 + (durability.value ? (durMode.value.equals("Percent") ? 32 : 48) : 0) : n * 18;
            int h = vert ? n * 18 : 18;
            begin(c, w + 4, h + 2);
            box(c, w + 4, h + 2);
            for (int i = 0; i < n; i++) {
                ItemStack s = items.get(i);
                int ix = 2 + (vert ? 0 : i * 18), iy = 1 + (vert ? i * 18 : 0);
                c.drawItem(s, ix, iy + 1);
                c.drawItemInSlot(tr, s, ix, iy + 1);
                if (vert && durability.value && s.isDamageable()) {
                    int pts = s.getMaxDamage() - s.getDamage();
                    text(c, tr, durMode.value.equals("Percent") ? pts * 100 / s.getMaxDamage() + "%" : pts + "/" + s.getMaxDamage(), ix + 20, iy + 5);
                }
            }
            end(c);
        }
    }

    // ------------------------------------------------------- more hud modules

    public static class SpeedHud extends Hud {
        private double px, pz, bps;
        SpeedHud() { super("Speed", "Your horizontal speed in blocks per second", 1, 16, false); }
        @Override public void onTick() {
            var p = mc().player;
            if (p == null) return;
            bps = Math.hypot(p.getX() - px, p.getZ() - pz) * 20;
            px = p.getX(); pz = p.getZ();
        }
        @Override List<String> lines() { return List.of(String.format("Speed: %.2f m/s", bps)); }
    }

    public static class SaturationHud extends Hud {
        SaturationHud() { super("Saturation", "Hidden hunger saturation", 1, 21, false); }
        @Override List<String> lines() {
            var p = mc().player;
            return p == null ? List.of() : List.of(String.format("Saturation: %.2f", p.getHungerManager().getSaturationLevel()));
        }
    }

    public static class MemoryHud extends Hud {
        MemoryHud() { super("Memory", "Game memory use", 1, 26, false); }
        @Override List<String> lines() {
            Runtime r = Runtime.getRuntime();
            double used = (r.totalMemory() - r.freeMemory()) / 1073741824.0, max = r.maxMemory() / 1073741824.0;
            return List.of(String.format("Memory: %.1f / %.1f GB", used, max));
        }
    }

    public static class PlayTimeHud extends Hud {
        PlayTimeHud() { super("Play Time", "Time since you opened the game", 1, 31, false); }
        @Override List<String> lines() {
            long s = (System.currentTimeMillis() - START) / 1000;
            return List.of(String.format("Time Played: %02d:%02d:%02d", s / 3600, s / 60 % 60, s % 60));
        }
    }

    public static class FacingHud extends Hud {
        private static final String[] N = {"South", "South West", "West", "North West", "North", "North East", "East", "South East"};
        FacingHud() { super("Facing", "The direction you look in", 1, 36, false); }
        @Override List<String> lines() {
            var p = mc().player;
            if (p == null) return List.of();
            float yaw = ((p.getYaw() % 360) + 360) % 360;
            return List.of("Facing: " + N[(int) Math.floor((yaw + 22.5) / 45) % 8]);
        }
    }

    public static class InGameTimeHud extends Hud {
        InGameTimeHud() { super("In Game Time", "Minecraft's clock", 1, 41, false); }
        @Override List<String> lines() {
            if (mc().world == null) return List.of();
            long t = mc().world.getTimeOfDay() % 24000;
            return List.of(String.format("In Game Time: %02d:%02d", (t / 1000 + 6) % 24, (t % 1000) * 60 / 1000));
        }
    }

    public static class DayHud extends Hud {
        DayHud() { super("Day", "How many days the world has lasted", 1, 46, false); }
        @Override List<String> lines() {
            return mc().world == null ? List.of() : List.of("Day: " + mc().world.getTimeOfDay() / 24000);
        }
    }

    public static class BiomeHud extends Hud {
        BiomeHud() { super("Biome", "The biome you stand in", 1, 51, false); }
        @Override List<String> lines() {
            var p = mc().player;
            if (p == null || mc().world == null) return List.of();
            String id = mc().world.getBiome(p.getBlockPos()).getKey().map(k -> k.getValue().getPath()).orElse("unknown");
            StringBuilder b = new StringBuilder();
            for (String w : id.split("_")) b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1)).append(' ');
            return List.of("Biome: " + b.toString().trim());
        }
    }

    public static class EntityHud extends Hud {
        EntityHud() { super("Entity Counter", "Entities loaded around you", 1, 56, false); }
        @Override List<String> lines() {
            return mc().world == null ? List.of() : List.of("Entities: " + mc().world.getRegularEntityCount());
        }
    }

    public static class ServerHud extends Hud {
        ServerHud() { super("Server Address", "The server you are on", 1, 61, false); }
        @Override List<String> lines() {
            var s = mc().getCurrentServerEntry();
            return List.of("IP: " + (s == null ? "Singleplayer" : s.address));
        }
    }

    public static class ComboHud extends Hud {
        ComboHud() { super("Combo", "Hits in a row without being hit", 1, 66, false); }
        @Override List<String> lines() { return List.of("Combo: " + Stats.combo + (Stats.combo == 1 ? " hit" : " hits")); }
    }

    public static class ReachHud extends Hud {
        ReachHud() { super("Reach Display", "Distance of your last hit", 1, 71, false); }
        @Override List<String> lines() {
            return List.of(Stats.reach <= 0 ? "Reach: -" : String.format("Reach: %.2f blocks", Stats.reach));
        }
    }

    public static class PotionHud extends Hud {
        PotionHud() { super("Potion Effects", "Active effects and time left", 99, 8, false); }
        @Override List<String> lines() {
            var p = mc().player;
            if (p == null) return List.of();
            List<String> l = new ArrayList<>();
            for (StatusEffectInstance e : p.getStatusEffects()) {
                int s = e.getDuration() / 20;
                String t = e.isInfinite() ? "inf" : String.format("%d:%02d", s / 60, s % 60);
                l.add(e.getEffectType().value().getName().getString() + " " + (e.getAmplifier() + 1) + "  " + t);
            }
            return l;
        }
    }

    public static class ItemCounter extends Hud {
        ItemCounter() { super("Item Counter", "How many of the held item you carry", 1, 76, false); }
        @Override public void onHud(DrawContext c, float delta) {
            var p = mc().player;
            if (p == null || p.getMainHandStack().isEmpty()) return;
            ItemStack held = p.getMainHandStack();
            int n = 0;
            for (ItemStack s : p.getInventory().main) if (s.isOf(held.getItem())) n += s.getCount();
            String t = String.valueOf(n);
            TextRenderer tr = mc().textRenderer;
            int w = 22 + tw(tr, t) + 8, h = 20;
            begin(c, w, h);
            box(c, w, h);
            c.drawItem(held, 3, 2);
            text(c, tr, t, 24, 6);
            end(c);
        }
    }

    public static class Compass extends Hud {
        private static final String[] N = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        Compass() { super("Direction", "A compass strip", 50, 1, false); }
        @Override public void onHud(DrawContext c, float delta) {
            var p = mc().player;
            if (p == null) return;
            TextRenderer tr = mc().textRenderer;
            int w = 160, h = 18, mid = w / 2;
            begin(c, w, h);
            box(c, w, h);
            float yaw = MathHelper.wrapDegrees(p.getYaw());
            for (int i = 0; i < 24; i++) {
                float diff = MathHelper.wrapDegrees(i * 15f - yaw);
                if (Math.abs(diff) > w / 2f - 6) continue;
                int x = mid + (int) diff;
                if (i % 3 == 0) {
                    String n = N[i / 3];
                    text(c, tr, n, x - tw(tr, n) / 2, 2);
                } else {
                    c.fill(x, 11, x + 1, 15, 0x90FFFFFF);
                }
            }
            c.fill(mid, 1, mid + 1, h - 1, barColor.get());
            end(c);
        }
    }

    // ------------------------------------------------------ more render modules

    public static class Hitboxes extends Module {
        Hitboxes() { super("Hitboxes", "Shows entity hitboxes (like F3+B)", Category.RENDER); }
        @Override public void onTick() { mc().getEntityRenderDispatcher().setRenderHitboxes(true); }
        @Override public void onDisable() { mc().getEntityRenderDispatcher().setRenderHitboxes(false); }
    }

    public static class TimeChanger extends Module {
        final Setting.Num time = add("General", "The time of day you see. 0 is sunrise, 6000 noon, 12000 sunset, 18000 midnight.", new Setting.Num("Time of day", 6000, 0, 24000, 500));
        TimeChanger() { super("Time Changer", "Locks the time of day (only for you)", Category.RENDER); }
        @Override public void onTick() { if (mc().world != null) mc().world.setTimeOfDay(time.value.longValue()); }
    }

    public static class WeatherChanger extends Module {
        final Setting.Mode weather = add("General", "The weather you see. Only changes what you see, not the server.", new Setting.Mode("Weather", "Clear", "Clear", "Rain", "Thunder"));
        final Setting.Num intensity = add("General", "How strong the rain is.", new Setting.Num("Rain strength", 1, 0.1, 1, 0.1));
        WeatherChanger() { super("Weather Changer", "Forces the weather (only for you)", Category.RENDER); }
        @Override public void onTick() {
            var w = mc().world;
            if (w == null) return;
            w.setRainGradient(weather.value.equals("Clear") ? 0f : intensity.value.floatValue());
            w.setThunderGradient(weather.value.equals("Thunder") ? 1f : 0f);
        }
    }

    public static class FovChanger extends Module {
        final Setting.Num fov = add("General", "Your field of view. It does not change the vanilla FOV slider.", new Setting.Num("FOV", 90, 30, 110, 1));
        FovChanger() { super("FOV Changer", "Field of view without touching the vanilla slider", Category.RENDER); }
        public double scale() { return enabled ? fov.value / mc().options.getFov().getValue() : 1; }
    }

    public static class MotionBlur extends Module {
        final Setting.Num amount = add("General", "How long the virtual camera shutter stays open. Higher means longer streaks.", new Setting.Num("Strength", 50, 5, 100, 1));
        final Setting.Num maxLen = add("General", "Longest streak allowed, in percent of the screen. Stops fast flicks from smearing everything.", new Setting.Num("Max blur", 12, 3, 30, 1));
        final Setting.Mode quality = add("General", "How many samples are blended. Higher looks smoother but costs more FPS.", new Setting.Mode("Quality", "Medium", "Low", "Medium", "High"));
        final Setting.Bool adaptive = add("General", "Keeps the blur looking the same at any FPS.", new Setting.Bool("FPS adaptive", true));
        final Setting.Bool menus = add("General", "Turns the blur off while a menu or the inventory is open.", new Setting.Bool("Pause in menus", true));
        private PostEffectProcessor fx;
        private int fw, fh;
        private boolean failed, hasPrev;
        private long last = System.nanoTime();
        private float dtSmooth = 1f / 60f;
        private final org.joml.Quaternionf prevQ = new org.joml.Quaternionf();

        MotionBlur() { super("Motion Blur", "Smooth streaks when you turn the camera", Category.RENDER); }

        /** Called at the end of world rendering. */
        public void render() {
            if (!enabled || failed) return;
            var mc = mc();
            if (mc.world == null) { hasPrev = false; return; }
            long now = System.nanoTime();
            float dt = Math.min(0.2f, (now - last) / 1e9f);
            last = now;
            dtSmooth += (Math.max(dt, 0.001f) - dtSmooth) * 0.1f;

            // how much the camera turned since the last frame (in the camera's own frame)
            org.joml.Quaternionf cur = new org.joml.Quaternionf(mc.gameRenderer.getCamera().getRotation());
            org.joml.Quaternionf dq = new org.joml.Quaternionf(hasPrev ? prevQ : cur).conjugate().mul(cur);
            prevQ.set(cur);
            hasPrev = true;
            if (menus.value && mc.currentScreen != null) return;

            try {
                int w = mc.getWindow().getFramebufferWidth(), h = mc.getWindow().getFramebufferHeight();
                if (fx == null) {
                    fx = new PostEffectProcessor(mc.getTextureManager(), mc.getResourceManager(), mc.getFramebuffer(),
                            Identifier.of("virtualclient", "shaders/post/motion_blur.json"));
                    fw = 0;
                }
                if (w != fw || h != fh) { fx.setupDimensions(w, h); fw = w; fh = h; }

                float[] m = new float[9];
                new org.joml.Matrix3f().rotation(dq).get(m);
                for (int i = 0; i < 9; i++) fx.setUniforms("M" + i, m[i]);

                double fov = mc.options.getFov().getValue() * FOVMOD.scale() / ZOOM.mult();
                float tanY = (float) Math.tan(Math.toRadians(Math.max(5.0, Math.min(170.0, fov))) / 2.0);
                fx.setUniforms("TanY", tanY);
                fx.setUniforms("TanX", tanY * (float) w / (float) h);

                float k = adaptive.value
                        ? Math.max(0.1f, Math.min(10f, (amount.value.floatValue() / 100f) * (1f / 30f) / dtSmooth))
                        : amount.value.floatValue() / 50f;
                fx.setUniforms("Blur", k);
                fx.setUniforms("MaxLen", maxLen.value.floatValue() / 100f);
                fx.setUniforms("Samples", switch (quality.value) { case "Low" -> 8f; case "High" -> 32f; default -> 16f; });

                RenderSystem.disableBlend();
                RenderSystem.disableDepthTest();
                RenderSystem.resetTextureMatrix();
                fx.render(0f);
                mc.getFramebuffer().beginWrite(true);
                RenderSystem.enableDepthTest();
            } catch (Exception e) {
                failed = true;
                close();
                dev.virtualclient.VirtualClient.LOGGER.error("Motion blur could not start", e);
            }
        }

        private void close() {
            if (fx != null) { try { fx.close(); } catch (Exception ignored) {} fx = null; }
        }

        @Override public void onDisable() { close(); failed = false; hasPrev = false; }
    }

    // ----------------------------------------------------------- attack stats

    public static final class Stats {
        static int combo;
        static double reach;
        static long lastHit;

        public static void onAttack(PlayerEntity p, Entity target) {
            if (!(target instanceof LivingEntity)) return;
            combo++;
            lastHit = System.currentTimeMillis();
            Box b = target.getBoundingBox();
            Vec3d e = p.getEyePos();
            reach = e.distanceTo(new Vec3d(
                    MathHelper.clamp(e.x, b.minX, b.maxX), MathHelper.clamp(e.y, b.minY, b.maxY), MathHelper.clamp(e.z, b.minZ, b.maxZ)));
        }

        public static void tick() {
            var p = net.minecraft.client.MinecraftClient.getInstance().player;
            if ((p != null && p.hurtTime > 0) || System.currentTimeMillis() - lastHit > 4000) combo = 0;
        }
    }

    // ------------------------------------------------------------ click stats

    public static final class Cps {
        private static final List<ArrayDeque<Long>> Q = List.of(new ArrayDeque<>(), new ArrayDeque<>());
        private static final boolean[] PREV = new boolean[2], DOWN = new boolean[2];

        public static void poll() {
            var mc = net.minecraft.client.MinecraftClient.getInstance();
            long now = System.currentTimeMillis();
            for (int i = 0; i < 2; i++) {
                boolean d = mc.currentScreen == null
                        && GLFW.glfwGetMouseButton(mc.getWindow().getHandle(), i) == GLFW.GLFW_PRESS;
                if (d && !PREV[i]) Q.get(i).add(now);
                PREV[i] = d;
                DOWN[i] = d;
                while (!Q.get(i).isEmpty() && now - Q.get(i).peekFirst() > 1000) Q.get(i).pollFirst();
            }
        }
        static int get(int i) { return Q.get(i).size(); }
        static boolean down(int i) { return DOWN[i]; }
    }
}
