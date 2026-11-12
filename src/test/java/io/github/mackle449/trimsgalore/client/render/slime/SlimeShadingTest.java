package io.github.mackle449.trimsgalore.client.render.slime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.client.render.BlendPaletteResolver;
import io.github.mackle449.trimsgalore.client.render.RainbowRamp;
import io.github.mackle449.trimsgalore.client.render.StyleRenderer;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import org.junit.jupiter.api.Test;

class SlimeShadingTest {
	private static final StyleEffect.Slime SLIME = new StyleEffect.Slime();
	private static final TrimPalette GOLD = TrimPalette.of(
		0xFFFFF4B0, 0xFFF5D76A, 0xFFE6B93A, 0xFFCF9A22, 0xFFB5801A, 0xFF8F6314, 0xFF6B490E, 0xFF45300A);

	private static double lightness(int argb) {
		return BlendPaletteResolver.linearToOklab(BlendPaletteResolver.srgbToLinear((argb >> 16) & 0xFF),
			BlendPaletteResolver.srgbToLinear((argb >> 8) & 0xFF), BlendPaletteResolver.srgbToLinear(argb & 0xFF))[0];
	}

	@Test
	void shadeIsATriangleWaveOfBodyHeightAndTime() {
		// bodyY 0, t 0: phase 0 -> the gradient is at index 0 (lightest); mixed 0.3 with the texel's own shade.
		assertEquals(0.0, SlimeShading.shadeIndex(SlimeShading.phase(0, 16f, 0), 0, 0.3f), 1e-9);
		// bodyY 8 (half a band): phase 0.5 -> index 7 x 0.7 = 4.9 (+ own 0).
		assertEquals(4.9, SlimeShading.shadeIndex(SlimeShading.phase(8, 16f, 0), 0, 0.3f), 1e-6);
		// Own shade 4 adds 1.2.
		assertEquals(6.1, SlimeShading.shadeIndex(SlimeShading.phase(8, 16f, 0), 4, 0.3f), 1e-6);
		// A quarter period later the bands have scrolled down: bodyY 0 now sits at phase 0.75 (triangle 0.5).
		assertEquals(0.75, SlimeShading.phase(0, 16f, 0.25), 1e-9);
		assertEquals(0.5, SlimeShading.triangle(0.75), 1e-9);
		// mix 1 = the texel's own shade only; mix 0 = the gradient only.
		assertEquals(5.0, SlimeShading.shadeIndex(0.5, 5, 1f), 1e-9);
		assertEquals(7.0, SlimeShading.shadeIndex(0.5, 5, 0f), 1e-9);
	}

	@Test
	void standardSlimeIsSixtyTicksBand24Mix03() {
		assertEquals(60, SLIME.periodTicks());
		assertEquals(24f, SLIME.bandPx());
		assertEquals(0.3f, SLIME.mix());
		// Step 15 of 60 is a quarter period: bodyY 0 sits at phase 0.75 (triangle 0.5) -> index 7 x 0.5 x 0.7.
		double phase = SlimeShading.phase(0, SLIME.bandPx(), 15 / 60.0);
		assertEquals(0.75, phase, 1e-9);
		assertEquals(2.45, SlimeShading.shadeIndex(phase, 0, SLIME.mix()), 1e-6);
	}

	@Test
	void helmetAndBootsShowDifferentShadesAtTheSameTime() {
		// Head (bodyY 4) and boots (bodyY 28) at the same moment sit at different points of the wave.
		int head = SlimeShading.color(GOLD, 3, 4, SLIME, 0.1);
		int boots = SlimeShading.color(GOLD, 3, 12, SLIME, 0.1);
		assertNotEquals(head, boots);
	}

	@Test
	void wrapIsSeamFree() {
		assertEquals(0, SlimeShading.step(0, 60));
		assertEquals(0, SlimeShading.step(60, 60)); // step 60 is step 0
		assertEquals(30, SlimeShading.step(30, 60));
		assertEquals(0, SlimeShading.step(59.6, 60));
		assertEquals(59, SlimeShading.step(59.4, 60));
		assertEquals(59, SlimeShading.step(-1, 60)); // before 0 it wraps, never negative
		assertEquals(SlimeShading.color(GOLD, 2, 5, SLIME, 0.0), SlimeShading.color(GOLD, 2, 5, SLIME, 1.0));
		double below = SlimeShading.shadeIndex(SlimeShading.phase(16 - 1e-7, 16f, 0), 2, 0.3f);
		double above = SlimeShading.shadeIndex(SlimeShading.phase(16 + 1e-7, 16f, 0), 2, 0.3f);
		assertEquals(below, above, 1e-5);
		assertEquals(SlimeShading.rainbow(3, 7, SLIME, 0.0), SlimeShading.rainbow(3, 7, SLIME, 1.0));
	}

	@Test
	void rainbowTurnsOnceAroundTheWheelPerBandAndKeepsTheOwnShadeRamp() {
		int a = SlimeShading.rainbow(0, 0, SLIME, 0);
		int b = SlimeShading.rainbow(0, 6, SLIME, 0);
		assertNotEquals(a, b); // a quarter wheel apart (band 24 px)
		assertEquals(a, SlimeShading.rainbow(0, 24, SLIME, 0)); // one band later: the same hue
		assertTrue(lightness(SlimeShading.rainbow(0, 6, SLIME, 0)) > lightness(SlimeShading.rainbow(7, 6, SLIME, 0)));
	}

