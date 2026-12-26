package dev.virtualclient.mixin;

import dev.virtualclient.skin.SkinModule;
import dev.virtualclient.skin.SkinService;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class PlayerSkinMixin {
    private SkinService.Skin vc$custom() {
        if (!SkinModule.INSTANCE.enabled) return null;
        return SkinService.find(((AbstractClientPlayerEntity) (Object) this).getGameProfile().getName());
    }

    @Inject(method = "getSkinTexture", at = @At("RETURN"), cancellable = true)
    private void vc$skin(CallbackInfoReturnable<Identifier> cir) {
        SkinService.Skin s = vc$custom();
        if (s != null) cir.setReturnValue(s.id());
    }

    @Inject(method = "getModel", at = @At("RETURN"), cancellable = true)
    private void vc$model(CallbackInfoReturnable<String> cir) {
        SkinService.Skin s = vc$custom();
        if (s != null) cir.setReturnValue(s.slim() ? "slim" : "default");
    }
}
