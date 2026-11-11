package io.github.mackle449.trimsgalore.client.render;

import io.github.mackle449.trimsgalore.trim.TrimPalette;

/**
 * The rainbow behind uncolored Slime and uncolored Pulsing (pure; ported from the workbench {@code RB_L}, {@code RB_C},
 * {@code RB_HUES}): an OKLab lightness/chroma ramp per palette index (L 0.93..0.29, chroma 0.07..0.16) turned to any
 * hue, so a rainbow palette has the same light-to-dark shading as a vanilla material.
 */
public final class RainbowRamp {
	/** OKLab lightness per palette index. */
	public static final double[] L = {0.93, 0.84, 0.75, 0.65, 0.56, 0.47, 0.38, 0.29};
	/** OKLab chroma per palette index. */
	public static final double[] C = {0.07, 0.12, 0.15, 0.16, 0.15, 0.13, 0.10, 0.08};
	/** The hues (degrees, OKLab) uncolored Pulsing steps through, in order. */
	public static final int[] PULSE_HUES = {29, 60, 105, 145, 200, 262, 320};

	private static final TrimPalette[] PULSE_PALETTES = new TrimPalette[PULSE_HUES.length];

	private RainbowRamp() {
	}

	/** The opaque sRGB color of palette index {@code index} at OKLab hue {@code hueRadians}. */
	public static int color(int index, double hueRadians) {
		double[] rgb = BlendPaletteResolver.oklabToLinear(L[index], C[index] * Math.cos(hueRadians), C[index] * Math.sin(hueRadians));
		return 0xFF000000
			| BlendPaletteResolver.linearToSrgb(clamp01(rgb[0])) << 16
			| BlendPaletteResolver.linearToSrgb(clamp01(rgb[1])) << 8
			| BlendPaletteResolver.linearToSrgb(clamp01(rgb[2]));
	}

	/** The 8-shade palette of one hue (degrees). */
	public static TrimPalette palette(double hueDegrees) {
		double hue = Math.toRadians(hueDegrees);
		int[] colors = new int[TrimPalette.SIZE];
		for (int i = 0; i < colors.length; i++) {
			colors[i] = color(i, hue);
		}
		return TrimPalette.of(colors);
	}

	/** The (memoized) palette of {@code PULSE_HUES[hueIndex]}. */
	public static synchronized TrimPalette pulsePalette(int hueIndex) {
		if (PULSE_PALETTES[hueIndex] == null) {
			PULSE_PALETTES[hueIndex] = palette(PULSE_HUES[hueIndex]);
		}
		return PULSE_PALETTES[hueIndex];
	}

	/**
	 * Which of {@link #PULSE_HUES} uncolored Pulsing shows at {@code timeTicks}: {@code floor(t / period + 0.5) mod 7},
	 * so the hue swaps half a period in, at the darkest point of the pulse (the cosine's trough).
	 */
	public static int pulseHueIndex(double timeTicks, int periodTicks) {
		return (int) Math.floorMod((long) Math.floor(timeTicks / periodTicks + 0.5), (long) PULSE_HUES.length);
	}

	private static double clamp01(double v) {
		return Math.clamp(v, 0.0, 1.0);
	}
}
