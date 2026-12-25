package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.GpuSampler;
import com.mojang.renderpearl.api.textures.GpuTextureView;
import java.util.function.Supplier;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureHandle;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureResources;
import net.minecraft.resources.Identifier;

/**
 * A texture whose pixels we rewrite in place (what vanilla's {@code DynamicTexture} was before 26.4). The texture manager
 * does not own it: unregister with {@link #release}, which also closes it.
 */
public final class DynamicTexture implements TextureHandle, AutoCloseable {
	private final NativeImage pixels;
	private final TextureResources resources;

	/** Creates and uploads the GPU texture (nearest, repeating); takes ownership of {@code image}. */
	public DynamicTexture(Supplier<String> label, NativeImage image) {
		pixels = image;
		resources = TextureResources.from2dImage(label, image);
	}

	public NativeImage getPixels() {
		return pixels;
	}

	public void upload() {
		pixels.writeToGpuTexture(RenderSystem.getDevice().createCommandEncoder(), resources.texture());
	}

	public void register(TextureManager textures, Identifier id) {
		textures.registerProvider(id, new ExternalTextureProvider(this, resources::dumpContents));
		textures.getTexture(id); // made now, never lazily in the middle of a render pass
	}

	/** Unregisters {@code id} and closes our texture behind it, if it is one. */
	public static void release(TextureManager textures, Identifier id) {
		TextureHandle handle = textures.getTexture(id);
		textures.release(id);
		if (handle instanceof DynamicTexture texture) {
			texture.close();
		}
	}

	@Override
	public GpuTextureView textureView() {
		return resources.textureView();
	}

	@Override
	public GpuSampler sampler() {
		return resources.sampler();
	}

	@Override
	public void close() {
		resources.close();
		pixels.close();
	}
}
