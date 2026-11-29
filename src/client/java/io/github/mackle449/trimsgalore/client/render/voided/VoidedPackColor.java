package io.github.mackle449.trimsgalore.client.render.voided;

/**
 * What Complementary Reimagined (r5.10, default settings) does to the color {@link VoidedProjected} paints, and the
 * inverse: the color to paint so the void shows as it does without shaders. From the pack's sources, in order:
 * {@code gbuffers_spidereyes} writes color^1.5; {@code composite1} takes that as gamma color (^2.2, so linear light is
 * painted^3.3) and adds the scene's fog light; {@code composite5} mixes in bloom, tone maps (Lottes, then sRGB, a lift
 * and a desaturation of the darks, a path to white) and raises saturation; {@code final} dithers. The bloom share and
 * fog light ({@link #BLOOM}, {@link #FOG}) are measured from night pack shots, where this model matched every Voided
 * stand's mean color within 0.1 of 255. Not modelled: the vignette and sharpening. Nothing darker than the fog (about
 * 5, 6, 7) or brighter than about 201 can be shown. Render thread only (the inverse table fills as it is used).
 */
final class VoidedPackColor {
	/** How much of a large flat area's own light is left after bloom. */
	static final double BLOOM = 0.9;
	/** Linear light the pack adds over the void, fitted to a black void's pack color. */
	static final double[] FOG = {0.000186, 0.000304, 0.000607};
	/** The mean of {@code final}'s dither, of 1. */
	private static final double DITHER = 0.25 / 128;
	/** Painted color to linear light: 1.5 times 2.2. */
	private static final double GAMMA = 3.3;
	/** The tone map's contrast, brightest input, and middle gray (in and out). */
	private static final double CONTRAST = 1.05, HDR_MAX = 8, MID = 0.25;
	private static final double CURVE_B = (-Math.pow(MID, CONTRAST) + Math.pow(HDR_MAX, CONTRAST) * MID)
		/ ((Math.pow(HDR_MAX, CONTRAST) - Math.pow(MID, CONTRAST)) * MID);
	private static final double CURVE_C = (Math.pow(HDR_MAX, CONTRAST) * Math.pow(MID, CONTRAST)
		- Math.pow(HDR_MAX, CONTRAST) * MID * Math.pow(MID, CONTRAST))
		/ ((Math.pow(HDR_MAX, CONTRAST) - Math.pow(MID, CONTRAST)) * MID);
	/** Steps of {@link #TONED}, spread evenly over {@code light^(1/2.2)}. */
	private static final int STEPS = 1024;
	/** The tone curve with the sRGB step, at light {@code (i / STEPS)^2.2}. */
	private static final double[] TONED = toned();

	/** Wanted values per channel in the inverse table, closer together in the darks (their square roots are even). */
	private static final int LEVELS = 96;
	private static final int FINE = 4095;
	/** The table level nearest a wanted channel value, in {@link #FINE} steps of 0-1. */
	private static final byte[] LEVEL = levels();
	/** The color to paint (opaque ARGB; 0 = not worked out yet) per wanted level triple. */
	private static int[] table;

	private VoidedPackColor() {
	}

	/** The color to paint (opaque ARGB) for a color wanted on screen, channels 0-1 (clamped). */
	static int paint(float r, float g, float b) {
		int i = level(r), j = level(g), k = level(b);
		if (table == null) {
			table = new int[LEVELS * LEVELS * LEVELS];
		}
		int at = (i * LEVELS + j) * LEVELS + k;
		int argb = table[at];
		if (argb == 0) {
			double[] painted = painted(wanted(i), wanted(j), wanted(k));
			argb = 0xFF000000 | (int) Math.round(painted[0]) << 16 | (int) Math.round(painted[1]) << 8
				| (int) Math.round(painted[2]);
			table[at] = argb;
		}
		return argb;
	}

	/** The pack's color on screen (0-255) for a painted color (0-255), at the screen's center. */
	static double[] shown(double r, double g, double b) {
		double[] light = {r, g, b};
		for (int c = 0; c < 3; c++) {
			light[c] = Math.pow(light[c] / 255, GAMMA) * BLOOM + FOG[c];
		}
		double y = luminance(light[0], light[1], light[2]);
		double dark = dark(y), white = white(y);
		double[] out = new double[3];
		for (int c = 0; c < 3; c++) {
			double lifted = mix(tone(light[c]), Math.pow(light[c], 1 / 2.2), 0.75 * dark);
			out[c] = mix(lifted, 1, white);
		}
		double gray = luminance(out[0], out[1], out[2]);
		for (int c = 0; c < 3; c++) {
			out[c] = Math.clamp(mix(out[c], gray, 0.25 * dark), 0.0, 1.0);
		}
		double mean = (out[0] + out[1] + out[2]) / 3;
		for (int c = 0; c < 3; c++) {
			out[c] = (Math.clamp(out[c] * 1.07 - mean * 0.07, 0.0, 1.0) + DITHER) * 255;
		}
		return out;
	}

