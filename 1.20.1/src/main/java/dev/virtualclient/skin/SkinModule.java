package dev.virtualclient.skin;

import dev.virtualclient.module.Module;
import dev.virtualclient.module.Setting;
import net.minecraft.client.MinecraftClient;

public final class SkinModule extends Module {
    public static final SkinModule INSTANCE = new SkinModule();

    private SkinModule() {
        super("Custom Skin", "Your own skin, shared with other users", Category.CLIENT);
        add("General", "Choose and upload your skin.", new Setting.Button("Skin file", "Open",
                () -> MinecraftClient.getInstance().setScreen(new SkinScreen(MinecraftClient.getInstance().currentScreen))));
        enabled = true;
    }
}
