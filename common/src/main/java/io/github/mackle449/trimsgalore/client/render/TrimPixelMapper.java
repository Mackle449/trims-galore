package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.HashMap;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/**
 * Pure pixel mapping for trim textures (no GL, no NativeImage).
 *
 * <p>Colour convention: everything here is ARGB. {@code NativeImage} is ABGR on 1.21.1; callers swap at its surface
 * ({@link PixelImage#abgrToArgb}). The mapping is 26.3's {@code PaletteMapping}, which 1.21.1's
 * {@code paletted_permutations} atlas source also follows: alpha-0 pixels and colours not in the base palette are left
 * unchanged.
 */
public final class TrimPixelMapper {
	private TrimPixelMapper() {
	}

	/** Vanilla mapping from the texture's base palette (ARGB) to the custom target palette. */
	public static IntUnaryOperator mapping(int[] basePalette, TrimPalette target) {
		if (basePalette.length != TrimPalette.SIZE) {
			throw new IllegalArgumentException("PaletteMapping has different sizes: " + basePalette.length + " != " + TrimPalette.SIZE);
		}
		Map<Integer, Integer> colors = new HashMap<>();
		for (int i = 0; i < basePalette.length; i++) {
			if (basePalette[i] >>> 24 != 0) {
				colors.put(basePalette[i] | 0xFF000000, target.color(i));
			}
		}
		return pixel -> {
			int alpha = pixel >>> 24;
			if (alpha == 0) {
				return pixel;
			}
			int opaque = pixel | 0xFF000000;
			int to = colors.getOrDefault(opaque, opaque);
			return ((alpha * (to >>> 24) / 255) << 24) | (to & 0xFFFFFF);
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
