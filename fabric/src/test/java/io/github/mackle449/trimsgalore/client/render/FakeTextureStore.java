package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** What the GPU would hold: each registered id's pixels, with counts of every call. */
final class FakeTextureStore implements CustomTrimTextureCache.TextureStore {
	final Map<ResourceLocation, int[]> live = new HashMap<>();
	int creates;
	int updates;
	int releases;
	boolean failing;

	@Override
	public void create(ResourceLocation id, NativeImage image) {
		try (image) {
			if (failing) {
				throw new IllegalStateException("no GPU");
			}
			assertTrue(!live.containsKey(id), "created over a live texture " + id);
			int[] pixels = new int[image.getWidth() * image.getHeight()];
			for (int i = 0; i < pixels.length; i++) {
				pixels[i] = PixelImage.abgrToArgb(image.getPixelRGBA(i % image.getWidth(), i / image.getWidth()));
			}
			live.put(id, pixels);
			creates++;
		}
	}

	@Override
	public void update(ResourceLocation id, int[] pixels) {
		assertTrue(live.containsKey(id), "updated a dead texture " + id);
		live.put(id, pixels.clone());
		updates++;
	}

	@Override
	public void release(ResourceLocation id) {
		assertTrue(live.remove(id) != null, "released a dead texture " + id);
		releases++;
	}
}
