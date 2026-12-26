package dev.virtualclient.menu;

import dev.virtualclient.gui.Draw;
import dev.virtualclient.skin.SkinModule;
import dev.virtualclient.skin.SkinService;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.EntityModelLayers;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

import java.util.ArrayList;
import java.util.List;

public class MainMenuScreen extends Screen {
    private record Btn(int x, int y, int w, int h, Runnable action) {}
    private final List<Btn> buttons = new ArrayList<>();
    private WorldScene scene;
    private WorldScene.Spot spot;

    public MainMenuScreen() { super(Text.literal("Virtual Client")); }

    @Override
    protected void init() {
        if (scene == null) scene = WorldScene.load();
    }

    @Override
    public void removed() {
        if (scene != null) scene.close();
        scene = null;
    }

    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    public void render(DrawContext c, int mx, int my, float delta) {
        if (scene != null) {
            c.fillGradient(0, 0, width, height, scene.sky, 0xFFC4D8F0);
            c.draw();
            spot = scene.draw(width, height);
        } else {
            spot = null;
            renderPanoramaBackground(c, delta);
        }
        c.draw(() -> foreground(c, mx, my));
    }

    private void foreground(DrawContext c, int mx, int my) {
        buttons.clear();
        c.fillGradient(0, 0, width, 60, 0xB0000000, 0);
        c.fillGradient(0, height - 90, width, height, 0, 0xA0000000);

        Draw.round(c, 12, 10, 3, 22, 1, Draw.accent());
        Draw.text(c, textRenderer, "VIRTUAL", 20, 12, Draw.accentHi());
        Draw.text(c, textRenderer, "CLIENT", 20, 22, Draw.TEXT);

        int right = width - 12;
        right = top(c, right, "Quit", mx, my, client::scheduleStop);
        right = top(c, right, "Vanilla menu", mx, my, () -> {
            MainMenuModule.INSTANCE.setEnabled(false);
            dev.virtualclient.module.ModuleManager.save();
            client.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
        });
        top(c, right, "Options", mx, my, () -> client.setScreen(new OptionsScreen(this, client.options)));

        player(c, mx, my);

        int pw = 150, px = width - pw - 12, py = height - 84;
        Draw.panel(c, px - 6, py - 6, pw + 12, 78, 8, Draw.BASE2, Draw.LINE);
        button(c, px, py, pw, 32, "Singleplayer", mx, my, () -> client.setScreen(new SelectWorldScreen(this)));
        button(c, px, py + 36, pw, 32, "Multiplayer", mx, my, () -> client.setScreen(new MultiplayerScreen(this)));

        String name = client.getSession().getUsername();
        int nw = Draw.width(textRenderer, name) + 34;
        Draw.panel(c, 12, height - 34, nw, 24, 6, Draw.BASE2, Draw.LINE);
        Draw.text(c, textRenderer, name, 38, height - 26, Draw.TEXT);
        SkinTextures s = skin();
        c.drawTexture(s.texture(), 18, height - 30, 16, 16, 8, 8, 8, 8, 64, 64);
    }

    private int top(DrawContext c, int right, String label, int mx, int my, Runnable action) {
        int w = Draw.width(textRenderer, label) + 16;
        button(c, right - w, 12, w, 18, label, mx, my, action);
        return right - w - 6;
    }

