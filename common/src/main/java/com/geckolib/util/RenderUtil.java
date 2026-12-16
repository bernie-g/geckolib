package com.geckolib.util;

import com.geckolib.animatable.GeoAnimatable;
import com.geckolib.animatable.client.GeoRenderProvider;
import com.geckolib.cache.model.GeoBone;
import com.geckolib.cache.model.GeoLocator;
import com.geckolib.cache.model.GeoQuad;
import com.geckolib.cache.model.cuboid.GeoCube;
import com.geckolib.constant.DataTickets;
import com.geckolib.renderer.*;
import com.geckolib.renderer.base.GeoRenderState;
import com.geckolib.renderer.base.GeoRenderer;
import com.geckolib.renderer.base.RenderPassInfo;
import com.geckolib.renderer.replacing.GeoReplacedEntityRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.mojang.renderpearl.api.textures.GpuTexture;
import it.unimi.dsi.fastutil.ints.IntIntPair;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelRenderState;
import net.minecraft.client.renderer.block.BlockModelResolver;
import net.minecraft.client.renderer.block.model.BlockDisplayContext;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.equipment.Equippable;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.*;
import org.jspecify.annotations.Nullable;

import java.util.List;

/// Helper class for various methods and functions useful while rendering
public final class RenderUtil {
    /// Transform a PoseStack to match a bone's render position.
    ///
    /// Can only be used inside a [RenderPassInfo#renderPosed] call
    public static void transformToBone(PoseStack poseStack, GeoBone bone) {
        final List<GeoBone> boneQueue = new ObjectArrayList<>();
        GeoBone parent = bone;

        boneQueue.add(bone);

        while ((parent = parent.parent()) != null) {
            boneQueue.add(parent);
        }

        for (GeoBone bone2 : boneQueue.reversed()) {
            prepMatrixForBone(poseStack, bone2);
        }

        bone.translateToPivotPoint(poseStack);
    }

	public static void translateAndRotateMatrixForBone(PoseStack poseStack, GeoBone bone) {
        bone.translateToPivotPoint(poseStack);

        float xRot = bone.baseRotX();
        float yRot = bone.baseRotY();
        float zRot = bone.baseRotZ();

        if (bone.frameSnapshot != null) {
            xRot += bone.frameSnapshot.getRotX();
            yRot += bone.frameSnapshot.getRotY();
            zRot += bone.frameSnapshot.getRotZ();
        }

        RenderUtil.optionalRotateZYX(poseStack, zRot, yRot, xRot);
	}

    /// Make the necessarily manipulations of the [PoseStack] to position a bone based on its current snapshot and state
    public static void prepMatrixForBone(PoseStack poseStack, GeoBone bone) {
        prepMatrixForBoneAndUpdateListeners(poseStack, bone, null);
	}

    /// Make the necessarily manipulations of the [PoseStack] to position a bone based on its current snapshot and state
    ///
    /// Additionally update the RenderPassInfo's [RenderPassInfo.BonePositionListener]s, if applicable
    public static void prepMatrixForBoneAndUpdateListeners(PoseStack poseStack, GeoBone bone, @Nullable RenderPassInfo<?> renderPassInfo) {
        if (bone.frameSnapshot != null)
            bone.frameSnapshot.translate(poseStack);

        translateAndRotateMatrixForBone(poseStack, bone);

        if (bone.frameSnapshot != null)
            bone.frameSnapshot.scale(poseStack);

        if (renderPassInfo != null)
            bone.updateBonePositionListeners(poseStack, renderPassInfo);

        bone.translateAwayFromPivotPoint(poseStack);
	}

    /// Convert a [Matrix4fc] pose to a three-dimensional vector position, multiplying it by input values
    /// to allow for inline transformations
    public static Vec3 renderPoseToPosition(Matrix4fc pose, float xScale, float yScale, float zScale) {
        final Vector4f position = pose.transform(new Vector4f(0, 0, 0, 1));

        return new Vec3(position.x() * xScale, position.y() * yScale, position.z() * zScale);
    }

