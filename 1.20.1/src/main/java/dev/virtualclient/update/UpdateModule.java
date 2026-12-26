package dev.virtualclient.update;

import dev.virtualclient.module.Module;

public final class UpdateModule extends Module {
    public static final UpdateModule INSTANCE = new UpdateModule();

    private UpdateModule() { super("Updates", "Check GitHub for a new version", Category.CLIENT); }

    @Override public boolean alwaysOn() { return true; }

    @Override
    public boolean openDirectly() {
        mc().setScreen(new UpdateScreen(mc().currentScreen));
        Updater.check();
        return true;
    }
}
