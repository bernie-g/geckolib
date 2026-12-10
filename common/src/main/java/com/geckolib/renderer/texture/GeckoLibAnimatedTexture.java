package com.geckolib.renderer.texture;

import com.geckolib.GeckoLibConstants;
import com.mojang.blaze3d.buffers.Std140Builder;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import com.mojang.renderpearl.api.commands.CommandEncoder;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.device.GpuDevice;
import com.mojang.renderpearl.api.textures.*;
import it.unimi.dsi.fastutil.ints.*;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;
import net.minecraft.client.renderer.RenderPassLayouts;
import net.minecraft.client.renderer.pipeline.RenderPipelines;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureContents;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureProvider;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceMetadata;
import org.apache.commons.lang3.mutable.MutableInt;
import org.joml.Matrix4f;
import org.jspecify.annotations.Nullable;
import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntUnaryOperator;
import java.util.stream.IntStream;

/// GeckoLib's custom universal animated texture handler
public final class GeckoLibAnimatedTexture {
    private static final List<AnimatedTextureHandle> ANIMATED_TEXTURES = new ObjectArrayList<>();

    public static void tick() {
        synchronized (ANIMATED_TEXTURES) {
            final CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();

            for (AnimatedTextureHandle handle : ANIMATED_TEXTURES) {
                handle.tick(encoder);
            }
        }
    }

    private record Resources(AnimationFrame[] animationFrames, GpuSampler sampler, MutableInt subframeCounter, MutableInt frameCounter) implements AnimatedTextureHandle {
        Resources(AnimationFrame[] frames, GpuSampler sampler) {
            this(frames, sampler, new MutableInt(), new MutableInt());
        }
    }

    private record InterpolatedResources(Identifier id, FrameTexture scratchFrame, AnimationFrame[] animationFrames, GpuBuffer uboBuffer, GpuSampler sampler,
                                         MutableInt subframeCounter, MutableInt frameCounter) implements AnimatedTextureHandle {
        private static InterpolatedResources create(Identifier id, AnimationFrame[] frames, FrameSize frameSize, GpuSampler sampler) {
            final GpuDevice gpuDevice = RenderSystem.getDevice();
            final int flags = GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
            final GpuTexture scratchTexture = gpuDevice.createTexture(() -> id + " interpolation", flags, GpuFormat.RGBA8_UNORM, frameSize.width(), frameSize.height(), 1, 1);
            final ByteBuffer uboBuffer = MemoryUtil.memAlloc(SpriteContents.UBO_SIZE);
            final GpuBuffer ubo;

            try {
                Std140Builder.intoBuffer(MemoryUtil.memSlice(uboBuffer))
                        .putMat4f(new Matrix4f().ortho2D(0, frameSize.width(), 0, frameSize.height()))
                        .putMat4f(new Matrix4f().scale(frameSize.width(), frameSize.height(), 1))
                        .putFloat(0)
                        .putFloat(0)
                        .putInt(0);
                ubo = gpuDevice.createBuffer(() -> id + " interpolation info", GpuBuffer.USAGE_UNIFORM, uboBuffer);
            }
            finally {
                MemoryUtil.memFree(uboBuffer);
            }

            final InterpolatedResources resource = new InterpolatedResources(id, new FrameTexture(scratchTexture, gpuDevice.createTextureView(scratchTexture)), frames,
                                                                             ubo, sampler, new MutableInt(), new MutableInt());

            resource.uploadInterpolatedFrame(RenderSystem.getDevice().createCommandEncoder(), true);

            return resource;
        }


        @Override
        public void tick(CommandEncoder encoder) {
            AnimatedTextureHandle.super.tick(encoder);
            uploadInterpolatedFrame(encoder, false);
        }

        @Override
        public GpuTextureView textureView() {
            return this.scratchFrame.view;
        }

        private void uploadInterpolatedFrame(CommandEncoder encoder, boolean initialUpload) {
            final int frame = this.frameCounter.intValue();
            final AnimationFrame currentFrame = this.animationFrames[frame];
            final AnimationFrame nextFrame = this.animationFrames[(frame + 1) % this.animationFrames.length];

            if (!initialUpload && currentFrame.frameTexture == nextFrame.frameTexture && this.subframeCounter.intValue() > 0)
                return;

            final int progress = (int)(this.subframeCounter.intValue() / (float)currentFrame.time() * 1000);
            final GpuSampler sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST, false);

            try (RenderPass pass = encoder.createRenderPass(() -> "GeckoLib interpolation " + this.id, RenderPassLayouts.COLOR_ONLY, this.scratchFrame.view)) {
                RenderSystem.bindDefaultUniforms(pass);
                pass.setPipeline(RenderSystem.getCompiledPipeline(RenderPipelines.ANIMATE_SPRITE_INTERPOLATE, pass.activeSubpass()));
                pass.setUniform("CurrentSprite", currentFrame.frameTexture.view, sampler);
                pass.setUniform("NextSprite", nextFrame.frameTexture.view, sampler);
                pass.setUniform("SpriteAnimationInfo", this.uboBuffer.slice(0, SpriteContents.UBO_SIZE));
                pass.draw(6, 1, progress << 3, 0);
            }
        }

