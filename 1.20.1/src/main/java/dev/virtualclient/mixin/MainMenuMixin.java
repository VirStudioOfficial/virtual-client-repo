package dev.virtualclient.mixin;

import dev.virtualclient.menu.MainMenuModule;
import dev.virtualclient.menu.MainMenuScreen;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(MinecraftClient.class)
public class MainMenuMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen vc$mainMenu(Screen screen) {
        MinecraftClient mc = (MinecraftClient) (Object) this;
        boolean title = screen instanceof TitleScreen || (screen == null && mc.world == null);
        return title && MainMenuModule.INSTANCE.enabled ? new MainMenuScreen() : screen;
    }
}
