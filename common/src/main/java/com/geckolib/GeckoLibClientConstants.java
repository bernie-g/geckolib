package com.geckolib;

import com.geckolib.renderer.internal.GeckolibItemSpecialRenderer;
import com.geckolib.service.GeckoLibClient;
import com.geckolib.service.GeckoLibEvents;
import com.google.common.base.Suppliers;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.object.equipment.ElytraModel;
import net.minecraft.client.renderer.entity.ArmorModelSet;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.ServiceLoader;
import java.util.function.Supplier;

/// Holder class for several properties and/or handlers inherent to GeckoLib, specifically for client-side code
public class GeckoLibClientConstants {
    public static final GeckoLibEvents EVENTS = load(GeckoLibEvents.class);
    public static final GeckoLibClient CLIENT_PLATFORM = load(GeckoLibClient.class);

    public static final Supplier<ArmorModelSet<HumanoidModel<?>>> HUMANOID_ARMOR_MODEL = Suppliers.memoize(() -> ArmorModelSet.bake(ModelLayers.PLAYER_ARMOR, Minecraft.getInstance().getEntityModels(), HumanoidModel::new));
    public static final Supplier<ElytraModel> GENERIC_ELYTRA_MODEL = Suppliers.memoize(() -> new ElytraModel(Minecraft.getInstance().getEntityModels().bakeLayer(ModelLayers.ELYTRA)));

    public static final Supplier<MapCodec<GeckolibItemSpecialRenderer.Unbaked<?>>> ITEM_RENDERER = CLIENT_PLATFORM.registerItemRenderer("geckolib", GeckolibItemSpecialRenderer.Unbaked.MAP_CODEC);

    public static void init() {}

    private static <T> T load(Class<T> clazz) {
        return load(clazz, null);
    }

    private static <T> T load(Class<T> clazz, @Nullable Supplier<T> defaultInstance) {
        final T loadedService = ServiceLoader.load(clazz)
                .findFirst()
                .or(defaultInstance == null ? Optional::empty : () -> Optional.of(defaultInstance.get()))
                .orElseThrow(() -> new NullPointerException("Failed to load service for " + clazz.getName()));

        GeckoLibConstants.LOGGER.debug("Loaded {} for service {}", loadedService, clazz);

        return loadedService;
    }
}
