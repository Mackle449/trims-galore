package io.github.mackle449.trimsgalore.client.render.overlay;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.StyleEffect;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TwinklingMaskTest {
	private static final TwinklingMask DEFAULT = new TwinklingMask(StyleEffect.Twinkling.DEFAULT_SPARKLES_PER_TICK, 8);

	@Test
	void sameInputsGiveTheSameOutput() {
		long step = 12_345;
		assertArrayEquals(DEFAULT.tile(step), new TwinklingMask(StyleEffect.Twinkling.DEFAULT_SPARKLES_PER_TICK, 8).tile(step));
		int w = 70;
		int h = 40;
		int[] trim = new int[w * h];
		java.util.Arrays.fill(trim, 255);
		int[] a = new int[w * h];
		int[] b = new int[w * h];
		DEFAULT.fill(step, w, h, trim, a);
		DEFAULT.fill(step, w, h, trim, b);
		assertArrayEquals(a, b);
		assertFalse(java.util.Arrays.equals(a, new int[w * h]), "something sparkles");
		assertEquals(new TwinklingMask(StyleEffect.Twinkling.DEFAULT_SPARKLES_PER_TICK, 8), DEFAULT);
	}

	@Test
	void onlyTrimPixelsLightAndTheTileRepeatsAcrossTheTexture() {
		int w = 130;
		int h = 70;
		int[] trim = new int[w * h];
		for (int i = 0; i < trim.length; i++) {
			trim[i] = i % 3 == 0 ? 0 : 255;
		}
		int[] out = new int[w * h];
		DEFAULT.fill(500, w, h, trim, out);
		int[] tile = DEFAULT.tile(500);
		for (int y = 0; y < h; y++) {
			for (int x = 0; x < w; x++) {
				int p = y * w + x;
				assertEquals(trim[p] == 0 ? 0 : tile[(y % TwinklingMask.TILE) * TwinklingMask.TILE + x % TwinklingMask.TILE], out[p]);
			}
		}
	}

	@Test
	void litShareMatchesTheSparkleRate() {
		for (float rate : new float[] {3f, 32f / 3f, 20f}) {
			TwinklingMask mask = new TwinklingMask(rate, 8);
			// each texel starts rate / 256 sparkles per tick, each lit on L - 1 of its L half-tick steps
			double density = rate / 256 * (mask.sparkleSteps() - 1) / 2.0;
			long lit = 0;
			long total = 0;
			for (int px = 0; px < 256; px++) {
				for (long step = 0; step < 4000; step += 3) {
					total++;
					if (mask.centre(px, step) > 0) {
						lit++;
					}
				}
			}
			assertEquals(density, lit / (double) total, 0.03, "rate " + rate);
		}
	}

	@Test
	void aPixelsSparklesNeverRepeatWithAPeriodUpToTenCycles() {
		int px = 777;
		int cycles = 300;
		List<TwinklingMask.Sparkle> sequence = new ArrayList<>();
		for (long c = -50; c < cycles; c++) {
			sequence.add(DEFAULT.sparkle(px, c));
		}
		for (int period = 1; period <= 10; period++) {
			boolean repeats = true;
			for (int i = 0; i + period < sequence.size() && repeats; i++) {
				repeats = sequence.get(i).equals(sequence.get(i + period));
			}
			assertFalse(repeats, "repeats with period " + period);
		}
		long fired = sequence.stream().filter(TwinklingMask.Sparkle::fires).count();
		assertTrue(fired > 0 && fired < sequence.size(), "some cycles fire, some don't");
	}

	@Test
	void envelopeIsZeroAtEachSparkleStartAndEnd() {
		for (int ticks : new int[] {1, 4, 8, 30}) {
			TwinklingMask mask = new TwinklingMask(StyleEffect.Twinkling.DEFAULT_SPARKLES_PER_TICK, ticks);
			int length = mask.sparkleSteps();
			assertEquals(0, mask.envelope(0));
			assertEquals(0, mask.envelope(length));
			assertEquals(255, mask.envelope(length / 2));
			int cycleSteps = mask.cycleSteps();
			int checked = 0;
			for (long cycle = 0; cycle < 400 && checked < 10; cycle++) {
				TwinklingMask.Sparkle s = mask.sparkle(5, cycle);
				if (!s.fires()) {
					continue;
				}
				long begin = cycle * cycleSteps + s.start() - mask.cycleOffset(5);
				assertEquals(0, mask.centre(5, begin), "start, " + ticks + " ticks");
				assertEquals(0, mask.centre(5, begin + length), "end, " + ticks + " ticks");
				if (length > 2 && length <= 16) { // longer sparkles ease in below one intensity level
					assertTrue(mask.centre(5, begin + 1) > 0, "rises");
					assertTrue(mask.centre(5, begin + length - 1) > 0, "last lit step");
				}
				checked++;
			}
			assertEquals(10, checked);
		}
	}

	@Test
	void frameAtMovesInHalfTickSteps() {
		assertEquals(0, DEFAULT.frameAt(0));
		assertEquals(0, DEFAULT.frameAt(0.49));
		assertEquals(1, DEFAULT.frameAt(0.5));
		assertEquals(20, DEFAULT.frameAt(10.0));
		assertEquals(-1, DEFAULT.frameAt(-0.1));
		assertEquals(0, DEFAULT.frameAt(Double.NaN));
		assertTrue(DEFAULT.frameAt(1e12) > DEFAULT.frameAt(1e12 - 1)); // keeps growing, no wrap
	}

	@Test
	void rejectsBadParameters() {
		assertThrows(IllegalArgumentException.class, () -> new TwinklingMask(0f, 8));
		assertThrows(IllegalArgumentException.class, () -> new TwinklingMask(10f, 0));
	}
}
