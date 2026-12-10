package com.geckolib.platform;

import com.geckolib.service.GeckoLibClient;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.resources.model.EquipmentClientInfo;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;

import java.util.function.Supplier;

/**
 * Forge service implementation for clientside functionalities
 */
public final class GeckoLibClientForge implements GeckoLibClient {
    /**
     * Helper method for retrieving an (ideally) cached instance of the armor model for a given Item
     * <p>
     * If no custom model applies to this item, the {@code defaultModel} is returned
     */
    @Override
    public <S extends HumanoidRenderState> Model<?> getArmorModelForItem(S entityRenderState, ItemStack stack, EquipmentSlot slot, EquipmentClientInfo.LayerType type, HumanoidModel<S> defaultModel) {
        return IClientItemExtensions.of(stack).getGenericArmorModel(entityRenderState, stack, slot, defaultModel);
    }

    /**
     * Return the dye value for a given ItemStack, or the defaul value if not present.
     * <p>
     * This is split off to allow for handling of loader-specific handling for dyed items
     */
    @Override
    public int getDyedItemColor(ItemStack itemStack, int defaultColor) {
        return DyedItemColor.getOrDefault(itemStack, defaultColor);
    }

    /// Register a [SpecialModelRenderer.Unbaked]
    ///
    /// This is mostly just used for GeckoLib's internal item rendering
    @Override
    public <T extends SpecialModelRenderer.Unbaked<?>> Supplier<MapCodec<T>> registerItemRenderer(String id, MapCodec<T> mapCodec) {
        return com.geckolib.GeckoLibClient.SPECIAL_MODEL_RENDERER_REGISTRY.register(id, () -> mapCodec);
    }
}
