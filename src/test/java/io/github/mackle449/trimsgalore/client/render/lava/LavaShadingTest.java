package io.github.mackle449.trimsgalore.client.render.lava;

import static org.junit.jupiter.api.Assertions.*;

import io.github.mackle449.trimsgalore.trim.TrimPalette;
import org.junit.jupiter.api.Test;

class LavaShadingTest {
	/** A blue palette, light to dark (index 0 lightest). */
	private static final TrimPalette BLUE = TrimPalette.of(
		0xFFD8E6FF, 0xFFA8C4F2, 0xFF7BA0E0, 0xFF557FC8, 0xFF3A62AA, 0xFF284A8C, 0xFF1B336B, 0xFF10204A);

	private static double hue(double[] lab) {
		return Math.atan2(lab[2], lab[1]);
	}

	private static double hueDistance(double a, double b) {
		double d = Math.abs(a - b) % (2 * Math.PI);
		return d > Math.PI ? 2 * Math.PI - d : d;
	}

	@Test
	void shadeMappingRunsFromLightestToIndexFiveNeverTheDarkest() {
		assertEquals(0.0, LavaShading.shadeIndex(1), 1e-12);
		assertEquals(5.0, LavaShading.shadeIndex(0), 1e-12);
		assertEquals(2.5, LavaShading.shadeIndex(0.5), 1e-12);
		assertEquals(BLUE.color(0), LavaShading.shadeAt(BLUE, LavaShading.shadeIndex(1)));
		assertEquals(BLUE.color(5), LavaShading.shadeAt(BLUE, LavaShading.shadeIndex(0)));
		assertNotEquals(BLUE.color(7), LavaShading.shadeAt(BLUE, LavaShading.shadeIndex(0)));
		// Whole indices are the palette color; fractions interpolate in OKLab between the neighbours.
		assertEquals(BLUE.color(3), LavaShading.shadeAt(BLUE, 3));
		double[] lo = LavaShading.lab(BLUE.color(2));
		double[] hi = LavaShading.lab(BLUE.color(3));
		double[] mid = LavaShading.lab(LavaShading.shadeAt(BLUE, 2.5));
		for (int c = 0; c < 3; c++) {
			assertEquals((lo[c] + hi[c]) / 2, mid[c], 0.01, "OKLab channel " + c);
		}
		// Darker lava never gets lighter.
		double last = 2;
		for (double v = 1; v >= 0; v -= 0.05) {
			double l = LavaShading.lab(LavaShading.shadeAt(BLUE, LavaShading.shadeIndex(v)))[0];
			assertTrue(l <= last + 1e-9, "lightness at v=" + v);
			last = l;
		}
		// Out of range clamps.
		assertEquals(BLUE.color(7), LavaShading.shadeAt(BLUE, 99));
		assertEquals(BLUE.color(0), LavaShading.shadeAt(BLUE, -3));
	}

	@Test
	void glowCurveIsASmoothstepFromPointEightToOne() {
		assertEquals(0.0, LavaShading.glow(0), 1e-12);
		assertEquals(0.0, LavaShading.glow(0.8), 1e-12);
		assertEquals(1.0, LavaShading.glow(1), 1e-12);
		assertEquals(0.5, LavaShading.glow(0.9), 1e-12);
		assertEquals(0.0, LavaShading.glow(-1), 1e-12);
		assertEquals(1.0, LavaShading.glow(2), 1e-12);
		double last = -1;
		for (double v = 0; v <= 1.0001; v += 0.01) {
			double g = LavaShading.glow(v);
			assertTrue(g >= last - 1e-12);
			last = g;
		}
		// smoothstep flattens at both ends: tiny slope near 0.8 and 1.0.
		assertTrue(LavaShading.glow(0.81) < 0.01);
		assertTrue(LavaShading.glow(0.99) > 0.99);
	}

	@Test
	void hotColorIsBrightAndLeansTowardOrange() {
		for (TrimPalette palette : new TrimPalette[] {BLUE,
			TrimPalette.of(0xFFFFE9A0, 0xFFF5D060, 0xFFE0B040, 0xFFC09030, 0xFF9A7020, 0xFF705018, 0xFF503810, 0xFF30200A),
			TrimPalette.of(0xFF404040, 0xFF383838, 0xFF303030, 0xFF282828, 0xFF202020, 0xFF181818, 0xFF101010, 0xFF080808)}) {
			int hot = LavaShading.hotColor(palette);
			assertEquals(0xFF, hot >>> 24, "opaque");
			assertTrue(LavaShading.lab(hot)[0] >= LavaShading.HOT_MIN_LIGHTNESS - 0.01, "L=" + LavaShading.lab(hot)[0]);
		}
		double orange = hue(LavaShading.lab(LavaShading.LAVA_ORANGE));
		int hot = LavaShading.hotColor(BLUE);
		assertTrue(hueDistance(hue(LavaShading.lab(hot)), orange) < hueDistance(hue(LavaShading.lab(BLUE.color(0))), orange),
			"hue moves toward orange");
		assertTrue(hueDistance(hue(LavaShading.lab(hot)), orange) < 0.6, "and ends up warm");
		int r = hot >> 16 & 0xFF, b = hot & 0xFF;
		assertTrue(r > b, "warmer than blue: r=" + r + " b=" + b);
		// A dark palette is lifted to a light, hot color.
		assertTrue(LavaShading.lab(LavaShading.hotColor(TrimPalette.of(0xFF404040, 0xFF383838, 0xFF303030, 0xFF282828,
			0xFF202020, 0xFF181818, 0xFF101010, 0xFF080808)))[0] >= 0.84);
	}

	@Test
	void pixelColorsFollowTheCurves() {
		int hot = LavaShading.hotColor(BLUE);
		assertEquals(hot, LavaShading.color(BLUE, hot, 1f));
		assertEquals(hot, LavaShading.color(BLUE, 1f));
		assertEquals(BLUE.color(5), LavaShading.color(BLUE, hot, 0f));
		assertEquals(LavaShading.shadeAt(BLUE, LavaShading.shadeIndex(0.6)), LavaShading.color(BLUE, hot, 0.6f));
		// Between 0.8 and 1 it blends shade toward hot (OKLab lightness rises).
		double l85 = LavaShading.lab(LavaShading.color(BLUE, hot, 0.85f))[0];
		double l95 = LavaShading.lab(LavaShading.color(BLUE, hot, 0.95f))[0];
		assertTrue(l95 >= l85 - 0.01);
	}

	@Test
	void recolorKeepsAlphaAndLeavesNonTrimPixelsAlone() {
		LavaAnimation a = new LavaAnimation(2, 2, new float[][] {{0, 1, 2, 3}, {3, 2, 1, 0}}, new int[] {0, 1}, new int[] {2, 2});
		int[] base = {0x80808080, 0x00123456, 0xFF404040, 0x00000000};
		int[] out = LavaShading.recolor(base, 2, 2, BLUE, a, 1);
		assertEquals(base[1], out[1]);
		assertEquals(base[3], out[3]);
		assertEquals(0x80, out[0] >>> 24, "trim alpha kept");
		assertEquals(0xFF, out[2] >>> 24);
		int hot = LavaShading.hotColor(BLUE);
		for (int i : new int[] {0, 2}) {
			float v = a.value(1, i % 2, i / 2);
			assertEquals(LavaShading.color(BLUE, hot, v) & 0xFFFFFF, out[i] & 0xFFFFFF);
		}
	}
}
