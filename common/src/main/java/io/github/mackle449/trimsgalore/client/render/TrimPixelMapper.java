package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;
import net.minecraft.util.ARGB;

/**
 * Pure pixel mapping for trim textures (no GL, no NativeImage).
 *
 * <p>Colour convention: everything here is ARGB. That is what {@link TrimPalette}, {@link Palette},
 * {@code PalettedPermutations} and {@code NativeImage.getPixel/getPixels/mappedCopy} all use at their public
 * surface (NativeImage converts from its internal ABGR itself), so no conversion happens in our code.
 * Vanilla semantics kept as-is: alpha-0 pixels and colours not in the base palette are left unchanged.
 */
public final class TrimPixelMapper {
	private TrimPixelMapper() {
	}

	public static Palette toPalette(TrimPalette palette) {
		return Palette.of(palette.colors().stream().mapToInt(Integer::intValue).toArray());
	}

	/**
	 * Vanilla mapping from the texture's base palette to the custom target palette, as 1.21.11's
	 * {@code PalettedPermutations} builds it (and 26.3's {@code PaletteMapping}).
	 */
	public static IntUnaryOperator mapping(Palette basePalette, TrimPalette target) {
		Palette to = toPalette(target);
		if (to.size() != basePalette.size()) {
			throw new IllegalArgumentException("Palette mapping has different sizes: " + basePalette.size() + " != " + to.size());
		}
		Map<Integer, Integer> colors = new HashMap<>();
		for (int i = 0; i < basePalette.size(); i++) {
			int key = basePalette.get(i);
			if (ARGB.alpha(key) != 0) {
				colors.put(ARGB.opaque(key), to.get(i));
			}
		}
		return pixel -> {
			int alpha = ARGB.alpha(pixel);
			if (alpha == 0) {
				return pixel;
			}
			int rgb = ARGB.opaque(pixel);
			int mapped = colors.getOrDefault(rgb, rgb);
			return ARGB.color(alpha * ARGB.alpha(mapped) / 255, mapped);
		};
	}

	/** Applies the mapping to ARGB pixels, returning a new array. */
	public static int[] mapPixels(int[] argbPixels, IntUnaryOperator mapping) {
		int[] out = new int[argbPixels.length];
		for (int i = 0; i < out.length; i++) {
			out[i] = mapping.applyAsInt(argbPixels[i]);
		}
		return out;
	}
}