    /// Extract the relative pose of an input matrix from a base matrix
    public static Matrix4f extractPoseFromRoot(Matrix4fc baseMatrix, Matrix4f inputMatrix) {
		inputMatrix = new Matrix4f(inputMatrix);
		
		inputMatrix.invert();
		inputMatrix.mul(baseMatrix);

		return inputMatrix;
	}

    /// Directly translate a Matrix pose by a given position
    public static Matrix4f addPosToMatrix(Matrix4f baseMatrix, Vec3 pos) {
        baseMatrix.m30(baseMatrix.m30() + (float)pos.x)
                .m31(baseMatrix.m31() + (float)pos.y)
                .m32(baseMatrix.m32() + (float)pos.z);

        return baseMatrix;
    }

    /// Extract the local, model, and world positions from the given [RenderPassInfo] and [PoseStack] to provide to
    /// any listening [RenderPassInfo.BonePositionListener]s
    ///
    /// Used for both [GeoBone]s and [GeoLocator]s
    public static void providePositionsToListeners(PoseStack poseStack, RenderPassInfo<?> renderPassInfo, RenderPassInfo.BonePositionListener[] listeners) {
        final Matrix4f bonePose = new Matrix4f(poseStack.last().pose());
        final Matrix4f localPose = RenderUtil.extractPoseFromRoot(bonePose, renderPassInfo.getPreRenderMatrixState());
        final Matrix4f modelPose = RenderUtil.extractPoseFromRoot(bonePose, renderPassInfo.getModelRenderMatrixState());
        final Vec3 position = renderPassInfo.renderState().getGeckolibData(DataTickets.POSITION);
        final Matrix4f worldPose = position == null ? null : RenderUtil.addPosToMatrix(new Matrix4f(localPose), position);
        final Vec3 localPos = RenderUtil.renderPoseToPosition(localPose, 1, 1, 1);
        final Vec3 modelPos = RenderUtil.renderPoseToPosition(modelPose, -16, 16, 16);
        final Vec3 worldPos = worldPose == null ? null : RenderUtil.renderPoseToPosition(worldPose, 1, 1, 1);

        for (RenderPassInfo.BonePositionListener positionListener : listeners) {
            positionListener.accept(worldPos, modelPos, localPos);
        }
    }
	
	/// Translates the provided [PoseStack] to face towards the given [Entity]'s rotation
	///
	/// Usually used for rotating projectiles towards their trajectory, in an [GeoRenderer#preRenderPass] override
	public static void faceRotation(PoseStack poseStack, Entity animatable, float partialTick) {
		poseStack.rotateDegrees(Axis.YP, Mth.lerp(partialTick, animatable.yRotO, animatable.getYRot()) - 90);
		poseStack.rotateDegrees(Axis.ZP, Mth.lerp(partialTick, animatable.xRotO, animatable.getXRot()));
	}

	/// Add a positional vector to a matrix
	///
	/// This is specifically implemented to act as a translation of an x/y/z coordinate triplet to a render matrix
	public static Matrix4f translateMatrix(Matrix4f matrix, Vector3f vector) {
		return matrix.add(new Matrix4f().m30(vector.x).m31(vector.y).m32(vector.z));
	}
	
	/// Gets the actual dimensions of a texture resource from a given path
	///
	/// @param texture The path of the texture resource to check
	/// @return The dimensions (width x height) of the texture
	public static IntIntPair getTextureDimensions(Identifier texture) {
		GpuTexture gpuTexture = Minecraft.getInstance().getTextureManager().getTexture(texture).textureView().texture();

		return IntIntPair.of(gpuTexture.getWidth(0), gpuTexture.getHeight(0));
	}

