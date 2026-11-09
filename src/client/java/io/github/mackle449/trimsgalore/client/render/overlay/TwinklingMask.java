package io.github.mackle449.trimsgalore.client.render.overlay;

/**
 * The twinkling style's overlay: samples a loaded, looping sparkle animation (the style's {@code animation}
 * texture, {@code trimsgalore:overlay/twinkling} by default; generated once by {@code TwinklingAnimationGenerator}).
 * The animation is {@code frameCount} square {@code tile x tile} intensity frames; it tiles across the trim texture,
 * so a trim pixel at (x, y) shows {@code frame[(y mod tile) * tile + x mod tile]}, and non-trim pixels are 0.
 *
 * <p>Each animation frame lasts {@code frameTime} ticks (the texture's {@code .mcmeta} {@code frametime}). With
 * {@code interpolate} (the {@code .mcmeta} flag, as vanilla's), each gap between consecutive frames, including last
 * to first, is cross-faded in {@link #SUB_STEPS} precomputed steps, so the mask has {@code frames * SUB_STEPS}
 * frames and {@code frameAt(t) = floor(t / frameTime * SUB_STEPS) mod frameCount}; without it,
 * {@code frameAt(t) = floor(t / frameTime) mod frames}. Sub-steps (not a continuous blend) keep the overlay texture
 * cache bounded: 4 per 2-tick frame is a step every half tick, smooth at 20 TPS.
 *
 * <p>Equality is identity: the loader makes one instance per animation per resource reload, and the overlay texture
 * cache (keyed by this mask) is cleared on reload too, so frames of a replaced animation are never reused.
 */
public final class TwinklingMask implements OverlayMask {
	/** Cross-fade steps per frame gap when interpolating. */
	public static final int SUB_STEPS = 4;

	private final String name;
	private final int tile;
	private final int frameTime;
	private final int[][] frames;
	private final int subSteps;

	/**
	 * @param name      for logs ({@link #toString()})
	 * @param tile      frame width and height
	 * @param frameTime ticks per frame, >= 1
	 * @param frames    at least one frame of {@code tile * tile} intensities (row-major), clamped to [0, 255]
	 */
	public TwinklingMask(String name, int tile, int frameTime, int[][] frames) {
		this(name, tile, frameTime, frames, false);
	}

	/** As above; {@code interpolate} cross-fades consecutive frames in {@link #SUB_STEPS} steps. */
	public TwinklingMask(String name, int tile, int frameTime, int[][] frames, boolean interpolate) {
		if (tile < 1 || frameTime < 1 || frames.length < 1) {
			throw new IllegalArgumentException("need tile, frameTime and frame count >= 1, got " + tile + ", " + frameTime + ", " + frames.length);
		}
		this.name = name;
		this.tile = tile;
		this.frameTime = frameTime;
		this.subSteps = interpolate ? SUB_STEPS : 1;
		this.frames = new int[frames.length][];
		for (int f = 0; f < frames.length; f++) {
			if (frames[f].length != tile * tile) {
				throw new IllegalArgumentException("frame " + f + " has " + frames[f].length + " pixels, expected " + tile * tile);
			}
			this.frames[f] = new int[tile * tile];
			for (int p = 0; p < tile * tile; p++) {
				this.frames[f][p] = Math.clamp(frames[f][p], 0, 255);
			}
		}
	}

	/**
	 * Parses a vertical strip of square frames ({@code width x width} each, {@code height} a multiple of
	 * {@code width}) given as one intensity per pixel, row-major.
	 */
	public static TwinklingMask fromStrip(String name, int width, int height, int[] intensity, int frameTime, boolean interpolate) {
		if (width < 1 || height < width || height % width != 0) {
			throw new IllegalArgumentException(name + ": a sparkle animation is a vertical strip of square frames, got "
				+ width + "x" + height);
		}
		if (intensity.length != width * height) {
			throw new IllegalArgumentException(name + ": expected " + width * height + " pixels, got " + intensity.length);
		}
		int[][] frames = new int[height / width][width * width];
		for (int f = 0; f < frames.length; f++) {
			System.arraycopy(intensity, f * width * width, frames[f], 0, width * width);
		}
		return new TwinklingMask(name, width, frameTime, frames, interpolate);
	}

	public int tile() {
		return tile;
	}

	public int frameTime() {
		return frameTime;
	}

	/** Mask frames per animation frame: {@link #SUB_STEPS} when interpolating, else 1. */
	public int subSteps() {
		return subSteps;
	}

	/** Ticks in one loop. */
	public int loopTicks() {
		return frames.length * frameTime;
	}

	@Override
	public int frameCount() {
		return frames.length * subSteps;
	}

	@Override
	public int frameAt(double timeTicks) {
		if (!Double.isFinite(timeTicks)) {
			return 0;
		}
		return (int) Math.floorMod((long) Math.floor(timeTicks / frameTime * subSteps), (long) frameCount());
	}

	@Override
	public void fill(int frame, int width, int height, int[] trimAlpha, int[] outAlpha) {
		int n = width * height;
		if (trimAlpha.length < n || outAlpha.length < n) {
			throw new IllegalArgumentException("arrays must hold width * height = " + n + " pixels");
		}
		int f = Math.floorMod(frame, frameCount());
		int[] from = frames[f / subSteps];
		int[] to = frames[(f / subSteps + 1) % frames.length];
		int step = f % subSteps; // 0 = exactly frame `from`
		for (int y = 0; y < height; y++) {
			int row = (y % tile) * tile;
			for (int x = 0; x < width; x++) {
				int p = y * width + x;
				if (trimAlpha[p] == 0) {
					outAlpha[p] = 0;
				} else {
					int t = row + x % tile;
					outAlpha[p] = from[t] + Math.round((to[t] - from[t]) * step / (float) subSteps);
				}
			}
		}
	}

	@Override
	public String toString() {
		return "TwinklingMask[" + name + ", " + tile + "x" + tile + " x " + frames.length + " frames, " + frameTime + " ticks/frame"
			+ (subSteps > 1 ? ", interpolated x" + subSteps : "") + "]";
	}
}
