package dev.virtualclient.module;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.List;

public abstract class Module {
    public enum Category {
        RENDER("Render"), HUD("HUD"), MOVEMENT("Movement"), CLIENT("Client"), PERFORMANCE("Performance");
        public final String label;
        Category(String label) { this.label = label; }
    }

    public final String name, description;
    public final Category category;
    public final List<Setting<?>> settings = new ArrayList<>();
    public boolean enabled;
    public boolean favorite;
    /** GLFW key code that toggles this module, or -1 for none. */
    public int key = -1;
    public boolean keyDown;

    protected Module(String name, String description, Category category) {
        this.name = name; this.description = description; this.category = category;
    }

    protected static MinecraftClient mc() { return MinecraftClient.getInstance(); }
    protected <S extends Setting<?>> S add(S s) { settings.add(s); return s; }
    protected <S extends Setting<?>> S add(String tab, String desc, S s) { s.tab = tab; s.desc = desc; settings.add(s); return s; }

    public boolean alwaysOn() { return false; }
    /** True if clicking the card was handled by the module itself. */
    public boolean openDirectly() { return false; }
    public void toggle() { setEnabled(!enabled); }
    public void setEnabled(boolean e) {
        if (e == enabled) return;
        enabled = e;
        if (e) onEnable(); else onDisable();
    }

    public void resetSettings() { for (Setting<?> s : settings) s.reset(); }

    public void onEnable() {}
    public void onDisable() {}
    public void onTick() {}
    /** Every rendered frame, even when the HUD is hidden. */
    public void onFrame(float dt) {}
    public void onHud(DrawContext c, float delta) {}
}
