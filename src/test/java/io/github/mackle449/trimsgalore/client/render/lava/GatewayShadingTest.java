package io.github.mackle449.trimsgalore.client.render.lava;

import static org.junit.jupiter.api.Assertions.*;

import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import org.junit.jupiter.api.Test;

/** Gateway (animated_texture): portal luminance -> palette shade in OKLab, no hot spot; uncolored = the portal's colors. */
class GatewayShadingTest {
	private static final TrimPalette BLUE = TrimPalette.of(
		0xFFD8E6FF, 0xFFA8C4F2, 0xFF7BA0E0, 0xFF557FC8, 0xFF3A62AA, 0xFF284A8C, 0xFF1B336B, 0xFF10204A);

	/** 2x2 portal-ish frame pair: luminance 0..3 stretches to v = 0, 1/3, 2/3, 1. */
	private static LavaAnimation portal() {
		int[][] colors = {{0xFF200040, 0xFF400080, 0xFF6000C0, 0xFF8000FF}, {0xFF200040, 0xFF400080, 0xFF6000C0, 0xFF8000FF}};
		return new LavaAnimation(2, 2, new float[][] {{0, 1, 2, 3}, {0, 1, 2, 3}}, colors, new int[] {0, 1}, new int[] {4, 4});
	}

	@Test
	void everyTrimTexelIsPortalAndTheBaseShadesAreIgnored() {
		LavaAnimation a = portal();
		// Two bases with different RGB but the same alpha give identical output.
		int[] light = {0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF, 0xFFFFFFFF};
		int[] dark = {0xFF000000, 0xFF000000, 0xFF000000, 0xFF000000};
		int[] out = LavaShading.recolor(light, 2, 2, BLUE, a, 0, false);
		assertArrayEquals(out, LavaShading.recolor(dark, 2, 2, BLUE, a, 0, false));
		for (int i = 0; i < 4; i++) {
			assertEquals(LavaShading.shade(BLUE, a.value(0, i % 2, i / 2)) & 0xFFFFFF, out[i] & 0xFFFFFF);
			assertEquals(0xFF, out[i] >>> 24);
		}
	}

	@Test
	void brightestPortalIsPaletteIndexZeroAndNothingGlowsHot() {
		assertEquals(BLUE.color(0), LavaShading.shade(BLUE, 1f));
		assertEquals(BLUE.color(5), LavaShading.shade(BLUE, 0f));
		// Magmatic would replace v = 1 with the hot color; gateway never does.
		assertNotEquals(LavaShading.hotColor(BLUE), LavaShading.shade(BLUE, 1f));
		double last = 2;
		for (double v = 1; v >= 0; v -= 0.05) {
			double l = LavaShading.lab(LavaShading.shade(BLUE, (float) v))[0];
			assertTrue(l <= last + 1e-9, "darker portal never lighter at v=" + v);
			last = l;
		}
	}

	@Test
	void transparentPixelsAndAlphaAreKeptAndHotPathIsUnchanged() {
		LavaAnimation a = portal();
		int[] base = {0, 0x80FFFFFF, 0, 0xFF123456};
		int[] out = LavaShading.recolor(base, 2, 2, BLUE, a, 1, false);
		assertEquals(0, out[0]);
		assertEquals(0x80, out[1] >>> 24);
		assertEquals(0xFF, out[3] >>> 24);
		// The default overload is still the hot (magmatic) recolor.
		assertArrayEquals(LavaShading.recolor(base, 2, 2, BLUE, a, 1, true), LavaShading.recolor(base, 2, 2, BLUE, a, 1));
	}

	@Test
	void uncoloredIsThePortalsOwnColors() {
		LavaAnimation a = portal();
		int[] base = {0xFF000000, 0, 0xFF000000, 0xFF000000};
		int[] out = LavaShading.recolorRaw(base, 2, 2, a, 0);
		assertEquals(0xFF200040, out[0]);
		assertEquals(0, out[1]);
		assertEquals(0xFF6000C0, out[2]);
	}

	@Test
	void gatewayEffectGlowsAtBlockLightEleven() {
		StyleEffect.AnimatedTexture gateway = new StyleEffect.AnimatedTexture(Identifier.withDefaultNamespace("block/nether_portal"), 1f, 11);
		assertTrue(gateway.supportsUncolored());
		assertFalse(gateway.hot());
		StyleRenderer.Look look = StyleRenderer.designedLook(gateway);
		assertTrue(look.animated());
		assertEquals(11, look.lightEmission());
		// Armor: block light is a floor at 11, sky light is not touched, in dark and lit areas alike.
		int dark = LightCoordsUtil.pack(0, 3);
		assertEquals(LightCoordsUtil.pack(11, 3), look.light(dark));
		int lit = LightCoordsUtil.pack(13, 14);
		assertEquals(lit, look.light(lit));
		assertEquals(LightCoordsUtil.pack(11, 15), look.light(LightCoordsUtil.pack(5, 15)));
		// Magmatic and glowing stay full-bright.
		assertEquals(LightCoordsUtil.FULL_BRIGHT, StyleRenderer.look(new StyleEffect.Magmatic()).light(dark));
		assertEquals(LightCoordsUtil.FULL_BRIGHT, StyleRenderer.look(new StyleEffect.Glowing()).light(dark));
	}
}
