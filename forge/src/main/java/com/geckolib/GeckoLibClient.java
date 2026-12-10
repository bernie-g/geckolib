package com.geckolib;

import com.geckolib.cache.GeckoLibResources;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.core.registries.ClientRegistries;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RegisterClientReloadListenersEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;

@Mod.EventBusSubscriber(value = Dist.CLIENT, modid = GeckoLibConstants.MODID)
public class GeckoLibClient {
    public static final DeferredRegister<MapCodec<? extends SpecialModelRenderer.Unbaked<?>>> SPECIAL_MODEL_RENDERER_REGISTRY = DeferredRegister.create(ClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, GeckoLibConstants.MODID);

    public static void init(FMLJavaModLoadingContext context) {
        SPECIAL_MODEL_RENDERER_REGISTRY.register(context.getModBusGroup());
        GeckoLibClientConstants.init();
    }

    @SubscribeEvent
    public static void registerReloadListeners(final RegisterClientReloadListenersEvent ev) {
        ev.registerReloadListener(new GeckoLibResources());
    }
}
