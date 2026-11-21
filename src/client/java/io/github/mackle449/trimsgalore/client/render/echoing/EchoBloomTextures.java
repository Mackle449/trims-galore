package io.github.mackle449.trimsgalore.client.render.echoing;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.CustomTrimTextureCache;
import io.github.mackle449.trimsgalore.client.render.IdPool;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.function.IntPredicate;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;

/**
 * Per-wearer Echoing overlay textures (specks plus that wearer's blooms), one per (entity, trim base texture,
 * palette). Only blooming wearers get one; it is repainted while blooming (every quarter tick, the ring moves 0.19
 * texel, and whenever its blooms change) and released once the wearer stops blooming or is no longer drawn. Ids come from an {@link IdPool} so
 * the per-id render types stay bounded. Render thread only.
 */
final class EchoBloomTextures {
	/** Slots not drawn for this many ticks are released. */
	private static final double UNUSED_TICKS = 20;
	/** Repaints per tick at most. */
	private static final int PAINTS_PER_TICK = 4;

	private record Key(int entity, Identifier base, TrimPalette palette, EchoingAnimation animation, EchoBlooms.Timing timing) {
	}

	private static final class Slot {
		private final Identifier id;
		private final int poolId;
		private final DynamicTexture texture;
		private long paintedStep = Long.MIN_VALUE;
		private int paintedFrame = -1;
		private List<EchoBlooms.Bloom> paintedBlooms = List.of();
		private double lastUsed;

		private Slot(Identifier id, int poolId, DynamicTexture texture) {
			this.id = id;
			this.poolId = poolId;
			this.texture = texture;
		}
	}

	private final Map<Key, Slot> slots = new HashMap<>();
	private final IdPool ids = new IdPool();

	/**
	 * The wearer's overlay texture for this frame, painted from {@code blooms} at time {@code t}: specks plus blooms over
	 * {@code alpha}'s trim pixels. The returned entry has identity UVs.
	 */
	CustomTrimTextureCache.Entry texture(TextureManager textures, int entity, Identifier base, TrimPalette palette,
		EchoingAnimation animation, CustomTrimTextureCache.AlphaMask alpha, int frame, double t, List<EchoBlooms.Bloom> blooms,
		EchoBlooms.Timing timing) {
		// The timing is part of the key: two pieces with different bloom speed or life never share a slot.
		Slot slot = slots.computeIfAbsent(new Key(entity, base, palette, animation, timing), k -> create(textures, alpha));
		long step = (long) Math.floor(t * PAINTS_PER_TICK);
		// Repaint on a new quarter tick, sculk frame or bloom (a bloom added within the same step must show at once).
		if (step != slot.paintedStep || frame != slot.paintedFrame || !blooms.equals(slot.paintedBlooms)) {
			int w = alpha.width();
			int h = alpha.height();
			int[] pixels = EchoingShading.paintOverlay(alpha.alpha(), w, h, EchoingShading.shades(palette), animation, frame,
				(x, y) -> EchoBlooms.field(blooms, x, y, w, h, t, timing), timing.bloomShade());
			NativeImage image = slot.texture.getPixels();
			for (int y = 0; y < h; y++) {
				for (int x = 0; x < w; x++) {
					image.setPixel(x, y, pixels[y * w + x]);
				}
			}
			slot.texture.upload();
			slot.paintedStep = step;
			slot.paintedFrame = frame;
			slot.paintedBlooms = List.copyOf(blooms);
		}
		slot.lastUsed = t;
		return new CustomTrimTextureCache.Entry(slot.id, (long) alpha.width() * alpha.height() * 4);
	}

	private Slot create(TextureManager textures, CustomTrimTextureCache.AlphaMask alpha) {
		int poolId = ids.acquire();
		Identifier id = TrimsGalore.id("echo_bloom/" + poolId);
		DynamicTexture texture = new DynamicTexture(id::toString, alpha.width(), alpha.height(), false);
		textures.register(id, texture);
		return new Slot(id, poolId, texture);
	}

	/** Releases slots whose wearer stopped blooming ({@code blooming} false) or that were not drawn recently. */
	void prune(TextureManager textures, double t, IntPredicate blooming) {
		Iterator<Map.Entry<Key, Slot>> it = slots.entrySet().iterator();
		while (it.hasNext()) {
			Map.Entry<Key, Slot> e = it.next();
			Slot slot = e.getValue();
			if (!blooming.test(e.getKey().entity()) || Math.abs(t - slot.lastUsed) > UNUSED_TICKS) {
				release(textures, slot);
				it.remove();
			}
		}
	}

	/** Releases every slot (resource reload, disconnect). */
	void clear(TextureManager textures) {
		slots.values().forEach(slot -> release(textures, slot));
		slots.clear();
	}

	/** Live per-wearer textures (for tests). */
	int size() {
		return slots.size();
	}

	private void release(TextureManager textures, Slot slot) {
		textures.release(slot.id);
		ids.release(slot.poolId);
	}
}
