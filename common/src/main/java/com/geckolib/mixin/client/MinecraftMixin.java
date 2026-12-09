package com.geckolib.mixin.client;

import com.geckolib.renderer.texture.GeckoLibAnimatedTexture;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
public class MinecraftMixin {
    /// Tick GeckoLib's animated texture timer to keep animated textures updating
    @Inject(method = "runTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/resources/model/sprite/AtlasManager;tick()V"))
    private void geckolib$tickAnimatedTextures(boolean advanceGameTime, CallbackInfo ci) {
        GeckoLibAnimatedTexture.tick();
    }
}