        @Override
        public void close() {
            AnimatedTextureHandle.super.close();
            this.scratchFrame.close();
            this.uboBuffer.close();
        }

        @Override
        public void writeDebugImageFiles(Identifier path, Path directory) {
            AnimatedTextureHandle.super.writeDebugImageFiles(path, directory);

            final String dumpFileName = path.toDebugFileName();

            if ((this.scratchFrame.texture.usage() & GpuTexture.USAGE_COPY_SRC) != 0)
                TextureUtil.writeAsPNG(directory, dumpFileName + "_interpolation", this.scratchFrame.texture, 0, IntUnaryOperator.identity());
        }
    }

    //<editor-fold defaultstate="collapsed" desc="<Deserialization>">
    public record AnimationFrame(int time, FrameTexture frameTexture) {}
    public record FrameTexture(GpuTexture texture, GpuTextureView view) implements AutoCloseable {
        @Override
        public void close() {
            this.texture.close();
            this.view.close();
        }
    }

    public sealed interface AnimatedTextureHandle extends TextureHandle permits Resources, InterpolatedResources {
        AnimationFrame[] animationFrames();
        MutableInt subframeCounter();
        MutableInt frameCounter();

        default void tick(CommandEncoder encoder) {
            final int subFrame = subframeCounter().incrementAndGet();
            final int frame = frameCounter().intValue();
            final int totalFrames = animationFrames().length;
            final AnimationFrame frameMeta = animationFrames()[frame % totalFrames];

            if (subFrame < frameMeta.time())
                return;

            frameCounter().setValue((frame + 1) % totalFrames);
            subframeCounter().setValue(0);
        }

        @Override
        default GpuTextureView textureView() {
            return animationFrames()[frameCounter().intValue() % animationFrames().length].frameTexture.view;
        }

        default void close() {
            for (AnimationFrame frame : animationFrames()) {
                frame.frameTexture.close();
            }
        }

        default void writeDebugImageFiles(Identifier path, Path directory) {
            final String dumpFileName = path.toDebugFileName();
            final AnimationFrame[] frames = animationFrames();
            final Set<FrameTexture> dumpedTextures = new ReferenceOpenHashSet<>(frames.length);

            for (int i = 0; i < frames.length; i++) {
                final FrameTexture frameTexture = frames[i].frameTexture;

                if (!dumpedTextures.add(frameTexture))
                    continue;

                if ((frameTexture.texture.usage() & GpuTexture.USAGE_COPY_SRC) != 0)
                    TextureUtil.writeAsPNG(directory, dumpFileName + "_frame_sequence_" + i, frameTexture.texture, 0, IntUnaryOperator.identity());
            }
        }

        static AnimatedTextureHandle fromSpriteSheet(Identifier id, NativeImage spriteSheet, @Nullable AnimationMetadataSection animationMeta, GpuSampler sampler) {
            FrameSize frameSize = animationMeta == null ? null : animationMeta.calculateFrameSize(spriteSheet.getWidth(), spriteSheet.getHeight());
            List<IntIntPair> animationKeyframes = animationMeta == null ? List.of() : collectAnimationFrames(id, animationMeta, frameSize, spriteSheet.getWidth(), spriteSheet.getHeight());

            if (animationKeyframes.isEmpty()) {
                animationKeyframes = List.of(IntIntPair.of(0, 1));
                frameSize = new FrameSize(spriteSheet.getWidth(), spriteSheet.getHeight());
            }

            final AnimationFrame[] frames = buildAndUploadFrameTextures(id.toString(), animationKeyframes, spriteSheet, frameSize);

            return animationMeta != null && animationMeta.interpolatedFrames() ?
                   InterpolatedResources.create(id, frames, frameSize, sampler) :
                   new Resources(frames, sampler);
        }

        static AnimationFrame[] buildAndUploadFrameTextures(String id, List<IntIntPair> keyframes, NativeImage spriteSheet, FrameSize frameSize) {
            final GpuDevice gpuDevice = RenderSystem.getDevice();
            final CommandEncoder encoder = gpuDevice.createCommandEncoder();
            final GpuBufferSlice stagingBuffer = encoder.transientMemory().uploadStaging(spriteSheet.getPixelBytes(), 1, GpuBuffer.USAGE_COPY_SRC);
            final int frameWidth = frameSize.width();
            final int frameHeight = frameSize.height();
            final int columns = spriteSheet.getWidth() / frameWidth;
            final int rows = spriteSheet.getHeight() / frameHeight;
            final int totalFrames = columns * rows;
            final int flags = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_COPY_SRC | GpuTexture.USAGE_TEXTURE_BINDING;
            final List<AnimationFrame> frames = new ObjectArrayList<>(keyframes.size());
            final Int2ObjectMap<FrameTexture> textureByIndex = new Int2ObjectOpenHashMap<>(totalFrames);

            for (IntIntPair keyframe : keyframes) {
                final int index = keyframe.firstInt();

                if (index >= totalFrames) {
                    continue;
                }

                final FrameTexture texture = textureByIndex.computeIfAbsent(index, _ -> {
                    final GpuTexture gpuTexture = gpuDevice.createTexture(() -> id + " frame " + index, flags,
                                                                       GpuFormat.RGBA8_UNORM, frameWidth, frameHeight, 1, 1);
                    final int pixelX = (index % columns) * frameWidth;
                    final int pixelY = ((index / columns) % rows) * frameHeight;

                    encoder.copyBufferToTexture(stagingBuffer, pixelX, pixelY, spriteSheet.getWidth(), spriteSheet.getHeight(), gpuTexture, 0, 0, frameWidth, frameHeight, 0, 0);

                    return new FrameTexture(gpuTexture, gpuDevice.createTextureView(gpuTexture));
                });

                frames.add(new AnimationFrame(keyframe.secondInt(), texture));
            }

            return frames.toArray(new AnimationFrame[0]);
        }

        static List<IntIntPair> collectAnimationFrames(Identifier id, AnimationMetadataSection animationMeta, FrameSize frameSize, int sheetWidth, int sheetHeight) {
            final int columns = sheetWidth / frameSize.width();
            final int rows = sheetHeight / frameSize.height();
            final int frameCount = columns * rows;
            final int defaultFrameTime = animationMeta.defaultFrameTime();

            return animationMeta.frames().map(metaFrames -> {
                final List<IntIntPair> frames = new ObjectArrayList<>(metaFrames.size());

                for (var metaFrame : metaFrames) {
                    frames.add(IntIntPair.of(metaFrame.index(), metaFrame.timeOr(defaultFrameTime)));
                }

                sanitizeAnimationFrames(frames, id, frameCount);

                return frames;
            }).orElseGet(() -> {
                final List<IntIntPair> frames = new ObjectArrayList<>(frameCount);

                for (int i = 0; i < frameCount; i++) {
                    frames.add(IntIntPair.of(i, defaultFrameTime));
                }

                return frames;
            });
        }

        static void sanitizeAnimationFrames(List<IntIntPair> frames, Identifier id, int totalFrames) {
            final IntSet validFrames = new IntOpenHashSet();
            int index = 0;

            for (Iterator<IntIntPair> iterator = frames.iterator(); iterator.hasNext(); index++) {
                final IntIntPair frame = iterator.next();
                boolean validFrame = true;

                if (frame.secondInt() <= 0) {
                    GeckoLibConstants.LOGGER.warn("Invalid frame duration on sprite {} frame {}: {}", id, index, frame.secondInt());
                    validFrame = false;
                }

                if (frame.firstInt() < 0 || frame.firstInt() >= totalFrames) {
                    GeckoLibConstants.LOGGER.warn("Invalid frame index on sprite {} frame {}: {}", id, index, frame.firstInt());
                    validFrame = false;
                }

                if (validFrame) {
                    validFrames.add(frame.firstInt());
                }
                else {
                    iterator.remove();
                }
            }

            if (validFrames.size() == totalFrames)
                return;

            final int[] unusedFrames = IntStream.range(0, totalFrames).filter(idx -> !validFrames.contains(idx)).toArray();

            if (unusedFrames.length > 0)
                GeckoLibConstants.LOGGER.warn("Unused frames in sprite {}: {}", id, Arrays.toString(unusedFrames));
        }
    }

    public record AnimatedTextureContents(TextureContents vanillaContents, @Nullable AnimationMetadataSection animMeta) implements TextureProvider.IntermediaryResources {
        @Override
        public void close() {
            this.vanillaContents.close();
        }
    }

    public record Provider(AtomicReference<@Nullable ResourceMetadata> initialMetadata) implements TextureProvider<AnimatedTextureContents, AnimatedTextureHandle> {
        public Provider(ResourceMetadata initialMeta) {
            this(new AtomicReference<>(initialMeta));
        }

        @Override
        public AnimatedTextureContents prepareState(ResourceManager resourceManager, Identifier identifier) throws IOException {
            final Resource resource = resourceManager.getResourceOrThrow(identifier);
            ResourceMetadata resourceMeta = this.initialMetadata.getAndSet(null);
            final NativeImage image;

            if (resourceMeta == null)
                resourceMeta = resource.metadata();

            final TextureMetadataSection textureMeta = resourceMeta.getSection(TextureMetadataSection.TYPE).orElse(null);
            final AnimationMetadataSection animMeta = resourceMeta.getSection(AnimationMetadataSection.TYPE).orElse(null);

            try (InputStream stream = resource.open()) {
                image = NativeImage.read(stream);
            }

            return new AnimatedTextureContents(new TextureContents(image, textureMeta), animMeta);
        }

        @Override
        public AnimatedTextureContents missingState() {
            return new AnimatedTextureContents(TextureContents.createMissing(), null);
        }

        @Override
        public AnimatedTextureHandle createTexture(AnimatedTextureContents texture, Identifier identifier) {
            final AddressMode address = texture.vanillaContents.clamp() ? AddressMode.CLAMP_TO_EDGE : AddressMode.REPEAT;
            final FilterMode filter = texture.vanillaContents.blur() ? FilterMode.LINEAR : FilterMode.NEAREST;
            final GpuSampler sampler = RenderSystem.getSamplerCache().getSampler(address, address, filter, filter, false);
            final AnimatedTextureHandle handle = AnimatedTextureHandle.fromSpriteSheet(identifier, texture.vanillaContents.image(), texture.animMeta, sampler);

            synchronized (ANIMATED_TEXTURES) {
                ANIMATED_TEXTURES.add(handle);
            }

            return handle;
        }

        @Override
        public void dumpContents(Identifier identifier, Path path, AnimatedTextureHandle texture) {
            texture.writeDebugImageFiles(identifier, path);
        }

        @Override
        public void releaseTexture(AnimatedTextureHandle texture) {
            synchronized (ANIMATED_TEXTURES) {
                texture.close();
                ANIMATED_TEXTURES.remove(texture);
            }
        }
    }
    //</editor-fold>
}