	@Test
	void paintKeepsAlphaAndRecolorsOnlyTrimTexels() {
		int[] base = {0xFF808080, 0x00000000, 0x80404040, 0xFFFFFFFF};
		int[] shades = {3, -1, 6, 0};
		int[] out = SlimeShading.paint(base, shades, 2, 2, GOLD, SLIME, 0);
		assertEquals(0x00000000, out[1]);
		assertEquals(0xFF, out[0] >>> 24);
		assertEquals(0x80, out[2] >>> 24);
		int[] rainbow = SlimeShading.paint(base, shades, 2, 2, null, SLIME, 0);
		assertEquals(0x80, rainbow[2] >>> 24);
		assertEquals(0x00000000, rainbow[1]);
	}

	@Test
	void trimShadesPickTheNearestBasePaletteColor() {
		int[] palette = {0xFFFFFFFF, 0xFFC0C0C0, 0xFF808080, 0xFF000000};
		int[] shades = SlimeShading.trimShades(new int[] {0xFFFFFFFF, 0xFF808080, 0xFF7F7F7F, 0x00FFFFFF}, palette);
		assertEquals(0, shades[0]);
		assertEquals(2, shades[1]);
		assertEquals(2, shades[2]);
		assertEquals(-1, shades[3]);
	}

	// ---- rainbow Pulsing ----

	@Test
	void rainbowHueSwapsAtHalfAPeriodAndCyclesInOrder() {
		int period = 40;
		assertEquals(0, RainbowRamp.pulseHueIndex(0, period));
		assertEquals(0, RainbowRamp.pulseHueIndex(period / 2.0 - 0.01, period));
		assertEquals(1, RainbowRamp.pulseHueIndex(period / 2.0, period)); // the darkest point of the pulse
		assertEquals(1, RainbowRamp.pulseHueIndex(period * 1.49, period));
		assertEquals(2, RainbowRamp.pulseHueIndex(period * 1.5, period));
		for (int pulse = 0; pulse < 21; pulse++) {
			// Pulse k (its light half, just after the swap at k * period - period / 2) shows hue k mod 7, in order.
			assertEquals(pulse % 7, RainbowRamp.pulseHueIndex(pulse * period + 1, period), "pulse " + pulse);
		}
		assertEquals(6, RainbowRamp.pulseHueIndex(-30, period)); // before 0 it wraps, never negative
		assertEquals(7, RainbowRamp.PULSE_HUES.length);
		assertEquals(29, RainbowRamp.PULSE_HUES[0]);
		assertEquals(320, RainbowRamp.PULSE_HUES[6]);
	}

	@Test
	void uncoloredPulsePaletteIsALightnessRampThatDarkensOnTheBeat() {
		StyleEffect.Pulsing pulsing = new StyleEffect.Pulsing(40, 7.0f);
		TrimPalette rainbow = RainbowRamp.pulsePalette(0);
		for (int i = 1; i < TrimPalette.SIZE; i++) {
			assertTrue(lightness(rainbow.color(i)) < lightness(rainbow.color(i - 1)), "ramp " + i);
		}
		assertEquals(0.93, lightness(rainbow.color(0)), 0.02);
		assertEquals(0.29, lightness(rainbow.color(7)), 0.02);
		// t = 0: the unshifted rainbow of hue 0; at the trough (t = 20) everything is dark (the swap hides there).
		assertEquals(rainbow, StyleRenderer.rainbowPulsePalette(pulsing, 0));
		TrimPalette trough = StyleRenderer.rainbowPulsePalette(pulsing, 19.99);
		for (int i = 0; i < TrimPalette.SIZE; i++) {
			assertTrue(lightness(trough.color(i)) < 0.31, "trough " + i + " " + lightness(trough.color(i)));
		}
		// One period later it comes back as a different hue.
		assertNotEquals(StyleRenderer.rainbowPulsePalette(pulsing, 0), StyleRenderer.rainbowPulsePalette(pulsing, 40));
		// Mid-pulse the ramp still runs light to dark.
		TrimPalette mid = StyleRenderer.rainbowPulsePalette(pulsing, 10);
		assertTrue(lightness(mid.color(0)) > lightness(mid.color(7)));
	}

	@Test
	void coloredPulsingIsUnchanged() {
		StyleEffect.Pulsing pulsing = new StyleEffect.Pulsing(40, 7.0f);
		// The pre-existing path: at t = 0 the palette itself, at half a period slid fully to the darkest color.
		assertEquals(GOLD, StyleRenderer.shiftPalette(GOLD, StyleRenderer.shift(pulsing, 0, 0f)));
		assertEquals(0f, StyleRenderer.shift(pulsing, 0, 0f));
		assertEquals(7f, StyleRenderer.shift(pulsing, 20, 0f), 1e-5f);
		// Quarter-step quantization is untouched: 1.1 and 1.0 give the same palette.
		assertEquals(StyleRenderer.shiftPalette(GOLD, 1.0f), StyleRenderer.shiftPalette(GOLD, 1.1f));
	}
}
