package io.github.mackle449.trimsgalore.client.render.overlay;

/**
 * The twinkling style's overlay, computed from numbers and never repeating. The workbench runs the same algorithm in
 * JS, so keep the integer math bit-identical (Java int overflow == JS {@code Math.imul} / {@code >>> 0}).
 *
 * <p>Time is quantized to half ticks ({@link #frameAt}: the step is {@code floor(t * 2)}, the cache key). Each pixel of
 * a {@link #TILE} tile (wrapping at its edges; the tile repeats across the trim texture) has its own sparkle: a cycle of
 * {@code C = 256 / sparklesPerTick} ticks, staggered per pixel by a hash; in every cycle the sparkle starts at a new
 * hashed moment, so it never repeats. It eases as {@code peak * sin^2(pi u / D)} (u = ticks since it started, D =
 * {@code sparkleTicks}): exactly 0 at its start and its end. If D >= C the pixel is always lit at {@code peak}. The
 * final alpha is a 3x3 halo (centre 1, orthogonal 0.35, diagonal 0.15, wrapping) times {@link #HALO_SCALE}, capped at 1.
 *
 * <p>Pure and deterministic: the same inputs give the same output. Equality is by value, so the overlay texture cache
 * keys it directly.
 */
public record TwinklingMask(TwinklingParams params) implements OverlayMask {
	public static final int TILE = 64;
	public static final int STEPS_PER_TICK = 2;
	public static final double HALO_ORTHOGONAL = 0.35;
	public static final double HALO_DIAGONAL = 0.15;
	public static final double HALO_SCALE = 0.54; // (user, 2026-11-09: 60% strength, was 0.9)

	/** The standard Twinkling style's mask. */
	public TwinklingMask() {
		this(TwinklingParams.DEFAULT);
	}

	/** A mask with the default peak. */
	public static TwinklingMask of(double sparklesPerTick, int sparkleTicks) {
		return new TwinklingMask(TwinklingParams.of(sparklesPerTick, sparkleTicks));
	}

	/** Ticks per cycle of one pixel. */
	public double cycleTicks() {
		return 256.0 / params.sparklesPerTick();
	}

	@Override
	public long frameAt(double timeTicks) {
		return Double.isFinite(timeTicks) ? (long) Math.floor(timeTicks * STEPS_PER_TICK) : 0;
	}

	/** A hash of (x, y, n, salt) in [0, 1): 32-bit integer math, mirrored in the workbench. */
	public static double hash(int x, int y, int n, int salt) {
		int h = x * 0x27D4EB2D;
		h ^= y * 0x165667B1;
		h ^= n * 0x9E3779B1;
		h ^= salt * 0x85EBCA77;
		h ^= h >>> 16;
		h *= 0x85EBCA6B;
		h ^= h >>> 13;
		h *= 0xC2B2AE35;
		h ^= h >>> 16;
		return (h & 0xFFFFFFFFL) / 4294967296.0;
	}

	/** The absolute tick at which pixel (x, y)'s sparkle of its own cycle {@code n} starts. */
	public double sparkleStart(int x, int y, int n) {
		double c = cycleTicks();
		return n * c + hash(x, y, n, 2) * (c - params.sparkleTicks()) - hash(x, y, 0, 1) * c;
	}

	/** One tile pixel's own sparkle intensity in [0, peak] at {@code t} ticks (x, y already in [0, TILE)). */
	public double source(int x, int y, double t) {
		double c = cycleTicks();
		double d = params.sparkleTicks();
		if (d >= c) {
			return params.peak();
		}
		double s = t + hash(x, y, 0, 1) * c;
		int n = (int) (long) Math.floor(s / c);
		double u = s - n * c;
		double start = hash(x, y, n, 2) * (c - d);
		if (u < start || u >= start + d) {
			return 0;
		}
		double sin = Math.sin(Math.PI * (u - start) / d);
		return params.peak() * sin * sin;
	}

	/** The final overlay alpha in [0, 1] of tile pixel (x, y) at {@code t} ticks: the halo of the neighbours' sparkles. */
	public double alpha(int x, int y, double t) {
		double best = 0;
		for (int dy = -1; dy <= 1; dy++) {
			for (int dx = -1; dx <= 1; dx++) {
				best = Math.max(best, weight(dx, dy) * source(Math.floorMod(x + dx, TILE), Math.floorMod(y + dy, TILE), t));
			}
		}
		return Math.min(1.0, HALO_SCALE * best);
	}

	private static double weight(int dx, int dy) {
		return dx == 0 && dy == 0 ? 1.0 : (dx == 0 || dy == 0 ? HALO_ORTHOGONAL : HALO_DIAGONAL);
	}

	/** One step's tile as intensities 0..255 (row-major, TILE x TILE). */
	public int[] tile(long step) {
		double t = step / (double) STEPS_PER_TICK;
		double[] sources = new double[TILE * TILE];
		for (int y = 0; y < TILE; y++) {
			for (int x = 0; x < TILE; x++) {
				sources[y * TILE + x] = source(x, y, t);
			}
		}
		int[] out = new int[TILE * TILE];
		for (int y = 0; y < TILE; y++) {
			for (int x = 0; x < TILE; x++) {
				double best = 0;
				for (int dy = -1; dy <= 1; dy++) {
					for (int dx = -1; dx <= 1; dx++) {
						best = Math.max(best, weight(dx, dy) * sources[Math.floorMod(y + dy, TILE) * TILE + Math.floorMod(x + dx, TILE)]);
					}
				}
				out[y * TILE + x] = (int) Math.clamp(Math.round(Math.min(1.0, HALO_SCALE * best) * 255), 0, 255);
			}
		}
		return out;
	}

	@Override
	public void fill(long frame, int width, int height, int[] trimAlpha, int[] outAlpha) {
		int n = width * height;
		if (trimAlpha.length < n || outAlpha.length < n) {
			throw new IllegalArgumentException("arrays must hold width * height = " + n + " pixels");
		}
		int[] tile = tile(frame);
		for (int y = 0; y < height; y++) {
			int row = (y % TILE) * TILE;
			for (int x = 0; x < width; x++) {
				int p = y * width + x;
				outAlpha[p] = trimAlpha[p] == 0 ? 0 : tile[row + x % TILE];
			}
		}
	}
}
