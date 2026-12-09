package com.geckolib.mixin.client;

import com.geckolib.renderer.layer.builtin.AutoGlowingGeoLayer;
import net.minecraft.client.renderer.pipeline.variant.EntityRenderPipelineVariant;
import net.minecraft.client.renderer.pipeline.variant.VariantValuesList;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/// Inject GeckoLib's custom emissive render pipeline variant
@Mixin(EntityRenderPipelineVariant.class)
public class EntityRenderPipelineVariantMixin {
    @Shadow
    @Final
    private static VariantValuesList<EntityRenderPipelineVariant> VALUES;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void geckolib$injectCustomVariants(CallbackInfo ci) {
        VALUES.add(AutoGlowingGeoLayer.EmissiveRenderType.PIPELINE_VARIANT);
    }
}
