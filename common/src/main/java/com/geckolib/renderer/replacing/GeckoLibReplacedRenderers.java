package com.geckolib.renderer.replacing;

import com.geckolib.renderer.base.GeoRenderer;
import it.unimi.dsi.fastutil.objects.Object2ObjectOpenHashMap;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.ApiStatus;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/// GeckoLib's public access point for registering and managing [GeoRenderer]s that replace existing non-GeckoLib content
public final class GeckoLibReplacedRenderers {
    private static final Map<Identifier, EntityRendererProvider<?>> ENTITY_RENDERERS = new Object2ObjectOpenHashMap<>();

    /// Register a replacement renderer for an [EntityType]
    ///
    /// This does not outright replace the renderer, for compatibility reasons. Instead, it registers a dynamic replacement that takes place when vanilla
    /// reloads its resources
    ///
    /// This should be called at the same time you would normally register entity renderers
    ///
    /// @return The currently registered render provider for this `EntityType`, or the existing replacement renderer if one has already been registered
    public static <T> EntityRendererProvider<? super T> replaceEntityRenderer(Identifier entityId, @Nullable EntityRendererProvider<? super T> newRenderer) {
        EntityRendererProvider<?> existing = ENTITY_RENDERERS.put(entityId, newRenderer);

        if (existing == null)
            //noinspection NullableProblems
            existing = BuiltInClientRegistries.ENTITY_RENDERER.getValueOrThrow(ResourceKey.create(ClientRegistries.ENTITY_RENDERER, entityId));

        //noinspection unchecked
        return (EntityRendererProvider<? super T>)existing;
    }

    /// @return The [EntityRendererProvider] for the given entity id, or the existing provider if no replacements have been registered
    @ApiStatus.Internal
    public static EntityRendererProvider<?> getRenderProviderFor(Identifier entityId, EntityRendererProvider<?> fallback) {
        return ENTITY_RENDERERS.getOrDefault(entityId, fallback);
    }

    private GeckoLibReplacedRenderers() {}
}
