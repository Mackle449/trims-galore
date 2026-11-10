package io.github.mackle449.trimsgalore.tools;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import javax.imageio.ImageIO;

/**
 * Generates the twinkling style's sparkle loop, {@code assets/trimsgalore/textures/overlay/twinkling.png} (+ its
 * {@code .mcmeta}): a vertical strip of {@code frames} square {@code tile x tile} grayscale frames, gray = sparkle
 * intensity. Run once and commit the output; the client only samples it (resource packs may replace it).
 *
 * <p>Regenerate: {@code ./gradlew generateTwinklingAnimation} (defaults below), or with inputs:
 * {@code ./gradlew generateTwinklingAnimation --args="<out.png> <density> <durationFrames> [seed]"}.
 * {@code TwinklingAnimationGeneratorTest} fails if the committed asset no longer matches the defaults.
 *
 * <p>Pattern: every pixel gets a hashed phase offset in [0, durationFrames) and its time is cut into slots of
 * {@code durationFrames}; in each slot it sparkles iff a hash of (seed, pixel, slot) is below
 * {@code density * D / (D - 1)} (D = durationFrames). A sparkle's envelope is {@code 255 * sin^2(pi * k / D)} for
 * k = 0..D-1: exactly 0 at k = 0 (no hard onset; every sparkle starts and ends dark) and 255 mid-way, so it is
 * visibly lit on D - 1 of its D frames, which the slot probability compensates: about {@code density} of the
 * pixels are lit on every frame and about {@code density / (D - 1)} start a sparkle (no frame where everything pops
 * at once). {@code frames} is a whole number of slots, so the last frame flows into the first. The client also
 * cross-fades between frames ({@code "interpolate": true}).
 *
 * <p>Halo (user, 2026-11-09: lone sparkles looked jarring): each frame's sparkle centres are softened with
 * {@link #halo}, a weighted 3x3 max (centre 1.0, orthogonal 0.35, diagonal 0.15) that wraps at the tile edges so
 * the tile stays seamless, then scaled by {@link #HALO_SCALE} (0.54). {@code density} counts sparkle centres ({@link #centres}).
 * Deterministic and original (pure arithmetic, no source art).
 */
public final class TwinklingAnimationGenerator {
	public static final int TILE = 32;
	public static final int FRAMES = 32;
	/** Ticks per frame (written to the .mcmeta): 32 frames x 2 ticks = a 3.2 s loop. */
	public static final int FRAME_TIME = 2;
	public static final float DENSITY = 0.25f;
	/** Frames per sparkle: 4 frames = 8 ticks, centre envelope 0, 127, 255, 127 (0, 69, 138, 69 after the halo). */
	public static final int DURATION_FRAMES = 4;
	public static final long SEED = 0x7472_696D_5F67_616CL; // "trim_gal"

	private TwinklingAnimationGenerator() {
	}

	public static final double HALO_ORTHOGONAL = 0.35;
	public static final double HALO_DIAGONAL = 0.15;
	public static final double HALO_SCALE = 0.54; // (user, 2026-11-09: 60% strength, was 0.9)

	/** The shipped loop's frames: {@link #centres} softened by {@link #halo}. */
	public static int[][] generate(int tile, int frames, float density, int durationFrames, long seed) {
		return halo(centres(tile, frames, density, durationFrames, seed), tile);
	}

	/**
	 * Each frame's pixel = {@code HALO_SCALE * max(weight * neighbour)} over its 3x3 neighbourhood (centre 1, orthogonal
	 * {@link #HALO_ORTHOGONAL}, diagonal {@link #HALO_DIAGONAL}), wrapping at the tile edges; clamped to [0, 255].
	 */
	public static int[][] halo(int[][] frames, int tile) {
		int[][] out = new int[frames.length][tile * tile];
		for (int f = 0; f < frames.length; f++) {
			int[] in = frames[f];
			for (int y = 0; y < tile; y++) {
				for (int x = 0; x < tile; x++) {
					double best = 0;
					for (int dy = -1; dy <= 1; dy++) {
						for (int dx = -1; dx <= 1; dx++) {
							double weight = dx == 0 && dy == 0 ? 1.0 : (dx == 0 || dy == 0 ? HALO_ORTHOGONAL : HALO_DIAGONAL);
							int q = Math.floorMod(y + dy, tile) * tile + Math.floorMod(x + dx, tile);
							best = Math.max(best, in[q] * weight);
						}
					}
					out[f][y * tile + x] = (int) Math.clamp(Math.round(best * HALO_SCALE), 0, 255);
				}
			}
		}
		return out;
	}

