package io.github.mackle449.trimsgalore.client.render.overlay;

/**
 * The numbers behind the twinkling overlay (a record so the dust tuner can add more later). The defaults are the
 * standard Twinkling style.
 *
 * @param sparklesPerTick new sparkle centres per tick per 16x16 texels; each texel has a cycle of
 *                        {@code 256 / sparklesPerTick} ticks with one sparkle in it
 * @param sparkleTicks    how long one sparkle lasts, in ticks
 * @param peak            the intensity every sparkle reaches, in (0, 1]
 */
public record TwinklingParams(double sparklesPerTick, int sparkleTicks, double peak) {
	public static final double DEFAULT_SPARKLES_PER_TICK = (double) (32f / 3f); // the old loop's rate, as the style's float (JS: Math.fround(32 / 3))
	public static final int DEFAULT_SPARKLE_TICKS = 8;
	public static final double DEFAULT_PEAK = 1.0;
	public static final TwinklingParams DEFAULT = new TwinklingParams(DEFAULT_SPARKLES_PER_TICK, DEFAULT_SPARKLE_TICKS, DEFAULT_PEAK);

	public TwinklingParams {
		if (!(sparklesPerTick > 0) || !Double.isFinite(sparklesPerTick) || sparkleTicks < 1 || !(peak > 0 && peak <= 1)) {
			throw new IllegalArgumentException("need sparklesPerTick > 0, sparkleTicks >= 1 and peak in (0, 1], got "
				+ sparklesPerTick + ", " + sparkleTicks + ", " + peak);
		}
	}

	/** The given rate and length with the default peak. */
	public static TwinklingParams of(double sparklesPerTick, int sparkleTicks) {
		return new TwinklingParams(sparklesPerTick, sparkleTicks, DEFAULT_PEAK);
	}
}
