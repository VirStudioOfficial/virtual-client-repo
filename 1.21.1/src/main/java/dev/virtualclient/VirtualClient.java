package dev.virtualclient;

import dev.virtualclient.gui.ClickGui;
import dev.virtualclient.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.minecraft.util.ActionResult;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public class VirtualClient implements ClientModInitializer {
    public static final Logger LOGGER = LoggerFactory.getLogger("virtualclient");
    public static KeyBinding guiKey, zoomKey;

    @Override
    public void onInitializeClient() {
        guiKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.virtualclient.gui", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.virtualclient"));
        zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.virtualclient.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.virtualclient"));

        ModuleManager.init();

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (guiKey.wasPressed()) if (mc.currentScreen == null) mc.setScreen(new ClickGui());
            if (mc.player != null) ModuleManager.tick();
        });
        HudRenderCallback.EVENT.register((ctx, tick) -> ModuleManager.hud(ctx, tick.getTickDelta(false)));
        AttackEntityCallback.EVENT.register((player, world, hand, entity, hit) -> {
            if (world.isClient) dev.virtualclient.module.Modules.Stats.onAttack(player, entity);
            return ActionResult.PASS;
        });
        WorldRenderEvents.END.register(ctx -> dev.virtualclient.module.Modules.MOTIONBLUR.render());
        // vanilla title screen: a way back to the Virtual Client menu
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!(screen instanceof net.minecraft.client.gui.screen.TitleScreen)) return;
            Screens.getButtons(screen).add(net.minecraft.client.gui.widget.ButtonWidget.builder(
                    net.minecraft.text.Text.literal("Virtual Client menu"), b -> {
                        dev.virtualclient.menu.MainMenuModule.INSTANCE.setEnabled(true);
                        ModuleManager.save();
                        mc.setScreen(new net.minecraft.client.gui.screen.TitleScreen());
                    }).dimensions(6, 6, 110, 20).build());
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(mc -> ModuleManager.save());
    }
}
