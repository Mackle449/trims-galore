package io.github.mackle449.trimsgalore.client.render.overlay;

/**
 * The twinkling style's overlay, computed from numbers and never repeating. Time is cut into steps (two per tick, so
 * the sparkles move in half-tick steps, as smooth as the old cross-faded loop). Each pixel of a {@link #TILE} tile
 * (wrapping at its edges; the tile repeats across the trim texture) lives in cycles of {@link #cycleSteps()}, offset
 * by a per-pixel hash so cycles don't line up. In each (pixel, cycle) a hash of (pixel, cycle number) decides whether
 * a sparkle fires, the step of the cycle it starts on and its peak, so every sparkle lands on a new random spot and
 * no loop exists.
 *
 * <p>A sparkle lasts {@code sparkleTicks} and eases as {@code sin^2(pi k / L)} (k = 0..L-1 steps in, L = its length in
 * steps) up to the same peak every time: exactly 0 at its start and its end. {@code sparklesPerTick} is the number of
 * new sparkle centres per tick per 16x16 texels; cycles are sized so each pixel starts {@code sparklesPerTick / 256}
 * sparkles per tick (a cycle fires in about half the cases, more for very high rates; the rate tops out at one
 * sparkle after another, 2 / L per step). The centres are then softened by a 3x3 halo (centre 1, orthogonal 0.35, diagonal 0.15,
 * all x {@link #HALO_SCALE}), the values of the old generated loop.
 *
 * <p>Pure and deterministic: the same inputs give the same output, so tests and every viewer agree. Equality is by
 * value, so the overlay texture cache keys it directly.
 */
public record TwinklingMask(float sparklesPerTick, int sparkleTicks) implements OverlayMask {
	public static final int TILE = 64;
	public static final int STEPS_PER_TICK = 2;
	public static final double HALO_ORTHOGONAL = 0.35;
	public static final double HALO_DIAGONAL = 0.15;
	public static final double HALO_SCALE = 0.54; // (user, 2026-11-09: 60% strength, was 0.9)
	/** Texels the rate is counted over (16x16). */
	public static final int RATE_TEXELS = 256;
	/** Share of cycles that fire a sparkle, unless the rate needs more. */
	public static final double FIRE_CHANCE = 0.5;
	private static final long SEED = 0x7472_696D_5F67_616CL; // "trim_gal"

	/** What a (pixel, cycle) holds: whether it fires and the step of the cycle it starts on. */
	public record Sparkle(boolean fires, int start) {
	}

	public TwinklingMask {
		if (!(sparklesPerTick > 0) || !Float.isFinite(sparklesPerTick) || sparkleTicks < 1) {
			throw new IllegalArgumentException("need sparklesPerTick > 0 and sparkleTicks >= 1, got " + sparklesPerTick + ", " + sparkleTicks);
		}
	}

	/** Steps in one sparkle. */
	public int sparkleSteps() {
		return sparkleTicks * STEPS_PER_TICK;
	}

	/** New sparkle centres per texel per step. */
	private double ratePerStep() {
		return sparklesPerTick / RATE_TEXELS / STEPS_PER_TICK;
	}

	/** Chance that a cycle fires a sparkle (a cycle must be at least one sparkle long). */
	public double fireChance() {
		return Math.min(1.0, Math.max(FIRE_CHANCE, ratePerStep() * sparkleSteps()));
	}

	/** Steps in one cycle (at least one sparkle long): {@code fireChance / ratePerStep}, so the rate is as asked. */
	public int cycleSteps() {
		return Math.max(sparkleSteps(), (int) Math.round(fireChance() / ratePerStep()));
	}

	@Override
	public long frameAt(double timeTicks) {
		return Double.isFinite(timeTicks) ? (long) Math.floor(timeTicks * STEPS_PER_TICK) : 0;
	}

	/** What pixel {@code px} (0..TILE*TILE-1) does in its cycle number {@code cycle}. */
	public Sparkle sparkle(int px, long cycle) {
		long h = mix(mix(px + SEED) + cycle);
		boolean fires = unit(h) < fireChance();
		int start = (int) Long.remainderUnsigned(mix(h ^ 0x1234_5678_9ABCL), cycleSteps() - sparkleSteps() + 1);
		return new Sparkle(fires, start);
	}

	/** Pixel {@code px}'s time offset in steps (its cycle k covers steps k * cycleSteps - offset onward). */
	public int cycleOffset(int px) {
		return (int) Long.remainderUnsigned(mix(px ^ (SEED << 1)), cycleSteps());
	}

	/** The sparkle centre intensity (0..255, before the halo) of pixel {@code px} at {@code step}. */
	public int centre(int px, long step) {
		int cycleSteps = cycleSteps();
		long t = step + cycleOffset(px);
		Sparkle sparkle = sparkle(px, Math.floorDiv(t, cycleSteps));
		if (!sparkle.fires()) {
			return 0;
		}
		int k = (int) Math.floorMod(t, cycleSteps) - sparkle.start();
		return k < 0 || k >= sparkleSteps() ? 0 : envelope(k);
	}

	/** {@code 255 * sin^2(pi k / L)} for a sparkle {@code k} steps in: 0 at k = 0 and k = L. */
	public int envelope(int k) {
		int length = sparkleSteps();
		int half = Math.min(k, length - k); // exact symmetry (sin(pi - x) rounds differently in floating point)
		double s = Math.sin(Math.PI * half / length);
		return (int) Math.clamp(Math.round(255 * s * s), 0, 255);
	}

	/** One step's tile after the halo: each pixel = {@code HALO_SCALE * max(weight * neighbour centre)}, wrapping at the edges. */
	public int[] tile(long step) {
		int[] centres = new int[TILE * TILE];
		for (int p = 0; p < centres.length; p++) {
			centres[p] = centre(p, step);
		}
		int[] out = new int[centres.length];
		for (int y = 0; y < TILE; y++) {
			for (int x = 0; x < TILE; x++) {
				double best = 0;
				for (int dy = -1; dy <= 1; dy++) {
					for (int dx = -1; dx <= 1; dx++) {
						double weight = dx == 0 && dy == 0 ? 1.0 : (dx == 0 || dy == 0 ? HALO_ORTHOGONAL : HALO_DIAGONAL);
						best = Math.max(best, centres[Math.floorMod(y + dy, TILE) * TILE + Math.floorMod(x + dx, TILE)] * weight);
					}
				}
				out[y * TILE + x] = (int) Math.clamp(Math.round(best * HALO_SCALE), 0, 255);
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

	/** A 64-bit avalanche hash (splitmix64's finalizer). */
	private static long mix(long z) {
		z += 0x9E37_79B9_7F4A_7C15L;
		z = (z ^ (z >>> 30)) * 0xBF58_476D_1CE4_E5B9L;
		z = (z ^ (z >>> 27)) * 0x94D0_49BB_1331_11EBL;
		return z ^ (z >>> 31);
	}

	/** The top 53 bits of a hash as a double in [0, 1). */
	private static double unit(long hash) {
		return (hash >>> 11) * 0x1.0p-53;
	}
}
