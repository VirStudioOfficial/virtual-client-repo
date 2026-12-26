package dev.virtualclient.skin;

import dev.virtualclient.gui.Draw;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.util.tinyfd.TinyFileDialogs;

import java.nio.file.Path;
import java.util.List;

/** Pick a skin PNG; it is uploaded right away. */
public class SkinScreen extends Screen {
    private final Screen parent;
    private Path file;
    private boolean slim;
    private String status = "Choose a 64x64 skin PNG";

    public SkinScreen(Screen parent) {
        super(Text.literal("Skin"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int x = width / 2 - 110, y = height / 2 - 24;
        addDrawableChild(ButtonWidget.builder(Text.literal("Choose skin..."), b -> browse())
                .dimensions(x, y, 220, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal(slim ? "Arms: Slim" : "Arms: Wide"), b -> {
            slim = !slim;
            b.setMessage(Text.literal(slim ? "Arms: Slim" : "Arms: Wide"));
            upload();
        }).dimensions(x, y + 24, 220, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Done"), b -> close())
                .dimensions(x, y + 48, 220, 20).build());
    }

    private void upload() {
        if (file != null) SkinService.upload(file, slim, s -> status = s);
    }

    private boolean browsing;

    /** The system file dialog blocks, so it runs on its own thread to keep the game drawing. */
    private void browse() {
        if (browsing) return;
        browsing = true;
        new Thread(() -> {
            String picked = null;
            try (MemoryStack stack = MemoryStack.stackPush()) {
                PointerBuffer filters = stack.mallocPointer(1);
                filters.put(stack.UTF8("*.png")).flip();
                picked = TinyFileDialogs.tinyfd_openFileDialog("Choose a skin", "", filters, "PNG image", false);
            } finally {
                String result = picked;
                client.execute(() -> {
                    browsing = false;
                    if (result != null) filesDragged(List.of(Path.of(result)));
                });
            }
        }, "skin-file-dialog").start();
    }

    @Override
    public void filesDragged(List<Path> paths) {
        if (paths.isEmpty()) return;
        file = paths.get(0);
        upload();
    }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        c.fill(0, 0, width, height, 0xA0000000);
        int x = width / 2 - 122, y = height / 2 - 56;
        Draw.panel(c, x, y, 244, 112, 8, Draw.BASE2, Draw.LINE);
        Draw.text(c, textRenderer, status, x + 12, y + 12, Draw.TEXT);
        super.render(c, mx, my, delta);
    }

    @Override public boolean shouldPause() { return false; }

    @Override
    public void close() {
        client.setScreen(parent);
    }
}