    private void button(DrawContext c, int x, int y, int w, int h, String label, int mx, int my, Runnable action) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + h;
        Draw.panel(c, x, y, w, h, 6, hover ? Draw.accent() : Draw.CARD, hover ? Draw.accentHi() : Draw.LINE);
        Draw.text(c, textRenderer, label, x + (w - Draw.width(textRenderer, label)) / 2, y + (h - 8) / 2, Draw.TEXT);
        buttons.add(new Btn(x, y, w, h, action));
    }

    private SkinTextures skin() {
        SkinTextures s = client.getSkinProvider().getSkinTextures(client.getGameProfile());
        return SkinModule.INSTANCE.enabled ? SkinService.apply(client.getSession().getUsername(), s) : s;
    }

    private PlayerEntityModel<LivingEntity> model;
    private boolean modelSlim;

    private PlayerEntityModel<LivingEntity> model(boolean slim) {
        if (model == null || modelSlim != slim) {
            model = new PlayerEntityModel<>(client.getEntityModelLoader()
                    .getModelPart(slim ? EntityModelLayers.PLAYER_SLIM : EntityModelLayers.PLAYER), slim);
            model.setVisible(true);
            modelSlim = slim;
        }
        return model;
    }

    /** The player as a real 3D model with their skin, standing in the scene and turning with the camera. */
    private void player(DrawContext c, int mx, int my) {
        SkinTextures s = skin();
        var m = model(s.model() == SkinTextures.Model.SLIM);
        float ppb = (spot != null ? spot.pixelsPerBlock() : height * 0.254f) * 1.3f; // character is 30% bigger overall
        float feetX = spot != null ? spot.x() : width / 2f;
        float feetY = spot != null ? spot.y() : height - height / 8f;
        float sway = spot != null ? spot.sway() : 0f;

        // pose: the head follows the cursor, the arms hang and breathe a little
        float t = System.currentTimeMillis() % 100_000 / 1000f;
        float lookX = mx - feetX, lookY = my - (feetY - 1.6f * ppb);
        m.head.yaw = Math.max(-0.35f, Math.min(0.35f, -(float) Math.atan(lookX / (4f * ppb))));
        m.head.pitch = Math.max(-0.1f, Math.min(0.1f, (float) Math.atan(lookY / (4f * ppb))));
        m.hat.copyTransform(m.head);
        m.head.xScale = m.head.yScale = m.head.zScale = 0.7f; // smaller head
        m.hat.xScale = m.hat.yScale = m.hat.zScale = 0.7f;
        float breathe = (float) Math.sin(t * 1.5f);
        m.rightArm.roll = 0.16f + 0.03f * breathe;
        m.leftArm.roll = -0.16f - 0.03f * breathe;
        m.rightArm.pitch = 0.03f * breathe;
        m.leftArm.pitch = -0.03f * breathe;
        m.rightSleeve.copyTransform(m.rightArm);
        m.leftSleeve.copyTransform(m.leftArm);

        // soft shadow under the feet
        Draw.round(c, (int) (feetX - ppb * 0.45f), (int) (feetY - ppb * 0.1f), (int) (ppb * 0.9f), (int) (ppb * 0.2f),
                (int) (ppb * 0.1f), 0x50000000);

        c.draw(); // everything before the model is drawn first
        var mats = c.getMatrices();
        mats.push();
        mats.translate(feetX, feetY, 150);
        mats.multiply(RotationAxis.POSITIVE_X.rotationDegrees(-18f)); // same downward tilt as the camera
        mats.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(sway + 22f)); // turns together with the swaying camera
        float f = ppb * 0.9375f * 1.7f; // model was rendering ~0.6x of world scale, compensate
        mats.scale(f, f, -f);
        mats.translate(0, -1.5f, 0); // the model's feet are 1.5 blocks below its origin
        DiffuseLighting.enableGuiDepthLighting();
        client.gameRenderer.getLightmapTextureManager().enable();
        VertexConsumer vc = c.getVertexConsumers().getBuffer(RenderLayer.getEntityTranslucent(s.texture()));
        m.render(mats, vc, LightmapTextureManager.MAX_LIGHT_COORDINATE, OverlayTexture.DEFAULT_UV, 0xFFFFFFFF);
        c.draw();
        client.gameRenderer.getLightmapTextureManager().disable();
        mats.pop();
        RenderSystem.clear(256, false); // so the buttons that follow are never hidden by the model
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button != 0) return false;
        for (Btn b : List.copyOf(buttons)) {
            if (mx < b.x || mx >= b.x + b.w || my < b.y || my >= b.y + b.h) continue;
            client.getSoundManager().play(net.minecraft.client.sound.PositionedSoundInstance.master(
                    net.minecraft.sound.SoundEvents.UI_BUTTON_CLICK, 1.0f));
            b.action.run();
            return true;
        }
        return false;
    }
}
