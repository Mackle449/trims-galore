package io.github.mackle449.trimsgalore.client.render.overlay;

import io.github.mackle449.trimsgalore.trim.StyleEffect;

/**
 * Overlay mask for the {@code magmatic} style: a soft hot band flows across the trim like lava.
 *
 * <p>Geometry. A pixel's diagonal coordinate is {@code d = (u + v) / 2}, with {@code u, v} in (0, 1) the pixel-center
 * position in texture space, so {@code d} runs 0 (top-left) to 1 (bottom-right). The band is {@code width} wide in
 * {@code d} units (a fraction of the diagonal) and its center moves from {@code -width/2} to {@code 1 + width/2} over
 * one period: it starts fully off the texture (frame 0), sweeps across and leaves, so the loop wraps invisibly.
 *
 * <p>Intensity is a raised cosine of the distance from the center: 255 at the center, smoothly falling to 0 at
 * {@code width/2}, and 0 outside. To avoid a mechanical look, {@code d} is warped by slow, low-amplitude noise
 * (a sum of sines whose time frequency is a whole number of cycles per loop, so the loop stays seamless).
 *
 * <p>The animation has {@link #FRAMES} frames per period (40: at the default 80-tick period that is one frame per
 * 2 ticks, i.e. 10 fps, smooth enough for a slow flow while keeping the frame cache small).
 */
public final class MagmaticMask implements OverlayMask {
	/** Frames per period. */
	public static final int FRAMES = 40;
	/** Noise displacement as a fraction of the band width. */
	private static final double WARP = 0.15;

	private final int periodTicks;
	private final double bandWidth;

	public MagmaticMask(int periodTicks, float width) {
		if (periodTicks <= 0) {
			throw new IllegalArgumentException("periodTicks must be positive");
		}
		if (!(width > 0f && width <= 1f)) {
			throw new IllegalArgumentException("width must be in (0, 1]");
		}
		this.periodTicks = periodTicks;
		this.bandWidth = width;
	}

	public static MagmaticMask of(StyleEffect.Magmatic effect) {
		return new MagmaticMask(effect.periodTicks(), effect.width());
	}

	@Override
	public int frameCount() {
		return FRAMES;
	}

	@Override
	public int frameAt(double timeTicks) {
		if (!Double.isFinite(timeTicks)) {
			return 0;
		}
		double whole = Math.floor(timeTicks);
		double phase = Math.floorMod((long) whole, (long) periodTicks) + (timeTicks - whole);
		int frame = (int) Math.floor(phase / periodTicks * FRAMES);
		return Math.min(Math.max(frame, 0), FRAMES - 1);
	}

	/** Band center along the diagonal for a frame (frames wrap). */
	public double centerAt(int frame) {
		double phase = Math.floorMod(frame, FRAMES) / (double) FRAMES;
		return -bandWidth / 2 + phase * (1 + bandWidth);
	}

	@Override
	public void fill(int frame, int width, int height, int[] trimAlpha, int[] outAlpha) {
		int n = width * height;
		if (trimAlpha.length < n || outAlpha.length < n) {
			throw new IllegalArgumentException("arrays must hold width * height pixels");
		}
		int f = Math.floorMod(frame, FRAMES);
		double center = centerAt(f);
		double half = bandWidth / 2;
		double loop = 2 * Math.PI * f / FRAMES;
		for (int y = 0; y < height; y++) {
			double v = (y + 0.5) / height;
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				if (trimAlpha[i] == 0) {
					outAlpha[i] = 0;
					continue;
				}
				double u = (x + 0.5) / width;
				double noise = 0.6 * Math.sin(2 * Math.PI * (2.3 * u + 1.7 * v) + loop)
					+ 0.4 * Math.sin(2 * Math.PI * (-1.9 * u + 3.1 * v) - 2 * loop);
				double d = (u + v) / 2 + noise * WARP * bandWidth;
				double t = Math.abs(d - center) / half;
				double k = t >= 1 ? 0 : 0.5 * (1 + Math.cos(Math.PI * t));
				outAlpha[i] = (int) Math.round(255 * k);
			}
		}
	}
}
