package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.StyleEffect;
import net.minecraft.util.LightCoordsUtil;
import org.junit.jupiter.api.Test;

class StyleRendererTest {
	private static final float EPS = 1e-5f;
	private static final StyleEffect.Pulsing PULSE = new StyleEffect.Pulsing(40, 0.6f);
	private static final int SOME_LIGHT = LightCoordsUtil.pack(3, 5);

	@Test
	void pulsingPeaksAtOneWhenTimeIsAMultipleOfThePeriod() {
		assertEquals(1f, StyleRenderer.brightness(PULSE, 0, 0f), EPS);
		assertEquals(1f, StyleRenderer.brightness(PULSE, 40, 0f), EPS);
		assertEquals(1f, StyleRenderer.brightness(PULSE, 40L * 1_000_000_000L, 0f), EPS);
	}

	@Test
	void pulsingTroughIsMinBrightnessAtHalfPeriod() {
		assertEquals(0.6f, StyleRenderer.brightness(PULSE, 20, 0f), EPS);
		assertEquals(0.6f, StyleRenderer.brightness(PULSE, 19, 1f), EPS); // partial tick carries into the phase
		assertEquals(0.25f, StyleRenderer.brightness(new StyleEffect.Pulsing(7, 0.25f), 3, 0.5f), EPS);
	}

	@Test
	void pulsingIsPeriodicSmoothAndBounded() {
		for (int t = 0; t < 40; t++) {
			for (float partial : new float[] {0f, 0.25f, 0.5f, 0.75f}) {
				float b = StyleRenderer.brightness(PULSE, t, partial);
				assertEquals(b, StyleRenderer.brightness(PULSE, t + 40, partial), EPS, "periodic at " + t);
				assertEquals(b, StyleRenderer.brightness(PULSE, t - 400, partial), EPS, "periodic for negative time at " + t);
				assertTrue(b >= 0.6f - EPS && b <= 1f + EPS, "bounded at " + t + ": " + b);
			}
			float step = Math.abs(StyleRenderer.brightness(PULSE, t + 1, 0f) - StyleRenderer.brightness(PULSE, t, 0f));
			assertTrue(step < 0.04f, "smooth at " + t + ": step " + step);
		}
		// Symmetric about the trough, falling then rising.
		assertEquals(StyleRenderer.brightness(PULSE, 10, 0f), StyleRenderer.brightness(PULSE, 30, 0f), EPS);
		assertTrue(StyleRenderer.brightness(PULSE, 5, 0f) > StyleRenderer.brightness(PULSE, 10, 0f));
		assertTrue(StyleRenderer.brightness(PULSE, 35, 0f) > StyleRenderer.brightness(PULSE, 30, 0f));
	}

	@Test
	void otherEffectsKeepFullBrightness() {
		for (StyleEffect effect : new StyleEffect[] {
			new StyleEffect.Glowing(), new StyleEffect.Twinkling(0.1f, 10), new StyleEffect.Magmatic(80, 0.25f)}) {
			assertEquals(1f, StyleRenderer.brightness(effect, 17, 0.3f), EPS, effect.toString());
		}
	}

	@Test
	void glowingOverridesLightOthersKeepIt() {
		assertEquals(LightCoordsUtil.FULL_BRIGHT, StyleRenderer.light(new StyleEffect.Glowing(), SOME_LIGHT));
		assertEquals(LightCoordsUtil.FULL_BRIGHT, StyleRenderer.light(new StyleEffect.Glowing(), 0));
		assertEquals(SOME_LIGHT, StyleRenderer.light(PULSE, SOME_LIGHT));
		assertEquals(SOME_LIGHT, StyleRenderer.light(new StyleEffect.Twinkling(0.1f, 10), SOME_LIGHT));
		assertEquals(SOME_LIGHT, StyleRenderer.light(new StyleEffect.Magmatic(80, 0.25f), SOME_LIGHT));
	}

	@Test
	void tintIsExactlyWhiteAtFullBrightnessAndGrayBelow() {
		assertEquals(-1, StyleRenderer.tint(1f));
		assertEquals(-1, StyleRenderer.tint(StyleRenderer.brightness(PULSE, 0, 0f)));
		assertEquals(0xFF999999, StyleRenderer.tint(0.6f));
		assertEquals(0xFF000000, StyleRenderer.tint(0f));
	}

	@Test
	void looks() {
		StyleRenderer.Look peak = StyleRenderer.look(PULSE, 0, 0f);
		assertEquals(new StyleRenderer.Look(-1, false, true), peak);
		assertEquals(new StyleRenderer.Look(0xFF999999, false, true), StyleRenderer.look(PULSE, 20, 0f));
		StyleRenderer.Look glow = StyleRenderer.look(new StyleEffect.Glowing(), 5, 0f);
		assertEquals(LightCoordsUtil.FULL_BRIGHT, glow.light(SOME_LIGHT));
		assertEquals(StyleRenderer.FULL_EMISSION, glow.lightEmission());
		assertFalse(glow.animated());
		assertTrue(StyleRenderer.look(new StyleEffect.Twinkling(0.1f, 10), 5, 0f).isNone());
		assertTrue(StyleRenderer.look(new StyleEffect.Magmatic(80, 0.25f), 5, 0f).isNone());
		assertEquals(SOME_LIGHT, StyleRenderer.Look.NONE.light(SOME_LIGHT));
		assertEquals(ItemTrimQuads.Variant.PLAIN, ItemTrimQuads.Variant.of(StyleRenderer.Look.NONE));
		assertEquals(new ItemTrimQuads.Variant(true, 0), ItemTrimQuads.Variant.of(peak));
		assertEquals(new ItemTrimQuads.Variant(false, 15), ItemTrimQuads.Variant.of(glow));
	}
}
