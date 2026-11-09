package io.github.mackle449.trimsgalore.client.render.overlay;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class MagmaticMaskTest {
	private static final int SRC = 16;
	private static final int FRAMES = 4;

	/** Synthetic stand-in for the lava animation: a bright diagonal stripe that shifts one column per frame. */
	private static int[][] source() {
		int[][] luma = new int[FRAMES][SRC * SRC];
		for (int f = 0; f < FRAMES; f++) {
			for (int y = 0; y < SRC; y++) {
				for (int x = 0; x < SRC; x++) {
					luma[f][y * SRC + x] = 40 + 100 * (((x + y + f) % SRC) < 4 ? 1 : 0) + (x * 3 % 20);
				}
			}
		}
		return luma;
	}

	private static MagmaticMask mask() {
		return new MagmaticMask(80, SRC, SRC, source());
	}

	private static int[] opaque(int size) {
		int[] a = new int[size * size];
		Arrays.fill(a, 255);
		return a;
	}

	private static int[] frame(MagmaticMask m, int f, int size, int[] trim) {
		int[] out = new int[size * size];
		Arrays.fill(out, -1);
		m.fill(f, size, size, trim, out);
		return out;
	}

	@Test
	void nonTrimPixelsAreAlwaysZero() {
		MagmaticMask m = mask();
		int[] trim = new int[SRC * SRC];
		for (int i = 0; i < trim.length; i++) {
			trim[i] = (i % 3 == 0) ? 0 : 200;
		}
		for (int f = 0; f < m.frameCount(); f++) {
			int[] out = frame(m, f, SRC, trim);
			for (int i = 0; i < out.length; i++) {
				if (trim[i] == 0) {
					assertEquals(0, out[i], "frame " + f + " pixel " + i);
				}
			}
		}
	}

	@Test
	void intensityBoundedStretchedAndFollowsSource() {
		MagmaticMask m = mask();
		int min = 255, max = 0;
		for (int f = 0; f < m.frameCount(); f++) {
			for (int a : frame(m, f, SRC, opaque(SRC))) {
				assertTrue(a >= 0 && a <= 255, "out of range: " + a);
				min = Math.min(min, a);
				max = Math.max(max, a);
			}
		}
		assertEquals(0, min);
		assertEquals(255, max);
		// The source animates, so frames differ, and the animation loops back.
		assertFalse(Arrays.equals(frame(m, 0, SRC, opaque(SRC)), frame(m, 1, SRC, opaque(SRC))));
		assertArrayEquals(frame(m, 1, SRC, opaque(SRC)), frame(m, 1 + m.frameCount(), SRC, opaque(SRC)));
	}

	@Test
	void sourceFramesAreCrossFadedAndLoop() {
		assertEquals(FRAMES * MagmaticMask.STEPS, mask().frameCount());
		// Every source frame appears at its multiple of STEPS (after the shared contrast stretch) and the
		// in-between frames lie strictly between neighbours at a pixel that changes.
		MagmaticMask m = mask();
		int[] a = frame(m, 0, SRC, opaque(SRC));
		int[] b = frame(m, MagmaticMask.STEPS, SRC, opaque(SRC));
		int[] mid = frame(m, MagmaticMask.STEPS / 2, SRC, opaque(SRC));
		boolean changed = false;
		for (int i = 0; i < a.length; i++) {
			assertTrue(mid[i] >= Math.min(a[i], b[i]) && mid[i] <= Math.max(a[i], b[i]));
			changed |= a[i] != b[i];
		}
		assertTrue(changed);
		// Last gap fades back toward frame 0: the frame before the wrap is closer to frame 0 than the one a gap earlier.
		int[] last = frame(m, m.frameCount() - 1, SRC, opaque(SRC));
		int[] early = frame(m, m.frameCount() - MagmaticMask.STEPS, SRC, opaque(SRC));
		long dLast = 0, dEarly = 0;
		for (int i = 0; i < a.length; i++) {
			dLast += Math.abs(last[i] - a[i]);
			dEarly += Math.abs(early[i] - a[i]);
		}
		assertTrue(dLast < dEarly);
		// A single-frame source is static.
		assertEquals(1, new MagmaticMask(80, 2, 2, new int[][] {{0, 50, 100, 255}}).frameCount());
	}

	@Test
	void anyTrimSizeIsSampledAndTiled() {
		MagmaticMask m = mask();
		// Upscaled 2x: each source pixel covers a 2x2 block; same-size output matches the source exactly.
		int[] big = frame(m, 2, SRC * 2, opaque(SRC * 2));
		int[] same = frame(m, 2, SRC, opaque(SRC));
		for (int y = 0; y < SRC * 2; y++) {
			for (int x = 0; x < SRC * 2; x++) {
				assertEquals(same[(y / 2) * SRC + x / 2], big[y * SRC * 2 + x]);
			}
		}
		// Non-square, non-multiple sizes work and stay in range.
		int[] out = new int[5 * 7];
		m.fill(0, 5, 7, new int[5 * 7], out);
		assertArrayEquals(new int[5 * 7], out);
		Arrays.fill(out, -1);
		int[] trim = new int[5 * 7];
		Arrays.fill(trim, 255);
		m.fill(0, 5, 7, trim, out);
		for (int a : out) {
			assertTrue(a >= 0 && a <= 255);
		}
	}

	@Test
	void frameAtIsInRangePeriodicAndDeterministic() {
		MagmaticMask m = mask();
		assertEquals(0, m.frameAt(0));
		assertEquals(0, m.frameAt(4.99));
		assertEquals(1, m.frameAt(5));
		assertEquals(m.frameCount() - 1, m.frameAt(79.99));
		for (double t = -250; t < 250; t += 0.37) {
			int f = m.frameAt(t);
			assertTrue(f >= 0 && f < m.frameCount(), "t=" + t + " -> " + f);
			assertEquals(f, m.frameAt(t), "deterministic");
			assertEquals(f, m.frameAt(t + 80 * 3), "periodic at t=" + t);
		}
		assertEquals(0, m.frameAt(Double.NaN));
	}

	@Test
	void rejectsBadSources() {
		assertThrows(IllegalArgumentException.class, () -> new MagmaticMask(0, SRC, SRC, source()));
		assertThrows(IllegalArgumentException.class, () -> new MagmaticMask(80, SRC, SRC, new int[0][]));
		assertThrows(IllegalArgumentException.class, () -> new MagmaticMask(80, SRC, SRC, new int[][] {new int[3]}));
	}
}