	/// If a [GeoCube] is a 2d plane and the [Quad's][GeoQuad] normal is inverted on an intersecting plane,
	/// it can cause issues with shaders and other lighting tasks
	///
	/// This performs a pseudo-ABS function to help resolve some of those issues
	public static void fixInvertedFlatCube(GeoCube cube, Vector3f normal) {
		if (normal.x() < 0 && (cube.size().y() == 0 || cube.size().z() == 0))
			normal.mul(-1, 1, 1);

		if (normal.y() < 0 && (cube.size().x() == 0 || cube.size().z() == 0))
			normal.mul(1, -1, 1);

		if (normal.z() < 0 && (cube.size().x() == 0 || cube.size().y() == 0))
			normal.mul(1, 1, -1);
	}

    /// Rotate a [PoseStack] around a given z/y/x axis, reducing the amount of work performed to the minimal required
    /// for the given values
    public static void optionalRotateZYX(PoseStack poseStack, double z, double y, double x) {
        if (z == 0 && y == 0 && x == 0)
            return;

        final Quaternionf quat = new Quaternionf();

        if (x == 0 && y == 0) {
            quat.rotationZ((float)z);
        }
        else if (x == 0 && z == 0) {
            quat.rotationY((float)y);
        }
        else if (y == 0 && z == 0) {
            quat.rotationX((float)x);
        }
        else {
            quat.rotationZYX((float)z, (float)y, (float)x);
        }

        poseStack.rotate(quat);
    }

    /// Create and populate an [ItemStackRenderState] for a given [ItemStack] for rendering
    ///
    /// Should typically be called during [GeoRenderState] extraction prior to render submission
    public static ItemStackRenderState createRenderStateForItem(ItemStack itemStack, ItemModelResolver itemModelResolver, ItemDisplayContext displayContext) {
        return createRenderStateForItem(itemStack, itemModelResolver, displayContext, null);
    }

    /// Create and populate an [ItemStackRenderState] for a given [ItemStack] and [Entity] context for rendering
    ///
    /// Should typically be called during [GeoRenderState] extraction prior to render submission
    public static ItemStackRenderState createRenderStateForItem(ItemStack stack, ItemModelResolver itemModelResolver, ItemDisplayContext displayContext, @Nullable Entity owner) {
        final ItemStackRenderState renderState = new ItemStackRenderState();

        if (owner instanceof LivingEntity livingEntity) {
            itemModelResolver.updateForLiving(renderState, stack, displayContext, livingEntity);
        }
        else if (owner != null) {
            itemModelResolver.updateForNonLiving(renderState, stack, displayContext, owner);
        }
        else {
            itemModelResolver.updateForTopItem(renderState, stack, displayContext, null, null, 0);
        }

        return renderState;
    }

    /// Create and populate a [BlockModelRenderState] for a given [BlockState] for rendering
    ///
    /// Should typically be called during [GeoRenderState] extraction prior to render submission
    public static BlockModelRenderState createRenderStateForBlock(BlockState blockState, BlockModelResolver blockModelResolver) {
        return createRenderStateForBlock(blockState, blockModelResolver, BlockDisplayContext.create());
    }

    /// Create and populate a [BlockModelRenderState] for a given [BlockState] for rendering
    ///
    /// Should typically be called during [GeoRenderState] extraction prior to render submission
    public static BlockModelRenderState createRenderStateForBlock(BlockState blockState, BlockModelResolver blockModelResolver, BlockDisplayContext displayContext) {
        final BlockModelRenderState renderState = new BlockModelRenderState();

        blockModelResolver.update(renderState, blockState, displayContext);

        return renderState;
    }

	/// Helper method to create the glowmask resource location for a given input texture
	public static Identifier getEmissiveResource(Identifier textureLocation) {
		return textureLocation.withPath(path -> path.replace(".png", "_glowmask.png"));
	}

