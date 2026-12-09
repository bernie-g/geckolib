package com.geckolib.mixin.client;

import com.geckolib.renderer.texture.GeckoLibAnimatedTexture;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/// Injection into TextureManager's access point for runtime-derived textures to allow GeckoLib to swap them out with [GeckoLibAnimatedTexture]
/// for animated texture purposes
@Mixin(value = TextureManager.class, priority = 2000)
public abstract class TextureManagerMixin {
	@Shadow
	@Final
	private ResourceManager resourceManager;

	@WrapOperation(method = "getTexture", at = @At(value = "INVOKE", target = "Ljava/util/Map;computeIfAbsent(Ljava/lang/Object;Ljava/util/function/Function;)Ljava/lang/Object;"))
	public <K, V> V geckolib$wrapTextureCompute(Map<K, V> map, K path, Function<? super K, ? extends V> mappingFunction, Operation<V> original) {
		final ResourceManager resourceManager = this.resourceManager;

		return original.call(map, path, (Function<K, V>)k -> {
            @SuppressWarnings({"resource", "unchecked"})
			final V geckolibEntry = (V)geckolib$wrapManagerEntry((Identifier)path, resourceManager);

            return geckolibEntry != null ? geckolibEntry : mappingFunction.apply(k);
        });
	}

	@Unique
	private static TextureManager.@Nullable Entry<GeckoLibAnimatedTexture.AnimatedTextureContents, GeckoLibAnimatedTexture.AnimatedTextureHandle> geckolib$wrapManagerEntry(
			Identifier path, ResourceManager resourceManager) {
		final Optional<Resource> resource = resourceManager.getResource(path);

		if (resource.isEmpty())
			return null;

		final ResourceMetadata resourceMeta;

		try {
			resourceMeta = resource.get().metadata();
		}
		catch (IOException ignored) {
			return null;
		}

		final Optional<AnimationMetadataSection> animMeta;

		try {
			animMeta = resourceMeta.getSection(AnimationMetadataSection.TYPE);

			if (animMeta.isPresent())
				return new TextureManager.Entry<>(path, new GeckoLibAnimatedTexture.Provider(resourceMeta), null);
		}
		catch (Exception ignored) {}

		return null;
	}
}
