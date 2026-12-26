package dev.virtualclient.update;

import dev.virtualclient.gui.Draw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public class UpdateScreen extends Screen {
    private final Screen parent;
    private ButtonWidget action;

    public UpdateScreen(Screen parent) {
        super(Text.literal("Updates"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 110, y = height / 2 - 8;
        action = addDrawableChild(ButtonWidget.builder(Text.literal("Check again"), b -> {
            if (Updater.state == Updater.State.AVAILABLE) Updater.install();
            else Updater.check();
        }).dimensions(x, y, 220, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(x, y + 24, 220, 20).build());
    }

    @Override
    public void tick() {
        var s = Updater.state;
        action.setMessage(Text.literal(s == Updater.State.AVAILABLE ? "Download and install" : "Check again"));
        action.active = s != Updater.State.CHECKING && s != Updater.State.DOWNLOADING && s != Updater.State.READY;
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fill(0, 0, width, height, 0xA0000000);
        int x = width / 2 - 122, y = height / 2 - 56;
        Draw.panel(c, x, y, 244, 104, 8, Draw.BASE2, Draw.LINE);
        Draw.text(c, textRenderer, "Installed: " + Updater.current(), x + 12, y + 12, Draw.MUTED);
        Draw.text(c, textRenderer, Draw.trim(textRenderer, Updater.message, 220), x + 12, y + 28, Draw.TEXT);
        super.render(c, mx, my, delta);
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
