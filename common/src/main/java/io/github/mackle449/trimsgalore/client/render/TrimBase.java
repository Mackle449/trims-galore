package io.github.mackle449.trimsgalore.client.render;

import com.mojang.blaze3d.platform.NativeImage;
import io.github.mackle449.trimsgalore.client.render.design.DesignTextureCache;
import io.github.mackle449.trimsgalore.client.render.slime.SlimeShading;
import io.github.mackle449.trimsgalore.trim.Cells;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.IntUnaryOperator;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * One base texture decoded once (a resource PNG, or a drawn design's generated pixels), with what every build derives
 * from it and keeps: the distinct colors and each texel's index into them (so a palette remap is an int lookup), the
 * alpha channel and the per-texel shades. {@link CustomTrimTextureCache} holds these per base until a reload. The
 * arrays handed out are shared: never write to them. Render thread only.
 */
final class TrimBase {
	final int width;
	final int height;
	/** Row-major ARGB. */
	final int[] argb;
	/** The base palette the atlas names for the texture ({@link TrimAtlas}); {@code trim_palette} for designs. */
	final ResourceLocation basePalette;
	/** True for a drawn design's generated base. */
	final boolean generated;

	private CustomTrimTextureCache.AlphaMask alpha;
	/** The distinct colors of {@link #argb}, and each texel's index into them. */
	private int[] colors;
	private int[] colorIndex;
	private Map<Integer, Integer> dustIndices;
	private int[] dustShades;
	private int[] trimShades;
	/** Each texel's own palette shade as twinkling's {@code under} color reads it; filled by the cache. */
	int[] ownShades;

	private TrimBase(int width, int height, int[] argb, ResourceLocation basePalette, boolean generated) {
		this.width = width;
		this.height = height;
		this.argb = argb;
		this.basePalette = basePalette;
		this.generated = generated;
	}

	static TrimBase load(ResourceManager resources, ResourceLocation baseTexture) throws IOException {
		Optional<int[]> design = DesignTextureCache.shared().pixels(baseTexture);
		if (design.isPresent()) {
			// A design's base is in the plain trim_palette grayscale (the vanilla base palette).
			return new TrimBase(Cells.WIDTH, Cells.HEIGHT, design.get().clone(), TrimAtlas.BASE_KEY, true);
		}
		Resource resource = resources.getResourceOrThrow(baseTexture.withPath(p -> "textures/" + p + ".png"));
		try (InputStream in = resource.open(); NativeImage image = NativeImage.read(in)) {
			int width = image.getWidth();
			int height = image.getHeight();
			int[] argb = new int[width * height];
			for (int y = 0; y < height; y++) {
				for (int x = 0; x < width; x++) {
					argb[y * width + x] = PixelImage.abgrToArgb(image.getPixelRGBA(x, y));
				}
			}
			return new TrimBase(width, height, argb, TrimAtlas.paletteKey(resources, baseTexture), false);
		}
	}

	CustomTrimTextureCache.AlphaMask alpha() {
		if (alpha == null) {
			int[] out = new int[argb.length];
			for (int i = 0; i < out.length; i++) {
				out[i] = argb[i] >>> 24;
			}
			alpha = new CustomTrimTextureCache.AlphaMask(width, height, out);
		}
		return alpha;
	}

	/** Vanilla's palette mapping of every texel: applied once per distinct color, as it only reads the color. */
	int[] remap(int[] from, TrimPalette to) {
		if (colors == null) {
			indexColors();
		}
		IntUnaryOperator mapping = TrimPixelMapper.mapping(from, to);
		int[] mapped = TrimPixelMapper.mapPixels(colors, mapping);
		int[] out = new int[argb.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = mapped[colorIndex[i]];
		}
		return out;
	}

	/** The dust icon in {@code palette} ({@link DustIconMapper}, its shade ranking kept). */
	int[] dustRemap(TrimPalette palette) {
		if (dustIndices == null) {
			dustIndices = DustIconMapper.shadeIndices(argb);
		}
		return DustIconMapper.remap(argb, dustIndices, palette);
	}

	/** Slime's own shades of a dust icon. */
	int[] dustShades() {
		if (dustShades == null) {
			dustShades = SlimeShading.dustShades(argb);
		}
		return dustShades;
	}

	/** Slime's own shades of a trim texture drawn in {@code palette}, which must be this base's {@link #basePalette}. */
	int[] trimShades(int[] palette) {
		if (trimShades == null) {
			trimShades = SlimeShading.trimShades(argb, palette);
		}
		return trimShades;
	}

	private void indexColors() {
		Map<Integer, Integer> seen = new HashMap<>();
		int[] index = new int[argb.length];
		for (int i = 0; i < argb.length; i++) {
			index[i] = seen.computeIfAbsent(argb[i], c -> seen.size());
		}
		int[] distinct = new int[seen.size()];
		seen.forEach((color, i) -> distinct[i] = color);
		colorIndex = index;
		colors = distinct;
	}
}
