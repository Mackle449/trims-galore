package io.github.mackle449.trimsgalore.client.render.lava;

import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.trim.TrimPalette;

/**
 * The magmatic recolor of one trim pixel, from the lava field value {@code v} in [0, 1] (pure; OKLab like the dust
 * blend). Bright lava gives the palette lightest shades, dark lava darker ones (never quite the darkest), and the
 * brightest lava glows hot:
 * <pre>
 *   shade = shadeAt(palette, (1 - v) * 5)        fractional index, interpolated in OKLab
 *   g     = smoothstep(0.8, 1.0, v)
 *   rgb   = mix(shade, hot, g)  (OKLab);  hot = index 0 mixed 40/60 with lava orange, L clamped to >= 0.85
 * </pre>
 * The output is opaque RGB; the caller keeps the base texture alpha.
 */
public final class LavaShading {
	/** Lava orange, {@code #FF8018}. */
	public static final int LAVA_ORANGE = 0xFFFF8018;
	/** Fraction of lava orange in the hot color (the rest is palette index 0). */
	public static final double HOT_ORANGE_WEIGHT = 0.6;
	/** Minimum OKLab lightness of the hot color. */
	public static final double HOT_MIN_LIGHTNESS = 0.85;
	/** How far down the palette dark lava reaches (index 5 of 0..7: never the darkest). */
	public static final double SHADE_RANGE = 5.0;
	public static final double GLOW_EDGE0 = 0.8;
	public static final double GLOW_EDGE1 = 1.0;

	private LavaShading() {
	}

	/** {@code smoothstep(edge0, edge1, x)} in [0, 1]. */
	public static double smoothstep(double edge0, double edge1, double x) {
		double t = Math.clamp((x - edge0) / (edge1 - edge0), 0.0, 1.0);
		return t * t * (3 - 2 * t);
	}

	/** The glow weight {@code g} for lava value {@code v}: 0 up to 0.8, 1 at 1.0. */
	public static double glow(double v) {
		return smoothstep(GLOW_EDGE0, GLOW_EDGE1, v);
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

	/** The glow color: palette index 0 and lava orange (40/60) in OKLab, lightness at least 0.85; opaque. */
	public static int hotColor(TrimPalette palette) {
		double[] lab = mix(lab(palette.color(0)), lab(LAVA_ORANGE), HOT_ORANGE_WEIGHT);
		lab[0] = Math.max(lab[0], HOT_MIN_LIGHTNESS);
		return fromLab(intoGamut(lab));
	}

	/**
	 * Scales a/b down (lightness kept) until the color fits sRGB, so the lightness floor survives conversion: orange
	 * at L = 0.85 is outside the gamut, and clamping channels would darken it.
	 */
	private static double[] intoGamut(double[] lab) {
		if (inGamut(lab)) {
			return lab;
		}
		double lo = 0;
		double hi = 1;
		for (int i = 0; i < 24; i++) {
			double mid = (lo + hi) / 2;
			if (inGamut(new double[] {lab[0], lab[1] * mid, lab[2] * mid})) {
				lo = mid;
			} else {
				hi = mid;
			}
		}
		return new double[] {lab[0], lab[1] * lo, lab[2] * lo};
	}

	/** True if the OKLab color survives conversion to (clamped) sRGB unchanged; the conversion clips otherwise. */
	private static boolean inGamut(double[] lab) {
		double[] rgb = BlendPaletteResolver.oklabToLinear(lab[0], lab[1], lab[2]);
		double[] back = BlendPaletteResolver.linearToOklab(rgb[0], rgb[1], rgb[2]);
		return Math.abs(back[0] - lab[0]) < 1e-4 && Math.abs(back[1] - lab[1]) < 1e-4 && Math.abs(back[2] - lab[2]) < 1e-4;
	}

	/** The opaque RGB of a trim pixel whose lava value is {@code v}, given the palette hot color. */
	public static int color(TrimPalette palette, int hot, float v) {
		double g = glow(v);
		int shade = shadeAt(palette, shadeIndex(v));
		if (g <= 0) {
			return shade;
		}
		if (g >= 1) {
			return hot;
		}
		return fromLab(mix(lab(shade), lab(hot), g));
	}

	/** {@code color(palette, hotColor(palette), v)}. */
	public static int color(TrimPalette palette, float v) {
		return color(palette, hotColor(palette), v);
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
	 * Recolors a base texture frame: trim pixels (alpha != 0) get {@link #color} from the lava field with the
	 * base alpha kept; everything else is copied unchanged. {@code base} and the result are row-major ARGB.
	 */
	public static int[] recolor(int[] base, int width, int height, TrimPalette palette, LavaAnimation animation, int frame) {
		return recolor(base, width, height, palette, animation, frame, true);
	}

	/** The palette-only shade of field value {@code v} (gateway: no hot spot): {@code shadeAt(palette, shadeIndex(v))}. */
	public static int shade(TrimPalette palette, float v) {
		return shadeAt(palette, shadeIndex(v));
	}

	/** As {@link #recolor(int[], int, int, TrimPalette, LavaAnimation, int)}; {@code withHot} false skips the hot glow. */
	public static int[] recolor(int[] base, int width, int height, TrimPalette palette, LavaAnimation animation, int frame, boolean withHot) {
		int hot = withHot ? hotColor(palette) : 0;
		int[] out = new int[base.length];
		for (int y = 0; y < height; y++) {
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				int argb = base[i];
				int alpha = argb >>> 24;
				out[i] = alpha == 0 ? argb : (alpha << 24) | ((withHot ? color(palette, hot, animation.value(frame, x, y)) : shade(palette, animation.value(frame, x, y))) & 0xFFFFFF);
			}
		}
		return out;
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
