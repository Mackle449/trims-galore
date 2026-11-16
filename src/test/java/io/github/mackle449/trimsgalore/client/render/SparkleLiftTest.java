package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.client.render.overlay.TwinklingMask;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** The Twinkling sparkle lift (halfway to white in OKLab L) and the uncolored opal preset. */
class SparkleLiftTest {
	private static final int[][] OPAL = {{255, 227, 220}, {240, 219, 185}, {194, 213, 179}, {155, 201, 193},
		{144, 180, 201}, {155, 154, 189}, {164, 132, 154}, {156, 117, 111}};

	private static void assertRgb(int[] expected, int argb) {
		int[] got = {(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF};
		for (int i = 0; i < 3; i++) {
			assertTrue(Math.abs(expected[i] - got[i]) <= 1, "channel " + i + ": expected " + expected[i] + " got " + got[i]);
		}
	}

	@Test
	void liftTurnsNetheriteLightestIntoTheWorkbenchValue() {
		assertRgb(new int[] {170, 166, 170}, StyleRenderer.liftSparkle(0xFF5A575A));
	}

	@Test
	void liftLeavesWhiteUnchanged() {
		assertRgb(new int[] {255, 255, 255}, StyleRenderer.liftSparkle(0xFFFFFFFF));
	}

	@Test
	void opalPaletteMatchesTheWorkbench() {
		for (int k = 0; k < 8; k++) {
			assertRgb(OPAL[k], UncoloredPresets.OPAL.color(k));
		}
	}

	@Test
	void opalSparklesAreTheLiftedShades() {
		TrimPalette lifted = UncoloredPresets.opalSparkles();
		for (int k = 0; k < 8; k++) {
			assertEquals(StyleRenderer.liftSparkle(UncoloredPresets.OPAL.color(k)), lifted.color(k));
		}
	}

	@Test
	void randomShadeIsDeterministicAndSpreadsOverAllShades() {
		assertEquals(TwinklingMask.shade(5, 9, 3), TwinklingMask.shade(5, 9, 3));
		Set<Integer> seen = new HashSet<>();
		int[] counts = new int[8];
		for (int x = 0; x < TwinklingMask.TILE; x++) {
			for (int y = 0; y < TwinklingMask.TILE; y++) {
				int shade = TwinklingMask.shade(x, y, 2);
				assertTrue(shade >= 0 && shade < 8);
				seen.add(shade);
				counts[shade]++;
			}
		}
		assertEquals(8, seen.size());
		for (int count : counts) {
			assertTrue(count > 4096 / 8 / 2, "uneven spread " + java.util.Arrays.toString(counts));
		}
	}

	@Test
	void coloredMaskFramesCarryOnlyOpalShades() {
		TwinklingMask mask = new TwinklingMask(io.github.mackle449.trimsgalore.client.render.overlay.TwinklingParams.DEFAULT, UncoloredPresets.opalSparkles());
		assertTrue(mask.colored());
		long step = 40;
		int[] alpha = mask.tile(step);
		int[] rgb = mask.colorTile(step);
		Set<Integer> allowed = new HashSet<>();
		for (int k = 0; k < 8; k++) {
			allowed.add(UncoloredPresets.opalSparkles().color(k) & 0xFFFFFF);
		}
		int lit = 0;
		Set<Integer> used = new HashSet<>();
		for (int i = 0; i < alpha.length; i++) {
			if (alpha[i] > 0) {
				lit++;
				assertTrue(allowed.contains(rgb[i]));
				used.add(rgb[i]);
			}
		}
		assertTrue(lit > 0 && used.size() > 1);
		assertNotNull(mask.colorTile(step));
		assertEquals(false, new TwinklingMask().colored());
	}
}
