package dev.virtualclient.mixin;

import dev.virtualclient.module.Modules;
import net.minecraft.client.option.GameOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameOptions.class)
public class GameOptionsMixin {
    @Inject(method = "write", at = @At("HEAD"))
    private void vc$saveStart(CallbackInfo ci) { Modules.Fullbright.saving = true; }

    @Inject(method = "write", at = @At("RETURN"))
    private void vc$saveEnd(CallbackInfo ci) { Modules.Fullbright.saving = false; }
}
