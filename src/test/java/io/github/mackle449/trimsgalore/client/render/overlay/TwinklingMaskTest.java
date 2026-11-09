package io.github.mackle449.trimsgalore.client.render.overlay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.tools.TwinklingAnimationGenerator;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import java.util.Arrays;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class TwinklingMaskTest {
	/** 2x2 tiles, 3 frames: frame f, pixel p has intensity 10 * f + p + 1 (all distinct, never 0). */
	private static TwinklingMask tiny(int frameTime) {
		int[][] frames = new int[3][4];
		for (int f = 0; f < 3; f++) {
			for (int p = 0; p < 4; p++) {
				frames[f][p] = 10 * f + p + 1;
			}
		}
		return new TwinklingMask("tiny", 2, frameTime, frames);
	}

	/** The shipped loop as the client loads it (its .mcmeta says interpolate). */
	private static TwinklingMask shipped() {
		int[][] frames = TwinklingAnimationGenerator.generate(TwinklingAnimationGenerator.TILE, TwinklingAnimationGenerator.FRAMES,
			TwinklingAnimationGenerator.DENSITY, TwinklingAnimationGenerator.DURATION_FRAMES, TwinklingAnimationGenerator.SEED);
		return new TwinklingMask("shipped", TwinklingAnimationGenerator.TILE, TwinklingAnimationGenerator.FRAME_TIME, frames, true);
	}

	@Test
	void samplesTheTileAtXModTileYModTile() {
		TwinklingMask mask = tiny(1);
		int w = 5;
		int h = 3;
		int[] trim = new int[w * h];
		Arrays.fill(trim, 255);
		int[] out = new int[w * h];
		mask.fill(1, w, h, trim, out);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int tilePixel = (y % 2) * 2 + x % 2;
				assertEquals(10 + tilePixel + 1, out[y * w + x], "pixel " + x + "," + y);
			}
		}
	}

	@Test
	void nonTrimPixelsAreAlwaysZero() {
		TwinklingMask mask = shipped();
		int w = 64;
		int h = 32;
		int[] trim = new int[w * h];
		for (int i = 0; i < trim.length; i++) {
			trim[i] = i % 3 == 0 ? (i % 2 == 0 ? 255 : 128) : 0;
		}
		int[] out = new int[w * h];
		boolean sawLit = false;
		for (int f = 0; f < mask.frameCount(); f++) {
			Arrays.fill(out, -7); // every pixel must be written
			mask.fill(f, w, h, trim, out);
			for (int p = 0; p < out.length; p++) {
				if (trim[p] == 0) {
					assertEquals(0, out[p], "non-trim pixel " + p + " frame " + f);
				} else {
					assertTrue(out[p] >= 0 && out[p] <= 255);
					sawLit |= out[p] > 0;
				}
			}
		}
		assertTrue(sawLit);
	}

	@Test
	void frameAtUsesFrameTimeAndWraps() {
		TwinklingMask mask = tiny(2);
		assertEquals(3, mask.frameCount());
		assertEquals(6, mask.loopTicks());
		assertEquals(0, mask.frameAt(0));
		assertEquals(0, mask.frameAt(1.99));
		assertEquals(1, mask.frameAt(2));
		assertEquals(2, mask.frameAt(5.5));
		assertEquals(0, mask.frameAt(6));
		assertEquals(2, mask.frameAt(-0.5));
		assertEquals(0, mask.frameAt(Double.NaN));
		for (double t = -100; t < 100; t += 0.37) {
			int f = mask.frameAt(t);
			assertTrue(f >= 0 && f < 3, "frame " + f + " at " + t);
			assertEquals(f, mask.frameAt(t + mask.loopTicks()), "periodic at " + t);
		}
		assertTrue(mask.frameAt(1e15) >= 0);
		// fill accepts any frame number and wraps it.
		int[] trim = {255, 255, 255, 255};
		int[] a = new int[4];
		int[] b = new int[4];
		mask.fill(4, 2, 2, trim, a);
		mask.fill(1, 2, 2, trim, b);
		assertArrayEquals(b, a);
	}

	@Test
	void framesOfTheShippedLoopDiffer() {
		TwinklingMask mask = shipped();
		int[] trim = new int[64 * 32];
		Arrays.fill(trim, 255);
		int[] previous = null;
		for (int f = 0; f <= mask.frameCount(); f++) {
			int[] out = new int[trim.length];
			mask.fill(f, 64, 32, trim, out);
			if (previous != null) {
				assertFalse(Arrays.equals(previous, out), "frame " + f + " equals the previous one");
			}
			previous = out;
		}
	}

	@Test
	void interpolationCrossFadesInSubStepsAndWraps() {
		TwinklingMask mask = new TwinklingMask("fade", 1, 2, new int[][] {{0}, {200}, {100}}, true);
		assertEquals(3 * TwinklingMask.SUB_STEPS, mask.frameCount());
		assertEquals(6, mask.loopTicks());
		int[] expected = {0, 50, 100, 150, 200, 175, 150, 125, 100, 75, 50, 25}; // 100 -> 0 across the wrap
		for (int f = 0; f < expected.length; f++) {
			int[] out = new int[1];
			mask.fill(f, 1, 1, new int[] {255}, out);
			assertEquals(expected[f], out[0], "sub-frame " + f);
		}
		// frameAt picks the sub-step from the fractional time: 2 ticks per frame, 4 steps = a step per half tick.
		assertEquals(0, mask.frameAt(0.49));
		assertEquals(1, mask.frameAt(0.5));
		assertEquals(5, mask.frameAt(2.5));
		assertEquals(11, mask.frameAt(5.99));
		assertEquals(0, mask.frameAt(6));
		assertEquals(11, mask.frameAt(-0.1));
	}

	@Test
	void interpolatedShippedLoopIsSmooth() {
		TwinklingMask mask = shipped();
		assertEquals(TwinklingAnimationGenerator.FRAMES * TwinklingMask.SUB_STEPS, mask.frameCount());
		int w = 32;
		int[] trim = new int[w * w];
		Arrays.fill(trim, 255);
		int[] previous = new int[trim.length];
		mask.fill(mask.frameCount() - 1, w, w, trim, previous);
		int maxDelta = 0;
		for (int f = 0; f < mask.frameCount(); f++) { // includes the wrap from the last sub-frame to frame 0
			int[] out = new int[trim.length];
			mask.fill(f, w, w, trim, out);
			for (int p = 0; p < out.length; p++) {
				maxDelta = Math.max(maxDelta, Math.abs(out[p] - previous[p]));
			}
			previous = out;
		}
		assertTrue(maxDelta <= 64, "max per-pixel step between consecutive frames " + maxDelta + "/255");
	}

	@Test
	void parsesAVerticalStripOfSquareFrames() {
		int[] strip = new int[2 * 6];
		for (int i = 0; i < strip.length; i++) {
			strip[i] = i * 20;
		}
		TwinklingMask mask = TwinklingMask.fromStrip("strip", 2, 6, strip, 3, false);
		assertEquals(3, mask.frameCount());
		assertEquals(2, mask.tile());
		int[] out = new int[4];
		mask.fill(2, 2, 2, new int[] {1, 1, 1, 1}, out);
		assertArrayEquals(new int[] {160, 180, 200, 220}, out);
		assertThrows(IllegalArgumentException.class, () -> TwinklingMask.fromStrip("bad", 2, 5, new int[10], 1, false));
		assertThrows(IllegalArgumentException.class, () -> TwinklingMask.fromStrip("wide", 4, 2, new int[8], 1, false));
		assertThrows(IllegalArgumentException.class, () -> TwinklingMask.fromStrip("short", 2, 4, new int[7], 1, false));
		assertThrows(IllegalArgumentException.class, () -> new TwinklingMask("t", 2, 0, new int[1][4]));
		assertThrows(IllegalArgumentException.class, () -> mask.fill(0, 4, 4, new int[15], new int[16]));
	}

	@Test
	void identityEqualitySoReloadedAnimationsNeverShareFrames() {
		TwinklingMask a = tiny(1);
		assertEquals(a, a);
		assertNotEquals(a, tiny(1));
	}

	@Test
	void styleRendererGivesNoOverlayForNonTwinklingEffects() {
		// Twinkling's mask comes from the resource manager; the client GameTest covers it.
		assertEquals(Optional.empty(), StyleRenderer.overlay(new StyleEffect.Pulsing(40, 1f, 0.75f)));
		assertEquals(Optional.empty(), StyleRenderer.overlay(new StyleEffect.Glowing()));
		assertEquals(Optional.empty(), StyleRenderer.overlay(new StyleEffect.Magmatic(80, 0.25f)));
		assertEquals(Optional.empty(), StyleRenderer.overlay(Optional.empty()));
	}
}