	/**
	 * The sparkle centres before the halo: each frame {@code tile * tile} intensities in [0, 255] (row-major).
	 *
	 * @throws IllegalArgumentException if {@code frames} is not a multiple of {@code durationFrames} (the loop
	 *                                  would not be seamless) or a parameter is out of range
	 */
	public static int[][] centres(int tile, int frames, float density, int durationFrames, long seed) {
		if (tile < 1 || frames < 1 || durationFrames < 2 || frames % durationFrames != 0) {
			throw new IllegalArgumentException("need tile, frames >= 1, durationFrames >= 2 and frames % durationFrames == 0, got "
				+ tile + ", " + frames + ", " + durationFrames);
		}
		double slotChance = density * durationFrames / (durationFrames - 1.0);
		if (!(density > 0 && slotChance <= 1)) {
			throw new IllegalArgumentException("density must be in (0, (D - 1) / D], got " + density);
		}
		int slots = frames / durationFrames;
		int saltOffset = (int) seed;
		int saltSlot = (int) (seed >>> 32);
		int[][] out = new int[frames][tile * tile];
		for (int p = 0; p < tile * tile; p++) {
			int offset = Integer.remainderUnsigned(mix(p, saltOffset), durationFrames);
			for (int f = 0; f < frames; f++) {
				int t = f + offset;
				int slot = (t / durationFrames) % slots;
				boolean lit = unit(mix(p * 31 + slot, saltSlot)) < slotChance;
				out[f][p] = lit ? intensity(t % durationFrames, durationFrames) : 0;
			}
		}
		return out;
	}

	/** A sparkle's eased envelope {@code k} frames into its {@code duration}: {@code 255 * sin^2(pi * k / duration)}. */
	public static int intensity(int k, int duration) {
		int half = Math.min(k, duration - k); // exact symmetry (sin(pi - x) rounds differently in floating point)
		double s = Math.sin(Math.PI * half / duration);
		return (int) Math.clamp(Math.round(255 * s * s), 0, 255);
	}

	/** A 32-bit avalanche hash (murmur3's finalizer) of {@code value} and {@code salt}. */
	private static int mix(int value, int salt) {
		int h = value * 0x9E3779B9 + salt;
		h ^= h >>> 16;
		h *= 0x85EBCA6B;
		h ^= h >>> 13;
		h *= 0xC2B2AE35;
		h ^= h >>> 16;
		return h;
	}

	/** The top 24 bits of a hash as a float in [0, 1). */
	private static float unit(int hash) {
		return (hash >>> 8) / (float) (1 << 24);
	}

	/** The frames as a vertical strip, gray = intensity. */
	public static BufferedImage strip(int[][] frames, int tile) {
		BufferedImage image = new BufferedImage(tile, tile * frames.length, BufferedImage.TYPE_BYTE_GRAY);
		for (int f = 0; f < frames.length; f++) {
			for (int p = 0; p < tile * tile; p++) {
				image.getRaster().setSample(p % tile, f * tile + p / tile, 0, frames[f][p]);
			}
		}
		return image;
	}

	/** Writes {@code out} and {@code out.mcmeta}. Args: {@code <out.png> [density] [durationFrames] [seed]}. */
	public static void main(String[] args) throws IOException {
		if (args.length < 1) {
			throw new IllegalArgumentException("usage: <out.png> [density] [durationFrames] [seed]");
		}
		Path out = Path.of(args[0]);
		float density = args.length > 1 ? Float.parseFloat(args[1]) : DENSITY;
		int duration = args.length > 2 ? Integer.parseInt(args[2]) : DURATION_FRAMES;
		long seed = args.length > 3 ? Long.decode(args[3]) : SEED;
		int[][] frames = generate(TILE, FRAMES, density, duration, seed);
		Files.createDirectories(out.toAbsolutePath().getParent());
		ImageIO.write(strip(frames, TILE), "png", out.toFile());
		String meta = String.format(Locale.ROOT, """
			{
				"animation": {
					"frametime": %d,
					"interpolate": true
				},
				"trimsgalore:generator": {
					"tool": "TwinklingAnimationGenerator",
					"density": %s,
					"duration_frames": %d,
					"seed": "0x%016X"
				}
			}
			""", FRAME_TIME, density, duration, seed);
		Files.writeString(Path.of(out + ".mcmeta"), meta, StandardCharsets.UTF_8);
		System.out.println("Wrote " + out + " (" + TILE + "x" + TILE + " x " + FRAMES + " frames, density " + density
			+ ", " + duration + " frames per sparkle)");
	}
}
