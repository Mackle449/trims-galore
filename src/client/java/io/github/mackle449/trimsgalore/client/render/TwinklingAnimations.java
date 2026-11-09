package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.TrimsGalore;
import io.github.mackle449.trimsgalore.client.render.overlay.TwinklingMask;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Loads twinkling sparkle animations ({@link StyleEffect.Twinkling#animation()}) from resource packs into
 * {@link TwinklingMask}s: {@code assets/<ns>/textures/<path>.png}, a vertical strip of square frames whose
 * intensity is red * alpha / 255 (so both a grayscale strip and a white strip with alpha work), with the frame time
 * and the cross-fade flag from the vanilla {@code .mcmeta} {@code animation.frametime} (default 1) and
 * {@code animation.interpolate} (default false); other animation fields are ignored.
 *
 * <p>The default animation is loaded on every resource reload; animations other styles name are loaded on first
 * use. Both are dropped on reload. A missing or malformed animation is logged once and draws no overlay.
 * Render thread only.
 */
public final class TwinklingAnimations {
	private static final Map<Identifier, Optional<TwinklingMask>> LOADED = new HashMap<>();

	private TwinklingAnimations() {
	}

	/** The mask for an animation id, loading it on first use. */
	public static synchronized Optional<TwinklingMask> get(Identifier animation) {
		Optional<TwinklingMask> known = LOADED.get(animation);
		if (known == null) {
			known = load(Minecraft.getInstance().getResourceManager(), animation);
			LOADED.put(animation, known);
		}
		return known;
	}

	/** Called on resource reload: forgets every loaded animation and loads the default one from the new packs. */
	public static synchronized void reload(ResourceManager resources) {
		LOADED.clear();
		LOADED.put(StyleEffect.Twinkling.DEFAULT_ANIMATION, load(resources, StyleEffect.Twinkling.DEFAULT_ANIMATION));
	}

	private static Optional<TwinklingMask> load(ResourceManager resources, Identifier animation) {
		Identifier file = animation.withPath(p -> "textures/" + p + ".png");
		try {
			Resource resource = resources.getResourceOrThrow(file);
			Optional<AnimationMetadataSection> meta = resource.metadata().getSection(AnimationMetadataSection.TYPE);
			int frameTime = meta.map(AnimationMetadataSection::defaultFrameTime).orElse(1);
			boolean interpolate = meta.map(AnimationMetadataSection::interpolatedFrames).orElse(false);
			try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
				int width = image.getWidth();
				int height = image.getHeight();
				int[] intensity = new int[width * height];
				for (int y = 0; y < height; y++) {
					for (int x = 0; x < width; x++) {
						int argb = image.getPixel(x, y);
						intensity[y * width + x] = ((argb >> 16) & 0xFF) * (argb >>> 24) / 255;
					}
				}
				return Optional.of(TwinklingMask.fromStrip(animation.toString(), width, height, intensity, Math.max(1, frameTime), interpolate));
			}
		} catch (IOException | RuntimeException e) {
			TrimsGalore.LOGGER.error("Cannot load twinkling animation {} ({}); twinkling draws no sparkles", animation, file, e);
			return Optional.empty();
		}
	}
}
