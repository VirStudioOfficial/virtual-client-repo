package dev.virtualclient.module;

import dev.virtualclient.gui.Draw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import java.time.LocalDate;
import java.util.List;
import java.util.function.Supplier;

/** Additional modules, kept apart from Modules to stay easy to maintain. */
public final class ExtraModules {
    private ExtraModules() {}

    private static final Crosshair CROSSHAIR = new Crosshair();

    /** True while our crosshair replaces the vanilla one. */
    public static boolean replacesCrosshair() {
        return CROSSHAIR.enabled && !Module.mc().getDebugHud().shouldShowDebugHud();
    }

    static List<Module> create() {
        return List.of(
                text("Health", "Your health and absorption", 99, 14, () -> {
                    var p = Module.mc().player;
                    if (p == null) return "";
                    return String.format("Health: %.1f / %.0f", p.getHealth() + p.getAbsorptionAmount(), p.getMaxHealth());
                }),
                text("Food", "Your hunger level", 99, 19, () -> {
                    var p = Module.mc().player;
                    return p == null ? "" : "Food: " + p.getHungerManager().getFoodLevel() + " / 20";
                }),
                text("XP Level", "Experience level and progress", 99, 24, () -> {
                    var p = Module.mc().player;
                    return p == null ? "" : "Level: " + p.experienceLevel + " (" + (int) (p.experienceProgress * 100) + "%)";
                }),
                text("Tool Durability", "Durability left on the held item", 99, 29, () -> {
                    var p = Module.mc().player;
                    if (p == null) return "";
                    ItemStack s = p.getMainHandStack();
                    return s.isDamageable() ? "Durability: " + (s.getMaxDamage() - s.getDamage()) + " / " + s.getMaxDamage() : "";
                }),
                text("Arrow Counter", "Arrows you carry", 99, 34, () -> {
                    var p = Module.mc().player;
                    if (p == null) return "";
                    int n = 0;
                    for (ItemStack s : p.getInventory().main) if (s.isIn(ItemTags.ARROWS)) n += s.getCount();
                    for (ItemStack s : p.getInventory().offHand) if (s.isIn(ItemTags.ARROWS)) n += s.getCount();
                    return "Arrows: " + n;
                }),
                text("Totem Counter", "Totems of Undying you carry", 99, 39, () -> {
                    var p = Module.mc().player;
                    if (p == null) return "";
                    int n = 0;
                    for (ItemStack s : p.getInventory().main) if (s.isOf(Items.TOTEM_OF_UNDYING)) n += s.getCount();
                    for (ItemStack s : p.getInventory().offHand) if (s.isOf(Items.TOTEM_OF_UNDYING)) n += s.getCount();
                    return "Totems: " + n;
                }),
                text("Free Slots", "Empty inventory slots", 99, 60, () -> {
                    var p = Module.mc().player;
                    if (p == null) return "";
                    return "Free slots: " + p.getInventory().main.stream().filter(ItemStack::isEmpty).count();
                }),
                text("Light Level", "Light at your feet", 99, 65, () -> {
                    var p = Module.mc().player;
                    var w = Module.mc().world;
                    return p == null || w == null ? "" : "Light: " + w.getLightLevel(p.getBlockPos());
                }),
                text("Chunk", "Your chunk and position inside it", 99, 70, () -> {
                    var p = Module.mc().player;
                    if (p == null) return "";
                    BlockPos b = p.getBlockPos();
                    return "Chunk: " + (b.getX() >> 4) + ", " + (b.getZ() >> 4) + "  (" + (b.getX() & 15) + ", " + (b.getZ() & 15) + ")";
                }),
                text("Nether Coords", "Matching position in the other dimension", 99, 75, () -> {
                    var p = Module.mc().player;
                    var w = Module.mc().world;
                    if (p == null || w == null || w.getRegistryKey() == World.END) return "";
                    boolean nether = w.getRegistryKey() == World.NETHER;
                    double k = nether ? 8 : 0.125;
                    return String.format("%s: %.0f, %.0f", nether ? "Overworld" : "Nether", p.getX() * k, p.getZ() * k);
                }),
                text("Dimension", "The dimension you are in", 99, 80, () -> {
                    var w = Module.mc().world;
                    return w == null ? "" : "Dimension: " + w.getRegistryKey().getValue().getPath().replace('_', ' ');
                }),
                text("Date", "Today's date", 99, 85, () -> LocalDate.now().toString()),
                text("Players Online", "Players on the server", 99, 90, () -> {
                    var h = Module.mc().getNetworkHandler();
                    return h == null ? "" : "Players: " + h.getPlayerList().size();
                }),
                text("Target Info", "Name and health of what you aim at", 50, 62, () -> {
                    if (!(Module.mc().targetedEntity instanceof LivingEntity e)) return "";
                    return String.format("%s  %.1f / %.0f", e.getName().getString(), e.getHealth(), e.getMaxHealth());
                }),
                text("Block Info", "Name of the block you look at", 50, 10, () -> {
                    var w = Module.mc().world;
                    if (w == null || !(Module.mc().crosshairTarget instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return "";
                    return w.getBlockState(hit.getBlockPos()).getBlock().getName().getString();
                }),
                CROSSHAIR, new LowHealth(), new AutoWalk());
    }

    private static Module text(String name, String desc, double x, double y, Supplier<String> value) {
        return new Modules.Hud(name, desc, x, y, false) {
            @Override List<String> lines() {
                String s = value.get();
                return s.isEmpty() ? List.of() : List.of(s);
            }
            @Override public void onHud(DrawContext c, float delta) {
                List<String> l = lines();
                if (!l.isEmpty()) panel(c, l);
            }
        };
    }

    private static final class Crosshair extends Module {
        final Setting.Mode style = add("General", "Shape of the crosshair.", new Setting.Mode("Style", "Cross", "Cross", "Cross + Dot", "Dot", "T Shape", "Square", "Custom"));
        final Setting.Drawing drawing = add("General", "Paint your own crosshair with the mouse. Set Style to Custom to use it.", new Setting.Drawing("Draw panel"));
        final Setting.Num length = add("General", "Length of the lines.", new Setting.Num("Length", 4, 1, 15, 1));
        final Setting.Num thick = add("General", "Thickness of the lines and dot.", new Setting.Num("Thickness", 1, 1, 4, 1));
        final Setting.Num gap = add("General", "Space between the center and the lines.", new Setting.Num("Gap", 2, 0, 10, 1));
        final Setting.Color color = add("Style", "Color of the crosshair.", new Setting.Color("Color", 0xFF55FF77));
        final Setting.Color targetColor = add("Style", "Color while aiming at a living entity.", new Setting.Color("Target color", 0xFFFF5555));
        final Setting.Bool outline = add("Style", "Black border around the crosshair.", new Setting.Bool("Outline", true));

        Crosshair() { super("Crosshair", "Your own customizable crosshair", Category.RENDER); }

        @Override public void onHud(DrawContext c, float delta) {
            if (mc().currentScreen != null || !mc().options.getPerspective().isFirstPerson()) return;
            int col = mc().targetedEntity instanceof LivingEntity ? targetColor.get() : color.get();
            int t = thick.value.intValue(), len = length.value.intValue(), g = gap.value.intValue();
            int x = (c.getScaledWindowWidth() - t) / 2, y = (c.getScaledWindowHeight() - t) / 2;
            String m = style.value;
            if (m.equals("Custom")) {
                custom(c, t, col);
                return;
            }
            if (m.equals("Dot") || m.equals("Cross + Dot")) rect(c, x, y, t, t, col);
            if (m.equals("Dot")) return;
            if (m.equals("Square")) {
                int side = 2 * g + t;
                rect(c, x - g, y - g - t, side, t, col);
                rect(c, x - g, y + g + t, side, t, col);
                rect(c, x - g - t, y - g, t, side, col);
                rect(c, x + g + t, y - g, t, side, col);
                return;
            }
            rect(c, x - g - len, y, len, t, col);
            rect(c, x + t + g, y, len, t, col);
            rect(c, x, y + t + g, t, len, col);
            if (!m.equals("T Shape")) rect(c, x, y - g - len, t, len, col);
        }

        /** Thickness doubles as the size of one painted pixel. The border goes first so it never covers pixels. */
        private void custom(DrawContext c, int px, int col) {
            int n = Setting.Drawing.SIZE;
            int left = (c.getScaledWindowWidth() - n * px) / 2, top = (c.getScaledWindowHeight() - n * px) / 2;
            for (int pass = outline.value ? 0 : 1; pass < 2; pass++) {
                int edge = pass == 0 ? 1 : 0;
                for (int j = 0; j < n; j++)
                    for (int i = 0; i < n; i++) {
                        if (!drawing.get(i, j)) continue;
                        int x = left + i * px, y = top + j * px;
                        c.fill(x - edge, y - edge, x + px + edge, y + px + edge, pass == 0 ? 0xFF000000 : col);
                    }
            }
        }

        private void rect(DrawContext c, int x, int y, int w, int h, int col) {
            if (outline.value) c.fill(x - 1, y - 1, x + w + 1, y + h + 1, 0xFF000000);
            c.fill(x, y, x + w, y + h, col);
        }
    }

    private static final class LowHealth extends Module {
        final Setting.Num limit = add("General", "Warn at or below this health (2 = one heart).", new Setting.Num("Health limit", 8, 2, 18, 1));
        LowHealth() { super("Low Health Warning", "Red edges when health is low", Category.RENDER); }
        @Override public void onHud(DrawContext c, float delta) {
            var p = mc().player;
            if (p == null || p.isCreative() || p.isSpectator() || p.getHealth() > limit.value) return;
            int w = c.getScaledWindowWidth(), h = c.getScaledWindowHeight();
            int alpha = 70 + (int) (50 * Math.sin(System.currentTimeMillis() / 180.0));
            for (int i = 0; i < 16; i++) {
                int col = Draw.alpha(0xFF0000, alpha * (16 - i) / 16);
                c.fill(i, i, w - i, i + 1, col);
                c.fill(i, h - i - 1, w - i, h - i, col);
                c.fill(i, i + 1, i + 1, h - i - 1, col);
                c.fill(w - i - 1, i + 1, w - i, h - i - 1, col);
            }
        }
    }

    private static final class AutoWalk extends Module {
        AutoWalk() { super("Auto Walk", "Keeps walking forward", Category.MOVEMENT); }
        @Override public void onTick() { if (mc().player != null && mc().currentScreen == null) mc().options.forwardKey.setPressed(true); }
        @Override public void onDisable() { mc().options.forwardKey.setPressed(false); }
    }
}