    /// Gets a registered [GeoReplacedEntityRenderer] for a given [Entity] if it has had its renderer replaced
    ///
    /// @param entityType The [EntityType] to retrieve the replaced renderer for
    /// @return The GeckoLib replaced renderer for the given entity, or null if not applicable
    public static @Nullable GeoReplacedEntityRenderer<?, ?, ?> getReplacedEntityRenderer(EntityType<?> entityType) {
        return Minecraft.getInstance().getEntityRenderDispatcher().renderers.get(entityType) instanceof GeoReplacedEntityRenderer<?, ?, ?> replacedEntityRenderer ? replacedEntityRenderer : null;
    }

    /// Gets a registered [GeoItemRenderer] for a given [Item], if applicable
    ///
    /// @param item The item to retrieve the renderer for
    /// @return The GeoItemRenderer instance, or null if not applicable
    public static @Nullable GeoItemRenderer<?> getGeckoLibItemRenderer(Item item) {
        return GeoRenderProvider.of(item).getGeoItemRenderer();
    }

    /// Gets a registered [GeoEntityRenderer] for a given [EntityType], if applicable
    ///
    /// @param entityType The `EntityType` to retrieve the renderer for
    /// @return The `GeoEntityRenderer` instance, or null if not applicable
    public static @Nullable GeoEntityRenderer<?, ?> getGeckoLibEntityRenderer(EntityType<?> entityType) {
        return Minecraft.getInstance().getEntityRenderDispatcher().renderers.get(entityType) instanceof GeoEntityRenderer<?, ?> geoEntityRenderer ? geoEntityRenderer : null;
    }

    /// Gets a registered [GeoBlockRenderer] for a given [BlockEntityType], if applicable
    ///
    /// @param blockEntityType The `BlockEntityType` to retrieve the renderer for
    /// @return The `GeoBlockRenderer` instance, or null if not applicable
    public static @Nullable GeoBlockRenderer<?, ?> getGeckoLibBlockRenderer(BlockEntityType<?> blockEntityType) {
        return Minecraft.getInstance().getBlockEntityRenderDispatcher().renderers.get(blockEntityType) instanceof GeoBlockRenderer<?, ?> geoBlockRenderer ? geoBlockRenderer : null;
    }

    /// Gets a registered [GeoArmorRenderer] for a given [Item], if applicable
    ///
    /// @param item The `Item` to retrieve the renderer for
    /// @return The `GeoArmorRenderer` instance, or null if not applicable
    /// @see #getGeckoLibArmorRenderer(ItemStack, EquipmentSlot)
    @SuppressWarnings({"DataFlowIssue", "ConstantValue"})
    public static @Nullable GeoArmorRenderer<?, ?> getGeckoLibArmorRenderer(Item item) {
        final ItemStack stack = item.getDefaultInstance();
        final Equippable equippable = stack.getOrDefault(DataComponents.EQUIPPABLE, null);

        if (equippable == null)
            return null;

        return getGeckoLibArmorRenderer(stack, equippable.slot());
    }

    /// Gets a registered [GeoArmorRenderer] for a given [ItemStack], if applicable
    ///
    /// @param stack The `ItemStack` to retrieve the renderer for
    /// @param slot The [EquipmentSlot] to retrieve the renderer for
    /// @return The `GeoArmorRenderer` instance, or null if not applicable
    public static @Nullable GeoArmorRenderer<?, ?> getGeckoLibArmorRenderer(ItemStack stack, EquipmentSlot slot) {
        return GeoRenderProvider.of(stack).getGeoArmorRenderer(stack, slot);
    }

    /// Gets a GeoAnimatable instance that has been registered as the replacement renderer for a given [EntityType]
    ///
    /// @param entityType The `EntityType` to retrieve the replaced [GeoAnimatable] for
    /// @return The `GeoAnimatable` instance, or null if one isn't found
    public static @Nullable GeoAnimatable getReplacedAnimatable(EntityType<?> entityType) {
        final GeoReplacedEntityRenderer<?, ?, ?> replacedEntityRenderer = getReplacedEntityRenderer(entityType);

        return replacedEntityRenderer == null ? null : replacedEntityRenderer.getAnimatable();
    }

    private RenderUtil() {}
}
