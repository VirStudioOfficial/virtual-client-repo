package dev.virtualclient.mixin;

import dev.virtualclient.module.Modules;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.SimpleOption;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SimpleOption.class)
public class SimpleOptionMixin {
    /** Fullbright: report a huge gamma without touching the saved option. */
    @Inject(method = "getValue", at = @At("HEAD"), cancellable = true)
    private void vc$gamma(CallbackInfoReturnable<Object> cir) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && mc.options != null && Modules.FULLBRIGHT.enabled && !Modules.Fullbright.saving && (Object) this == mc.options.getGamma()) {
            cir.setReturnValue(Modules.FULLBRIGHT.level.value);
        }
    }
}
