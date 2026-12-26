package dev.virtualclient.module;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

public final class ModuleManager {
    private ModuleManager() {}

    public static final List<Module> ALL = new ArrayList<>();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static long lastFrame = System.nanoTime();

    public static void init() {
        ALL.addAll(List.of(
                Modules.ZOOM, Modules.FULLBRIGHT, Modules.FOVMOD, Modules.HITBOXES, Modules.TIME, Modules.WEATHER, Modules.MOTIONBLUR,
                Modules.FPS, Modules.PING, Modules.CPS, Modules.CLOCK, Modules.COORDS, Modules.KEYS, Modules.ARMOR,
                Modules.SPEED, Modules.SATURATION, Modules.MEMORY, Modules.PLAYTIME, Modules.FACING, Modules.COMPASS,
                Modules.IGT, Modules.DAY, Modules.BIOME, Modules.ENTITIES, Modules.SERVER, Modules.COMBO, Modules.REACH,
                Modules.POTIONS, Modules.ITEMCOUNT,
                Modules.SPRINT,
                Modules.THEME));
        ALL.addAll(ExtraModules.create());
        ALL.addAll(PerfModule.detect());
        ALL.add(dev.virtualclient.menu.MainMenuModule.INSTANCE);
        ALL.add(dev.virtualclient.skin.SkinModule.INSTANCE);
        ALL.add(dev.virtualclient.update.UpdateModule.INSTANCE);
        load();
    }

    public static List<Module> in(Module.Category c) {
        return ALL.stream().filter(m -> m.category == c).toList();
    }

    public static void tick() {
        Modules.Stats.tick();
        MinecraftClient mc = MinecraftClient.getInstance();
        long handle = mc.getWindow().getHandle();
        for (Module m : ALL) {
            if (m.key <= 0) continue;
            boolean down = mc.currentScreen == null && GLFW.glfwGetKey(handle, m.key) == GLFW.GLFW_PRESS;
            if (down && !m.keyDown && !m.alwaysOn()) m.toggle();
            m.keyDown = down;
        }
        for (Module m : ALL) if (m.enabled) m.onTick();
    }

    public static void hud(DrawContext c, float delta) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastFrame) / 1e9f);
        lastFrame = now;
        Modules.Cps.poll();
        for (Module m : ALL) if (m.enabled) m.onFrame(dt);

        MinecraftClient mc = MinecraftClient.getInstance();
        // the HUD editor draws the HUD itself, so the outlines can never lag behind it
        if (mc.currentScreen instanceof dev.virtualclient.gui.HudEditor) return;
        if (Modules.ZOOM.hidesHud()) return;
        if (mc.options.hudHidden || mc.getDebugHud().shouldShowDebugHud() || mc.player == null) return;
        for (Module m : ALL) {
            if (!m.enabled) continue;
            if (m instanceof Modules.Hud h) h.bw = 0;
            m.onHud(c, delta);
        }
    }

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("virtualclient.json"); }

    public static void save() {
        try {
            JsonObject root = new JsonObject();
            for (Module m : ALL) {
                JsonObject o = new JsonObject(), s = new JsonObject();
                o.addProperty("enabled", m.enabled);
                o.addProperty("favorite", m.favorite);
                o.addProperty("key", m.key);
                for (Setting<?> st : m.settings) s.add(st.name, st.save());
                o.add("settings", s);
                root.add(m.name, o);
            }
            Files.writeString(file(), GSON.toJson(root));
        } catch (Exception ignored) {}
    }

    private static void load() {
        try {
            if (!Files.exists(file())) return;
            JsonObject root = JsonParser.parseString(Files.readString(file())).getAsJsonObject();
            for (Module m : ALL) {
                if (!root.has(m.name)) continue;
                JsonObject o = root.getAsJsonObject(m.name);
                if (o.has("favorite")) m.favorite = o.get("favorite").getAsBoolean();
                if (o.has("key")) m.key = o.get("key").getAsInt();
                if (o.has("enabled")) m.setEnabled(o.get("enabled").getAsBoolean());
                if (!o.has("settings")) continue;
                JsonObject s = o.getAsJsonObject("settings");
                for (Setting<?> st : m.settings) {
                    try { if (s.has(st.name)) st.load(s.get(st.name)); } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
    }
}
