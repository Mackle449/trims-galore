package io.github.mackle449.trimsgalore.client.render.lava;

import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.trim.TrimPalette;

/**
 * The magmatic recolor of one trim pixel, from the lava field value {@code v} in [0, 1] (pure; OKLab like the dust
 * blend). Palette shades only, no hot spot: bright lava gives the palette's lightest shade, dark lava darker ones
 * (never quite the darkest):
 * <pre>
 *   rgb = shadeAt(palette, (1 - v) * 5)        fractional index, interpolated in OKLab
 * </pre>
 * The output is opaque RGB; the caller keeps the base texture alpha.
 */
public final class LavaShading {
	/** How far down the palette dark lava reaches (index 5 of 0..7: never the darkest). */
	public static final double SHADE_RANGE = 5.0;

	private LavaShading() {
	}

	/** The fractional palette index for lava value {@code v}: 0 (lightest) at v = 1, {@link #SHADE_RANGE} at v = 0. */
	public static double shadeIndex(double v) {
		return (1 - Math.clamp(v, 0.0, 1.0)) * SHADE_RANGE;
	}

	/** The palette color at a fractional index, interpolated in OKLab (opaque); clamps to the palette. */
	public static int shadeAt(TrimPalette palette, double index) {
		double i = Math.clamp(index, 0.0, TrimPalette.SIZE - 1.0);
		int lo = (int) Math.floor(i);
		int hi = Math.min(lo + 1, TrimPalette.SIZE - 1);
		double f = i - lo;
		if (f == 0) {
			return opaque(palette.color(lo));
		}
		return fromLab(mix(lab(palette.color(lo)), lab(palette.color(hi)), f));
	}

	/** OKLab {L, a, b} of an ARGB color (alpha ignored). */
	public static double[] lab(int argb) {
		return BlendPaletteResolver.linearToOklab(
			BlendPaletteResolver.srgbToLinear((argb >> 16) & 0xFF),
			BlendPaletteResolver.srgbToLinear((argb >> 8) & 0xFF),
			BlendPaletteResolver.srgbToLinear(argb & 0xFF));
	}

	private static double[] mix(double[] a, double[] b, double t) {
		return new double[] {a[0] + (b[0] - a[0]) * t, a[1] + (b[1] - a[1]) * t, a[2] + (b[2] - a[2]) * t};
	}

	private static int fromLab(double[] lab) {
		double[] rgb = BlendPaletteResolver.oklabToLinear(lab[0], lab[1], lab[2]);
		return 0xFF000000 | BlendPaletteResolver.linearToSrgb(rgb[0]) << 16
			| BlendPaletteResolver.linearToSrgb(rgb[1]) << 8 | BlendPaletteResolver.linearToSrgb(rgb[2]);
	}

	private static int opaque(int argb) {
		return argb | 0xFF000000;
	}

	/**
	 * Recolors a base texture frame: trim pixels (alpha != 0) get {@link #shade} from the lava field with the base
	 * alpha kept; everything else is copied unchanged. {@code base} and the result are row-major ARGB.
	 */
	public static int[] recolor(int[] base, int width, int height, TrimPalette palette, LavaAnimation animation, int frame) {
		int[] out = new int[base.length];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				int argb = base[i];
				int alpha = argb >>> 24;
				out[i] = alpha == 0 ? argb : (alpha << 24) | (shade(palette, animation.value(frame, x, y)) & 0xFFFFFF);
			}
		}
		return out;
	}

	/** The palette shade of field value {@code v}: {@code shadeAt(palette, shadeIndex(v))}. */
	public static int shade(TrimPalette palette, float v) {
		return shadeAt(palette, shadeIndex(v));
	}

	/**
	 * The uncolored recolor: trim pixels (alpha != 0) take the lava texture's own color for this frame (opaque RGB,
	 * base alpha kept), with no palette or shading; everything else is copied unchanged.
	 */
	public static int[] recolorRaw(int[] base, int width, int height, LavaAnimation animation, int frame) {
		int[] out = new int[base.length];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				int argb = base[i];
				int alpha = argb >>> 24;
				out[i] = alpha == 0 ? argb : (alpha << 24) | (animation.color(frame, x, y) & 0xFFFFFF);
			}
		}
		return out;
	}
}
