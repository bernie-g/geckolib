package com.geckolib;

import com.geckolib.network.GeckoLibNetworkingForge;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.registries.DeferredRegister;

@Mod(GeckoLibConstants.MODID)
public final class GeckoLib {
    public static final DeferredRegister<DataComponentType<?>> DATA_COMPONENTS_REGISTER = DeferredRegister.create(BuiltInRegistries.DATA_COMPONENT_TYPE.key(), GeckoLibConstants.MODID);

    public GeckoLib(FMLJavaModLoadingContext context) {
        DATA_COMPONENTS_REGISTER.register(context.getModBusGroup());
        GeckoLibConstants.init();
        GeckoLibNetworkingForge.init();

        if (FMLEnvironment.dist == Dist.CLIENT)
            GeckoLibClient.init(context);
    }
}
