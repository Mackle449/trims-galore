package io.github.mackle449.trimsgalore.client.render.lava;

import static org.junit.jupiter.api.Assertions.*;

import io.github.mackle449.trimsgalore.trim.TrimPalette;
import org.junit.jupiter.api.Test;

class LavaShadingTest {
	/** A blue palette, light to dark (index 0 lightest). */
	private static final TrimPalette BLUE = TrimPalette.of(
		0xFFD8E6FF, 0xFFA8C4F2, 0xFF7BA0E0, 0xFF557FC8, 0xFF3A62AA, 0xFF284A8C, 0xFF1B336B, 0xFF10204A);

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
	void pixelColorsAreThePaletteShadeWithNoHotSpot() {
		// Pinned: pixel = shadeAt(palette, (1 - v) * 5); v = 0.9 and 1 used to glow toward the hot color.
		float[] vs = {0f, 0.5f, 0.9f, 1f};
		double[] index = {5.0, 2.5, 0.5, 0.0};
		for (int i = 0; i < 4; i++) {
			assertEquals(LavaShading.shadeAt(BLUE, (1 - vs[i]) * 5), LavaShading.shade(BLUE, vs[i]), "v=" + vs[i]);
			assertEquals(LavaShading.shadeAt(BLUE, index[i]), LavaShading.shade(BLUE, vs[i]), "v=" + vs[i]);
		}
		assertEquals(BLUE.color(5) & 0xFFFFFF, LavaShading.shade(BLUE, 0f) & 0xFFFFFF);
		assertEquals(BLUE.color(0) & 0xFFFFFF, LavaShading.shade(BLUE, 1f) & 0xFFFFFF, "brightest lava = shade 0, no hot color");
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
		for (int i : new int[] {0, 2}) {
			float v = a.value(1, i % 2, i / 2);
			assertEquals(LavaShading.shade(BLUE, v) & 0xFFFFFF, out[i] & 0xFFFFFF);
		}
	}
}
