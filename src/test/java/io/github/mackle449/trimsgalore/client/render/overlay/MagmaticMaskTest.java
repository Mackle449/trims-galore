package io.github.mackle449.trimsgalore.client.render.overlay;

import static org.junit.jupiter.api.Assertions.*;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

class MagmaticMaskTest {
	private static final int S = 64;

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

	/** Intensity-weighted mean diagonal coordinate, or NaN when the frame is empty. */
	private static double centroid(int[] out, int size) {
		double sum = 0, weight = 0;
		for (int y = 0; y < size; y++) {
			for (int x = 0; x < size; x++) {
				int a = out[y * size + x];
				sum += a * ((x + 0.5) / size + (y + 0.5) / size) / 2;
				weight += a;
			}
		}
		return weight == 0 ? Double.NaN : sum / weight;
	}

	@Test
	void nonTrimPixelsAreAlwaysZero() {
		MagmaticMask m = new MagmaticMask(80, 0.25f);
		int[] trim = new int[S * S];
		for (int i = 0; i < trim.length; i++) {
			trim[i] = (i % 3 == 0) ? 0 : 200;
		}
		for (int f = 0; f < m.frameCount(); f++) {
			int[] out = frame(m, f, S, trim);
			for (int i = 0; i < out.length; i++) {
				if (trim[i] == 0) {
					assertEquals(0, out[i], "frame " + f + " pixel " + i);
				}
			}
		}
	}

	@Test
	void bandMovesMonotonicallyAndWraps() {
		MagmaticMask m = new MagmaticMask(80, 0.25f);
		int[] trim = opaque(S);
		double prev = -1;
		int visible = 0;
		for (int f = 0; f < m.frameCount(); f++) {
			if (f > 0) {
				assertTrue(m.centerAt(f) > m.centerAt(f - 1), "center advances at frame " + f);
			}
			double c = centroid(frame(m, f, S, trim), S);
			if (Double.isNaN(c)) {
				continue;
			}
			visible++;
			assertTrue(c > prev, "frame " + f + " centroid " + c + " not after " + prev);
			prev = c;
		}
		assertTrue(visible >= 30, "band visible in " + visible + " frames");
		// Loop start: band fully off the texture, and frames wrap.
		assertTrue(Double.isNaN(centroid(frame(m, 0, S, trim), S)));
		assertArrayEquals(frame(m, 3, S, trim), frame(m, 3 + m.frameCount(), S, trim));
		assertEquals(m.centerAt(0), m.centerAt(m.frameCount()), 1e-12);
		// Mid-loop the band is centered on the diagonal's midpoint.
		assertEquals(0.5, centroid(frame(m, m.frameCount() / 2, S, trim), S), 0.03);
	}

	@Test
	void bandWidthTracksWidthParameter() {
		int[] trim = opaque(S);
		double prev = 0;
		for (float w : new float[] {0.1f, 0.2f, 0.3f, 0.5f}) {
			MagmaticMask m = new MagmaticMask(80, w);
			int[] out = frame(m, m.frameCount() / 2, S, trim);
			double min = 2, max = -1;
			for (int y = 0; y < S; y++) {
				for (int x = 0; x < S; x++) {
					if (out[y * S + x] > 0) {
						double d = ((x + 0.5) / S + (y + 0.5) / S) / 2;
						min = Math.min(min, d);
						max = Math.max(max, d);
					}
				}
			}
			double extent = max - min;
			assertEquals(w, extent, w * 0.45, "extent for width " + w);
			assertTrue(extent > prev, "extent grows with width");
			prev = extent;
		}
	}

	@Test
	void intensityBoundedAndPeaksNearFull() {
		for (float w : new float[] {0.05f, 0.25f, 1f}) {
			MagmaticMask m = new MagmaticMask(80, w);
			int peak = 0;
			for (int f = 0; f < m.frameCount(); f++) {
				for (int a : frame(m, f, 16, opaque(16))) {
					assertTrue(a >= 0 && a <= 255, "out of range: " + a);
					peak = Math.max(peak, a);
				}
			}
			assertTrue(peak >= 235, "peak " + peak + " for width " + w);
		}
	}

	@Test
	void frameAtIsInRangePeriodicAndDeterministic() {
		MagmaticMask m = new MagmaticMask(80, 0.25f);
		assertEquals(0, m.frameAt(0));
		assertEquals(0, m.frameAt(1.99));
		assertEquals(1, m.frameAt(2));
		assertEquals(m.frameCount() - 1, m.frameAt(79.99));
		for (double t = -250; t < 250; t += 0.37) {
			int f = m.frameAt(t);
			assertTrue(f >= 0 && f < m.frameCount(), "t=" + t + " -> " + f);
			assertEquals(f, m.frameAt(t), "deterministic");
			assertEquals(f, m.frameAt(t + 80 * 3), "periodic at t=" + t);
		}
		assertEquals(0, m.frameAt(Double.NaN));
		assertThrows(IllegalArgumentException.class, () -> new MagmaticMask(0, 0.25f));
	}

	@Test
	void fillIsDeterministic() {
		MagmaticMask m = new MagmaticMask(80, 0.25f);
		assertArrayEquals(frame(m, 17, 16, opaque(16)), frame(m, 17, 16, opaque(16)));
	}
}
