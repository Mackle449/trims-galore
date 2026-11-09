package io.github.mackle449.trimsgalore.client.render.lava;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

/** The uncolored magma path: the lava's own colors, sampled like the luminance field. */
class UncoloredLavaTest {
	/** 2x2 source, 2 frames; every texel has a distinct color. */
	private static int[][] colors() {
		return new int[][] {
			{0xFF102030, 0xFF405060, 0xFF708090, 0xFFA0B0C0},
			{0xFF303030, 0xFF000000, 0xFFFFFFFF, 0xFF804020}};
	}

	private static LavaAnimation anim() {
		return new LavaAnimation(2, 2, new float[][] {{0, 1, 2, 3}, {3, 2, 1, 0}}, colors(), new int[] {0, 1}, new int[] {4, 4});
	}

	@Test
	void firstFrameIsTheSourceColorsSampledOneToOneWithTiling() {
		LavaAnimation a = anim();
		assertTrue(a.hasColors());
		for (int y = 0; y < 2; y++) {
			for (int x = 0; x < 2; x++) {
				assertEquals(colors()[0][y * 2 + x], a.color(0, x, y));
				assertEquals(a.color(0, x, y), a.color(0, x + 2, y + 4));
				assertEquals(a.color(0, x, y), a.color(0, x - 2, y - 2));
			}
		}
	}

	@Test
	void subStepsInterpolateEachChannelTowardTheNextEntryAndWrap() {
		LavaAnimation a = anim();
		// Half way (2 of 4 sub-steps) from 0xFF102030 to 0xFF303030 per channel; last entry flows into the first.
		assertEquals(0xFF202830, a.color(2, 0, 0));
		assertEquals(0xFF303030, a.color(LavaAnimation.STEPS, 0, 0));
		int wrapMid = a.color(LavaAnimation.STEPS + 2, 0, 0);
		assertEquals(0xFF202830, wrapMid);
		for (int f = 0; f < a.frameCount(); f++) {
			assertEquals(0xFF, a.color(f, 1, 1) >>> 24, "opaque");
		}
	}

	@Test
	void colorsRequireTheColorConstructor() {
		LavaAnimation lumaOnly = new LavaAnimation(2, 2, new float[][] {{0, 1, 2, 3}}, new int[] {0}, new int[] {1});
		assertFalse(lumaOnly.hasColors());
		assertThrows(IllegalStateException.class, () -> lumaOnly.color(0, 0, 0));
		assertThrows(IllegalArgumentException.class,
			() -> new LavaAnimation(2, 2, new float[][] {{0, 1, 2, 3}}, new int[][] {{1, 2, 3}}, new int[] {0}, new int[] {1}));
	}

	@Test
	void recolorRawFillsTrimPixelsWithLavaColorsAndKeepsEverythingElse() {
		LavaAnimation a = anim();
		int[] base = new int[16]; // 4x4
		base[0] = 0xFF123456; // trim, opaque
		base[5] = 0x80FFFFFF; // trim, half alpha
		base[6] = 0x00ABCDEF; // not trim (rgb must be unchanged)
		int[] out = LavaShading.recolorRaw(base, 4, 4, a, 0);
		assertEquals(colors()[0][0], out[0]);
		assertEquals(0x80000000 | (colors()[0][3] & 0xFFFFFF), out[5], "alpha kept, color from lava texel (1,1)");
		assertEquals(0x00ABCDEF, out[6]);
		// Tiled: texel (2,0) is lava texel (0,0).
		base[2] = 0xFF000000;
		assertEquals(colors()[0][0], LavaShading.recolorRaw(base, 4, 4, a, 0)[2]);
	}
}
