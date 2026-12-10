package com.geckolib;

import com.geckolib.cache.GeckoLibResources;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent;
import net.neoforged.neoforge.registries.DeferredRegister;

/// Main GeckoLib client entrypoint
@EventBusSubscriber(value = Dist.CLIENT, modid = GeckoLibConstants.MODID)
public final class GeckoLibClient {
    public static final DeferredRegister<MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> SPECIAL_MODEL_RENDERER_REGISTRY = DeferredRegister.create(ClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, GeckoLibConstants.MODID);

    public static void init(IEventBus modBus) {
        SPECIAL_MODEL_RENDERER_REGISTRY.register(modBus);
        GeckoLibClientConstants.init();
    }

    @SubscribeEvent
    public static void registerReloadListeners(final AddClientReloadListenersEvent ev) {
        ev.addListener(GeckoLibResources.RELOAD_LISTENER_ID, new GeckoLibResources());
    }
}
