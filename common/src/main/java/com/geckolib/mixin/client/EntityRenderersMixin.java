package com.geckolib.mixin.client;

import com.geckolib.renderer.replacing.GeoReplacedEntityRenderer;
import com.geckolib.renderer.replacing.GeckoLibReplacedRenderers;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderers;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/// Inject replacement renderers for [GeoReplacedEntityRenderer]s
@Mixin(EntityRenderers.class)
public class EntityRenderersMixin {
    @WrapOperation(method = "createEntityRenderers", at = @At(value = "INVOKE", target = "Lnet/minecraft/core/Registry;getValue(Lnet/minecraft/resources/ResourceKey;)Ljava/lang/Object;"))
    private static @Nullable Object geckolib$wrapEntityRenderProvider(Registry<EntityRendererProvider<?>> instance, @Nullable ResourceKey<EntityRendererProvider<?>> resourceKey,
                                                                                 Operation<@Nullable EntityRendererProvider<?>> original) {
        final EntityRendererProvider<?> existing = original.call(instance, resourceKey);

        if (resourceKey == null || existing == null)
            return existing;

        return GeckoLibReplacedRenderers.replaceEntityRenderer(resourceKey.identifier(), existing);
    }
}
