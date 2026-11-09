package io.github.mackle449.trimsgalore.tools;

import static io.github.mackle449.trimsgalore.tools.TwinklingAnimationGenerator.DENSITY;
import static io.github.mackle449.trimsgalore.tools.TwinklingAnimationGenerator.DURATION_FRAMES;
import static io.github.mackle449.trimsgalore.tools.TwinklingAnimationGenerator.FRAMES;
import static io.github.mackle449.trimsgalore.tools.TwinklingAnimationGenerator.SEED;
import static io.github.mackle449.trimsgalore.tools.TwinklingAnimationGenerator.TILE;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

class TwinklingAnimationGeneratorTest {
	private static final Path ASSET = Path.of("src/main/resources/assets/trimsgalore/textures/overlay/twinkling.png");

	private static int[][] shipped() {
		return TwinklingAnimationGenerator.generate(TILE, FRAMES, DENSITY, DURATION_FRAMES, SEED);
	}

	private static double lit(int[] frame) {
		return Arrays.stream(frame).filter(v -> v > 0).count() / (double) frame.length;
	}

	@Test
	void deterministic() {
		int[][] a = shipped();
		int[][] b = shipped();
		for (int f = 0; f < FRAMES; f++) {
			assertArrayEquals(a[f], b[f], "frame " + f);
		}
		assertFalse(Arrays.deepEquals(a, TwinklingAnimationGenerator.generate(TILE, FRAMES, DENSITY, DURATION_FRAMES, SEED + 1)));
	}

	@Test
	void litFractionPerFrameIsAroundDensity() {
		int[][] frames = shipped();
		double sum = 0;
		for (int f = 0; f < FRAMES; f++) {
			double lit = lit(frames[f]);
			// 1024 pixels: one frame's standard deviation is ~0.014, so 0.06 is > 4 sigma.
			assertEquals(DENSITY, lit, 0.06, "frame " + f);
			sum += lit;
		}
		assertEquals(DENSITY, sum / FRAMES, 0.02, "loop average");
		// Other inputs too: the generator takes density and duration.
		int[][] sparse = TwinklingAnimationGenerator.generate(64, 30, 0.08f, 5, 7L);
		for (int[] frame : sparse) {
			assertEquals(0.08, lit(frame), 0.03);
		}
	}

	@Test
	void loopIsSeamlessWithNoFrameWhereEverythingPops() {
		int[][] frames = shipped();
		// Expected starts (and ends) per frame: density / (duration - 1) of the pixels (~8%); the wrap (last -> first)
		// is a normal transition, not a reset.
		double expected = DENSITY / (DURATION_FRAMES - 1);
		for (int f = 0; f < FRAMES; f++) {
			int[] from = frames[f];
			int[] to = frames[(f + 1) % FRAMES];
			int starts = 0;
			int ends = 0;
			for (int p = 0; p < from.length; p++) {
				if (from[p] == 0 && to[p] > 0) {
					starts++;
				} else if (from[p] > 0 && to[p] == 0) {
					ends++;
				}
			}
			assertEquals(expected, starts / (double) from.length, 0.05, "sparkles starting at " + f + " -> " + (f + 1) % FRAMES);
			assertEquals(expected, ends / (double) from.length, 0.05, "sparkles ending at " + f + " -> " + (f + 1) % FRAMES);
		}
		// Shapes continue across the wrap too: see everySparkleRisesFromZeroAndFallsBackToZero.
	}

	@Test
	void envelopeIsZeroAtTheStartAndPeaksMidway() {
		for (int d : new int[] {2, 4, 6, 8, 16}) {
			assertEquals(0, TwinklingAnimationGenerator.intensity(0, d), "start of a " + d + "-frame sparkle");
			assertEquals(255, TwinklingAnimationGenerator.intensity(d / 2, d), "middle of a " + d + "-frame sparkle");
			assertEquals(0, TwinklingAnimationGenerator.intensity(d, d), "end of a " + d + "-frame sparkle");
			for (int k = 1; k <= d / 2; k++) {
				assertTrue(TwinklingAnimationGenerator.intensity(k, d) > TwinklingAnimationGenerator.intensity(k - 1, d), "rises at " + k + "/" + d);
				assertEquals(TwinklingAnimationGenerator.intensity(k, d), TwinklingAnimationGenerator.intensity(d - k, d), "symmetric at " + k + "/" + d);
			}
		}
		assertArrayEquals(new int[] {0, 127, 255, 127},
			new int[] {TwinklingAnimationGenerator.intensity(0, 4), TwinklingAnimationGenerator.intensity(1, 4),
				TwinklingAnimationGenerator.intensity(2, 4), TwinklingAnimationGenerator.intensity(3, 4)});
	}

	@Test
	void everySparkleRisesFromZeroAndFallsBackToZero() {
		int[][] frames = shipped();
		for (int p = 0; p < TILE * TILE; p++) {
			for (int f = 0; f < FRAMES; f++) {
				int v = frames[f][p];
				int next = frames[(f + 1) % FRAMES][p];
				assertTrue(v == 0 || v == 127 || v == 255, "intensity " + v);
				// 0 -> 127 -> 255 -> 127 -> 0, across the wrap too: no hard onset, no cut-off.
				if (v == 127) {
					int prev = frames[(f + FRAMES - 1) % FRAMES][p];
					assertTrue((prev == 0 && next == 255) || (prev == 255 && next == 0), "pixel " + p + " frame " + f);
				}
				if (v == 255) {
					assertEquals(127, next);
				}
			}
		}
	}

	@Test
	void rejectsInputsThatBreakTheLoop() {
		assertThrows(IllegalArgumentException.class, () -> TwinklingAnimationGenerator.generate(32, 30, 0.25f, 4, 1));
		assertThrows(IllegalArgumentException.class, () -> TwinklingAnimationGenerator.generate(32, 32, 0f, 4, 1));
		assertThrows(IllegalArgumentException.class, () -> TwinklingAnimationGenerator.generate(32, 32, 0.25f, 1, 1));
		assertThrows(IllegalArgumentException.class, () -> TwinklingAnimationGenerator.generate(32, 32, 0.8f, 4, 1));
	}

	@Test
	void committedAssetMatchesTheGenerator() throws IOException {
		BufferedImage image = ImageIO.read(ASSET.toFile());
		assertEquals(TILE, image.getWidth());
		assertEquals(TILE * FRAMES, image.getHeight());
		int[][] frames = shipped();
		for (int f = 0; f < FRAMES; f++) {
			for (int p = 0; p < TILE * TILE; p++) {
				int gray = image.getRaster().getSample(p % TILE, f * TILE + p / TILE, 0);
				assertEquals(frames[f][p], gray, "regenerate with ./gradlew generateTwinklingAnimation (frame " + f + ", pixel " + p + ")");
			}
		}
		JsonObject meta = JsonParser.parseString(Files.readString(Path.of(ASSET + ".mcmeta"))).getAsJsonObject();
		assertEquals(TwinklingAnimationGenerator.FRAME_TIME, meta.getAsJsonObject("animation").get("frametime").getAsInt());
		assertTrue(meta.getAsJsonObject("animation").get("interpolate").getAsBoolean());
	}
}
