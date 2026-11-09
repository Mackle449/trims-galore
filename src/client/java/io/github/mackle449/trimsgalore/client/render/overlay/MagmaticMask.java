package io.github.mackle449.trimsgalore.client.render.overlay;

import io.github.mackle449.trimsgalore.trim.StyleEffect;

/**
 * Overlay mask for the {@code magmatic} style, driven by an existing animated lava texture (vanilla's magma block).
 *
 * <p>The mask never contains art: a client loader reads the vanilla animation frames at runtime (as the dust icon
 * does) and hands this class one row-major luminance array per frame ({@code 0..255}, all the same size). Nothing
 * from the source is committed or shipped.
 *
 * <p>Per frame, intensity is the source luminance, contrast-stretched over the whole animation (darkest source pixel
 * to 0, brightest to 255, so a frame set always peaks at 255), sampled nearest-neighbour with tiling so any trim
 * size works, and zeroed on non-trim pixels. The animation spans {@code period_ticks}, one source frame per
 * {@code period / frameCount} ticks. {@code width} is unused: the lava's own flow supplies the shape.
 *
 * <p>Like vanilla, the source frames are cross-faded: each gap between consecutive source frames (including the last
 * back to the first, so the loop is seamless) becomes {@link #STEPS} mask frames, so the 3-frame vanilla lava gives
 * 12 smooth frames. A single-frame source stays static.
 */
public final class MagmaticMask implements OverlayMask {
	/** Mask frames per gap between source frames (cross-fade steps). */
	public static final int STEPS = 4;

	private final int periodTicks;
	private final int srcWidth;
	private final int srcHeight;
	private final int[][] frames;

	/**
	 * @param luma one array per animation frame, each {@code srcWidth * srcHeight} luminance values in [0, 255]
	 */
	public MagmaticMask(int periodTicks, int srcWidth, int srcHeight, int[][] luma) {
		if (periodTicks <= 0) {
			throw new IllegalArgumentException("periodTicks must be positive");
		}
		if (srcWidth <= 0 || srcHeight <= 0 || luma.length == 0) {
			throw new IllegalArgumentException("need a non-empty source animation");
		}
		int min = 255, max = 0;
		for (int[] frame : luma) {
			if (frame.length != srcWidth * srcHeight) {
				throw new IllegalArgumentException("every frame must hold srcWidth * srcHeight pixels");
			}
			for (int v : frame) {
				min = Math.min(min, Math.max(0, Math.min(255, v)));
				max = Math.max(max, Math.max(0, Math.min(255, v)));
			}
		}
		this.periodTicks = periodTicks;
		this.srcWidth = srcWidth;
		this.srcHeight = srcHeight;
		int span = Math.max(1, max - min);
		int[][] stretched = new int[luma.length][];
		for (int f = 0; f < luma.length; f++) {
			stretched[f] = new int[luma[f].length];
			for (int i = 0; i < luma[f].length; i++) {
				int v = Math.max(0, Math.min(255, luma[f][i]));
				stretched[f][i] = Math.round((v - min) * 255f / span);
			}
		}
		int steps = luma.length == 1 ? 1 : STEPS;
		this.frames = new int[luma.length * steps][];
		for (int f = 0; f < luma.length; f++) {
			int[] from = stretched[f];
			int[] to = stretched[(f + 1) % luma.length];
			for (int k = 0; k < steps; k++) {
				int[] out = new int[from.length];
				for (int i = 0; i < out.length; i++) {
					out[i] = Math.round(from[i] + (to[i] - from[i]) * k / (float) steps);
				}
				frames[f * steps + k] = out;
			}
		}
	}

	public static MagmaticMask of(StyleEffect.Magmatic effect, int srcWidth, int srcHeight, int[][] luma) {
		return new MagmaticMask(effect.periodTicks(), srcWidth, srcHeight, luma);
	}

	@Override
	public int frameCount() {
		return frames.length;
	}

	@Override
	public int frameAt(double timeTicks) {
		if (!Double.isFinite(timeTicks)) {
			return 0;
		}
		double whole = Math.floor(timeTicks);
		double phase = Math.floorMod((long) whole, (long) periodTicks) + (timeTicks - whole);
		int frame = (int) Math.floor(phase / periodTicks * frames.length);
		return Math.min(Math.max(frame, 0), frames.length - 1);
	}

	@Override
	public void fill(int frame, int width, int height, int[] trimAlpha, int[] outAlpha) {
		int n = width * height;
		if (trimAlpha.length < n || outAlpha.length < n) {
			throw new IllegalArgumentException("arrays must hold width * height pixels");
		}
		int[] src = frames[Math.floorMod(frame, frames.length)];
		for (int y = 0; y < height; y++) {
			int sy = Math.min(srcHeight - 1, y * srcHeight / height);
			for (int x = 0; x < width; x++) {
				int i = y * width + x;
				int sx = Math.min(srcWidth - 1, x * srcWidth / width);
				outAlpha[i] = trimAlpha[i] == 0 ? 0 : src[sy * srcWidth + sx];
			}
		}
	}
}
