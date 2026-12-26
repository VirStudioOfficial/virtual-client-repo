package dev.virtualclient.menu;

import dev.virtualclient.module.Module;

public final class MainMenuModule extends Module {
    public static final MainMenuModule INSTANCE = new MainMenuModule();

    private MainMenuModule() {
        super("Main Menu", "Custom title screen with your last view", Category.CLIENT);
        enabled = true;
    }
}
