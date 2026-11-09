package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import net.minecraft.util.ARGB;
import org.junit.jupiter.api.Test;

class OverlayTintTest {
	/** Gold's lightest trim shade (vanilla palette index 0), already at OKLab L ~0.973. */
	private static final int GOLD_0 = 0xFFFFFD90;
	private static final int REDSTONE_0 = 0xFFE62008;
	private static final int LAPIS_0 = 0xFF416E97;

	private static TrimPalette palette(int lightest) {
		return TrimPalette.of(lightest, 0xFF808080, 0xFF707070, 0xFF606060, 0xFF505050, 0xFF404040, 0xFF303030, 0xFF202020);
	}

	private static double lightness(int argb) {
		return BlendPaletteResolver.linearToOklab(BlendPaletteResolver.srgbToLinear(ARGB.red(argb)),
			BlendPaletteResolver.srgbToLinear(ARGB.green(argb)), BlendPaletteResolver.srgbToLinear(ARGB.blue(argb)))[0];
	}

	@Test
	void goldTwinkleIsBrighterThanItsLightestShadeAndNearWhite() {
		int tint = StyleRenderer.overlayTint(new StyleEffect.Twinkling(), palette(GOLD_0));
		assertTrue(lightness(tint) > lightness(GOLD_0), "L " + lightness(tint) + " vs index 0 " + lightness(GOLD_0));
		assertEquals(255, ARGB.alpha(tint));
		for (int channel : new int[] {ARGB.red(tint), ARGB.green(tint), ARGB.blue(tint)}) {
			assertTrue(channel >= 235, String.format("channel %d of #%08X", channel, tint));
		}
		// A hint of gold's hue survives: blue stays the lowest channel.
		assertTrue(ARGB.blue(tint) < ARGB.red(tint) && ARGB.blue(tint) < ARGB.green(tint), String.format("#%08X", tint));
	}

	@Test
	void darkAndSaturatedPalettesAlsoFlareNearWhiteWithTheirHue() {
		for (int lightest : new int[] {REDSTONE_0, LAPIS_0}) {
			int tint = StyleRenderer.twinkleTint(lightest);
			// Saturated hues clip at the sRGB gamut edge, which costs a little lightness.
			assertTrue(lightness(tint) >= StyleRenderer.TWINKLE_MIN_LIGHTNESS - 0.03, String.format("#%08X L %.3f", tint, lightness(tint)));
			assertTrue(lightness(tint) > lightness(lightest));
		}
		int red = StyleRenderer.twinkleTint(REDSTONE_0);
		assertTrue(ARGB.red(red) > ARGB.blue(red), String.format("redstone stays warm: #%08X", red));
		int blue = StyleRenderer.twinkleTint(LAPIS_0);
		assertTrue(ARGB.blue(blue) > ARGB.red(blue), String.format("lapis stays cool: #%08X", blue));
	}

	@Test
	void otherOverlaysUseTheLightestShade() {
		assertEquals(REDSTONE_0, StyleRenderer.overlayTint(new StyleEffect.Magmatic(80, 0.25f), palette(REDSTONE_0)));
		assertEquals(0xFF123456, StyleRenderer.overlayTint(new StyleEffect.Magmatic(80, 0.25f), palette(0x80123456)));
	}
}
