package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.TrimPalette;

/**
 * Pure pixel mapping for the trimming dust icon (no GL, no NativeImage): recolors our original grayscale key
 * texture ({@code trimsgalore:item/trimming_dust_key}) with a blended palette.
 *
 * <p>Rule: every pixel with alpha &gt; 0 maps by its gray level (the blue channel; keys are gray, so R = G = B) to
 * the palette index of the nearest {@link #KEY_GRAYS} value (ties go to the lower, brighter index). The key uses
 * exactly those 8 grays, index 0 brightest; a resource pack may repaint it with other grays and nearest still
 * works. Alpha-0 pixels are unchanged; other pixels take the palette color with alpha scaled by the source alpha.
 */
public final class DustIconMapper {
	/** The key texture's grays, palette index 0..7 (brightest first). */
	public static final int[] KEY_GRAYS = {235, 205, 175, 145, 115, 90, 65, 45};

	private DustIconMapper() {
	}

	/** The palette index (0-7) whose key gray is nearest to {@code gray} (0-255). */
	public static int indexForGray(int gray) {
		int best = 0;
		for (int i = 1; i < KEY_GRAYS.length; i++) {
			if (Math.abs(KEY_GRAYS[i] - gray) < Math.abs(KEY_GRAYS[best] - gray)) {
				best = i;
			}
		}
		return best;
	}

	/** The palette index for an ARGB key pixel (its gray is the blue channel). */
	public static int indexForPixel(int argb) {
		return indexForGray(argb & 0xFF);
	}

	/** Recolors {@code argb} (the key texture) with {@code palette}; returns a new array. */
	public static int[] remap(int[] argb, TrimPalette palette) {
		int[] out = new int[argb.length];
		for (int i = 0; i < out.length; i++) {
			int pixel = argb[i];
			int alpha = pixel >>> 24;
			if (alpha == 0) {
				out[i] = pixel;
				continue;
			}
			int color = palette.color(indexForPixel(pixel));
			int outAlpha = Math.round(alpha * (color >>> 24) / 255f);
			out[i] = outAlpha << 24 | (color & 0xFFFFFF);
		}
		return out;
	}
}
