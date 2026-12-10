package com.geckolib.platform;

import com.geckolib.GeckoLibConstants;
import com.geckolib.service.GeckoLibClient;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.core.Registry;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;

import java.util.function.Supplier;

/// Fabric service implementation for clientside functionalities
public class GeckoLibClientFabric implements GeckoLibClient {
    /// Helper method for retrieving an (ideally) cached instance of the armor model for a given Item
    ///
    /// If no custom model applies to this item, the `defaultModel` is returned
    @Override
    public <S extends HumanoidRenderState> Model<?> getArmorModelForItem(S renderState, ItemStack stack, EquipmentSlot slot, EquipmentClientInfo.LayerType type, HumanoidModel<S> defaultModel) {
        return defaultModel;
    }

    /// Return the dye value for a given ItemStack, or the defaul value if not present.
    ///
    /// This is split off to allow for handling of loader-specific handling for dyed items
    @Override
    public int getDyedItemColor(ItemStack itemStack, int defaultColor) {
        return DyedItemColor.getOrDefault(itemStack, defaultColor);
    }

    /// Register a [SpecialModelRenderer.Unbaked]
    ///
    /// This is mostly just used for GeckoLib's internal item rendering
    @Override
    public <T extends SpecialModelRenderer.Unbaked<?>> Supplier<MapCodec<T>> registerItemRenderer(String id, MapCodec<T> mapCodec) {
        final MapCodec<T> codec = Registry.register(BuiltInClientRegistries.SPECIAL_MODEL_RENDERER_TYPE, GeckoLibConstants.id(id).toString(), mapCodec);

        return () -> codec;
    }
}
