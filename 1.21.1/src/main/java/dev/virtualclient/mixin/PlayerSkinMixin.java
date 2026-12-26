package dev.virtualclient.mixin;

import dev.virtualclient.skin.SkinModule;
import dev.virtualclient.skin.SkinService;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public class PlayerSkinMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void vc$skin(CallbackInfoReturnable<SkinTextures> cir) {
        if (!SkinModule.INSTANCE.enabled) return;
        String name = ((AbstractClientPlayerEntity) (Object) this).getGameProfile().getName();
        cir.setReturnValue(SkinService.apply(name, cir.getReturnValue()));
    }
}
