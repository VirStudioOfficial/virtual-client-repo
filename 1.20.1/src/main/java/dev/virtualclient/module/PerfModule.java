package dev.virtualclient.module;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.screen.Screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A card that opens another installed mod's own settings screen, found through its Mod Menu entry point. */
public final class PerfModule extends Module {
    private final Object api;

    private PerfModule(String name, Object api) {
        super(name, "Settings of " + name, Category.PERFORMANCE);
        this.api = api;
    }

    @Override public boolean alwaysOn() { return true; }

    @Override
    public boolean openDirectly() {
        try {
            Object factory = Class.forName("com.terraformersmc.modmenu.api.ModMenuApi")
                    .getMethod("getModConfigScreenFactory").invoke(api);
            var create = Arrays.stream(Class.forName("com.terraformersmc.modmenu.api.ConfigScreenFactory").getMethods())
                    .filter(m -> m.getName().equals("create")).findFirst().orElseThrow();
            Object screen = create.invoke(factory, mc().currentScreen);
            if (screen instanceof Screen s) mc().setScreen(s);
        } catch (Throwable t) {
            dev.virtualclient.VirtualClient.LOGGER.error("Could not open the settings of " + name, t);
        }
        return true;
    }

    /** Only mods that are installed and offer a settings screen get a card. */
    static List<Module> detect() {
        String[][] mods = {
                {"entityculling", "Entity Culling"}, {"moreculling", "More Culling"},
                {"sodium", "Sodium"}, {"sodium-extra", "Sodium Extra"}, {"dynamic_fps", "Dynamic FPS"},
                {"immediatelyfast", "ImmediatelyFast"}, {"enhancedblockentities", "Block Entities"},
                {"gnetum", "Gnetum"}, {"ixeris", "Ixeris"}
        };
        List<Module> out = new ArrayList<>();
        if (!FabricLoader.getInstance().isModLoaded("modmenu")) return out;
        for (var e : FabricLoader.getInstance().getEntrypointContainers("modmenu", Object.class)) {
            try {
                String id = e.getProvider().getMetadata().getId();
                for (String[] m : mods)
                    if (m[0].equals(id)) out.add(new PerfModule(m[1], e.getEntrypoint()));
            } catch (Throwable ignored) {}
        }
        return out;
    }
}