	/**
	 * The inverse of {@link #shown}: the color to paint (0-255) for a wanted one (0-255). A channel the pack can't show
	 * goes to 0 or 255. The luminance the dark steps depend on is found by repeating the inverse.
	 */
	static double[] painted(double r, double g, double b) {
		// Saturation and the desaturation of darks keep the mean and the luminance in turn, so both undo exactly.
		double[] out = {r / 255 - DITHER, g / 255 - DITHER, b / 255 - DITHER};
		double mean = (out[0] + out[1] + out[2]) / 3;
		for (int c = 0; c < 3; c++) {
			out[c] = (out[c] + 0.07 * mean) / 1.07;
		}
		double gray = luminance(out[0], out[1], out[2]);
		double[] light = new double[3];
		double y = Math.pow(Math.clamp(gray, 0.0, 1.0), 2.2);
		for (int pass = 0; pass < 12; pass++) {
			double dark = dark(y), white = white(y);
			for (int c = 0; c < 3; c++) {
				double v = (out[c] - 0.25 * dark * gray) / (1 - 0.25 * dark);
				light[c] = Math.clamp(light((v - white) / (1 - white), 0.75 * dark), FOG[c], BLOOM + FOG[c]);
			}
			// Half steps: the dark steps change fast enough near their edge to overshoot.
			y = (y + luminance(light[0], light[1], light[2])) / 2;
		}
		for (int c = 0; c < 3; c++) {
			light[c] = Math.pow((light[c] - FOG[c]) / BLOOM, 1 / GAMMA) * 255;
		}
		return light;
	}

	/** The light that tone maps and lifts (by {@code lift}) to {@code value}. */
	private static double light(double value, double lift) {
		int low = 0, high = STEPS;
		while (high - low > 1) {
			int middle = (low + high) / 2;
			if (mix(TONED[middle], middle / (double) STEPS, lift) < value) {
				low = middle;
			} else {
				high = middle;
			}
		}
		double a = mix(TONED[low], low / (double) STEPS, lift);
		double b = mix(TONED[high], high / (double) STEPS, lift);
		return Math.pow((low + Math.clamp((value - a) / (b - a), 0.0, 1.0)) / STEPS, 2.2);
	}

	private static double tone(double light) {
		double contrasted = Math.pow(light, CONTRAST);
		double mapped = contrasted / (contrasted * CURVE_B + CURVE_C);
		return mapped < 0.0031308 ? 12.92 * mapped : 1.055 * Math.pow(mapped, 1 / 2.4) - 0.055;
	}

	/** How dark the pack takes a luminance to be: 1 at black, 0 from 0.1 up. */
	private static double dark(double y) {
		return smoothstep((0.1 - y) / 0.1);
	}

	/** The tone map's path to white. */
	private static double white(double y) {
		return smoothstep(y / 16);
	}

	private static double smoothstep(double t) {
		double x = Math.clamp(t, 0.0, 1.0);
		return x * x * (3 - 2 * x);
	}

	private static double luminance(double r, double g, double b) {
		return 0.299 * r + 0.587 * g + 0.114 * b;
	}

	private static double mix(double a, double b, double t) {
		return a + (b - a) * t;
	}

	private static int level(float v) {
		return LEVEL[(int) (Math.clamp(v, 0f, 1f) * FINE + 0.5f)];
	}

	/** The wanted value (0-255) of a table level. */
	private static double wanted(int level) {
		double root = level / (double) (LEVELS - 1);
		return root * root * 255;
	}

	private static byte[] levels() {
		byte[] out = new byte[FINE + 1];
		for (int i = 0; i <= FINE; i++) {
			out[i] = (byte) Math.round(Math.sqrt(i / (double) FINE) * (LEVELS - 1));
		}
		return out;
	}

	private static double[] toned() {
		double[] out = new double[STEPS + 1];
		for (int i = 0; i <= STEPS; i++) {
			out[i] = tone(Math.pow(i / (double) STEPS, 2.2));
		}
		return out;
	}
}
