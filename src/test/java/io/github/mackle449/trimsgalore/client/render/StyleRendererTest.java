package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.github.mackle449.trimsgalore.trim.StyleEffect;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.item.ItemDisplayContext;
import org.junit.jupiter.api.Test;

class StyleRendererTest {
	private static final float EPS = 1e-5f;
	private static final StyleEffect.Pulsing PULSE = new StyleEffect.Pulsing(40, 1f, 0.75f);
	private static final int SOME_LIGHT = LightCoordsUtil.pack(3, 5);

	// ---- glow curve ----

	@Test
	void glowIsOneAtMultiplesOfThePeriodAndZeroHalfAPeriodLater() {
		assertEquals(1f, StyleRenderer.glow(PULSE, 0, 0f), EPS);
		assertEquals(1f, StyleRenderer.glow(PULSE, 40, 0f), EPS);
		assertEquals(1f, StyleRenderer.glow(PULSE, 40L * 1_000_000_000L, 0f), EPS);
		assertEquals(0f, StyleRenderer.glow(PULSE, 20, 0f), EPS);
		assertEquals(0f, StyleRenderer.glow(PULSE, 19, 1f), EPS); // partial tick carries into the phase
		assertEquals(0.5f, StyleRenderer.glow(PULSE, 10, 0f), EPS);
		assertEquals(0f, StyleRenderer.glow(new StyleEffect.Pulsing(7, 1f, 0.75f), 3, 0.5f), EPS);
	}

	@Test
	void glowIsScaledByPeakGlow() {
		StyleEffect.Pulsing half = new StyleEffect.Pulsing(40, 0.5f, 0.75f);
		assertEquals(0.5f, StyleRenderer.glow(half, 0, 0f), EPS);
		assertEquals(0f, StyleRenderer.glow(half, 20, 0f), EPS);
		assertEquals(0.25f, StyleRenderer.glow(half, 10, 0f), EPS);
	}

	@Test
	void glowIsPeriodicSmoothAndBounded() {
		for (int t = 0; t < 40; t++) {
			for (float partial : new float[] {0f, 0.25f, 0.5f, 0.75f}) {
				float g = StyleRenderer.glow(PULSE, t, partial);
				assertEquals(g, StyleRenderer.glow(PULSE, t + 40, partial), EPS, "periodic at " + t);
				assertEquals(g, StyleRenderer.glow(PULSE, t - 400, partial), EPS, "periodic for negative time at " + t);
				assertTrue(g >= 0f && g <= 1f, "bounded at " + t + ": " + g);
			}
			float step = Math.abs(StyleRenderer.glow(PULSE, t + 1, 0f) - StyleRenderer.glow(PULSE, t, 0f));
			assertTrue(step < 0.08f, "smooth at " + t + ": step " + step);
		}
		// Symmetric about the trough, falling then rising.
		assertEquals(StyleRenderer.glow(PULSE, 10, 0f), StyleRenderer.glow(PULSE, 30, 0f), EPS);
		assertTrue(StyleRenderer.glow(PULSE, 5, 0f) > StyleRenderer.glow(PULSE, 10, 0f));
		assertTrue(StyleRenderer.glow(PULSE, 35, 0f) > StyleRenderer.glow(PULSE, 30, 0f));
	}

	@Test
	void glowOfOtherEffects() {
		assertEquals(1f, StyleRenderer.glow(new StyleEffect.Glowing(), 17, 0.3f), EPS);
		assertEquals(0f, StyleRenderer.glow(new StyleEffect.Twinkling(), 17, 0.3f), EPS);
		assertEquals(1f, StyleRenderer.glow(new StyleEffect.Magmatic(), 17, 0.3f), EPS); // lava emits light
	}

	// ---- light raise ----

	@Test
	void raiseComponentFollowsTheFormula() {
		assertEquals(15, StyleRenderer.raiseComponent(0, 1f));
		assertEquals(0, StyleRenderer.raiseComponent(0, 0f));
		assertEquals(7, StyleRenderer.raiseComponent(3, 0.3f)); // 3 + 12 * 0.3 = 6.6
		assertEquals(15, StyleRenderer.raiseComponent(15, 0.5f));
		for (int c = 0; c <= 15; c++) {
			assertEquals(15, StyleRenderer.raiseComponent(c, 1f), "full glow at " + c);
			assertEquals(c, StyleRenderer.raiseComponent(c, 0f), "no glow at " + c);
			int last = c;
			for (float glow = 0f; glow <= 1f; glow += 0.05f) {
				int raised = StyleRenderer.raiseComponent(c, glow);
				assertTrue(raised >= last, "monotonic in glow at c=" + c + " glow=" + glow);
				assertTrue(raised >= c && raised <= 15);
				last = raised;
			}
		}
		for (float glow : new float[] {0f, 0.2f, 0.5f, 0.9f, 1f}) {
			for (int c = 0; c < 15; c++) {
				assertTrue(StyleRenderer.raiseComponent(c + 1, glow) >= StyleRenderer.raiseComponent(c, glow), "monotonic in c");
			}
		}
	}

	@Test
	void raiseLightRaisesBlockAndSkyAndKeepsColorChannelsOut() {
		assertEquals(LightCoordsUtil.FULL_BRIGHT, StyleRenderer.raiseLight(0, 1f));
		assertEquals(LightCoordsUtil.FULL_BRIGHT, StyleRenderer.raiseLight(SOME_LIGHT, 1f));
		assertEquals(SOME_LIGHT, StyleRenderer.raiseLight(SOME_LIGHT, 0f));
		assertEquals(LightCoordsUtil.pack(9, 10), StyleRenderer.raiseLight(SOME_LIGHT, 0.5f)); // 3 + 6, 5 + 5
	}

	// ---- GUI brightness curve ----

	@Test
	void guiBrightnessPeaksAtOneAndTroughsAtGuiMin() {
		assertEquals(1f, StyleRenderer.guiBrightness(PULSE, 0, 0f), EPS);
		assertEquals(1f, StyleRenderer.guiBrightness(PULSE, 40, 0f), EPS);
		assertEquals(0.75f, StyleRenderer.guiBrightness(PULSE, 20, 0f), EPS);
		assertEquals(0.875f, StyleRenderer.guiBrightness(PULSE, 10, 0f), EPS);
		assertEquals(0.25f, StyleRenderer.guiBrightness(new StyleEffect.Pulsing(7, 1f, 0.25f), 3, 0.5f), EPS);
		// Same clock as glow: both peak and trough together, and move together.
		for (int t = 0; t < 40; t++) {
			float g = StyleRenderer.guiBrightness(PULSE, t, 0f);
			assertTrue(g >= 0.75f - EPS && g <= 1f + EPS);
			assertEquals(g, 0.75f + 0.25f * StyleRenderer.glow(PULSE, t, 0f), EPS);
			assertEquals(g, StyleRenderer.guiBrightness(PULSE, t + 40, 0f), EPS);
		}
		for (StyleEffect effect : new StyleEffect[] {
			new StyleEffect.Glowing(), new StyleEffect.Twinkling(), new StyleEffect.Magmatic()}) {
			assertEquals(1f, StyleRenderer.guiBrightness(effect, 17, 0.3f), EPS, effect.toString());
		}
	}

	@Test
	void tintIsExactlyWhiteAtFullBrightnessAndGrayBelow() {
		assertEquals(-1, StyleRenderer.tint(1f));
		assertEquals(-1, StyleRenderer.tint(StyleRenderer.guiBrightness(PULSE, 0, 0f)));
		assertEquals(0xFF999999, StyleRenderer.tint(0.6f));
		assertEquals(0xFF000000, StyleRenderer.tint(0f));
	}

	// ---- looks ----

	@Test
	void guiDetectionIsTheGuiDisplayContext() {
		assertTrue(StyleRenderer.isGui(ItemDisplayContext.GUI));
		for (ItemDisplayContext context : ItemDisplayContext.values()) {
			assertEquals(context == ItemDisplayContext.GUI, StyleRenderer.isGui(context), context.toString());
		}
		assertFalse(StyleRenderer.isGui(ItemDisplayContext.FIXED));
		assertFalse(StyleRenderer.isGui(ItemDisplayContext.GROUND));
	}

	@Test
	void worldLooksRaiseLightAndKeepColor() {
		StyleRenderer.Look peak = StyleRenderer.look(PULSE, 0, 0f, false);
		assertEquals(new StyleRenderer.Look(-1, 1f, false), peak);
		assertEquals(LightCoordsUtil.FULL_BRIGHT, peak.light(SOME_LIGHT));
		assertEquals(15, peak.lightEmission());
		assertEquals(StyleRenderer.look(new StyleEffect.Glowing(), 5, 0f, false), peak);
		StyleRenderer.Look trough = StyleRenderer.look(PULSE, 20, 0f, false);
		assertTrue(trough.isNone());
		assertEquals(SOME_LIGHT, trough.light(SOME_LIGHT));
		assertEquals(0, trough.lightEmission());
		StyleRenderer.Look quarter = StyleRenderer.look(PULSE, 10, 0f, false);
		assertEquals(-1, quarter.color());
		assertEquals(8, quarter.lightEmission()); // round(15 * 0.5)
		assertTrue(StyleRenderer.look(new StyleEffect.Twinkling(), 5, 0f, false).isNone());
		for (boolean gui : new boolean[] {false, true}) {
			StyleRenderer.Look lava = StyleRenderer.look(new StyleEffect.Magmatic(), 5, 0f, gui);
			assertEquals(-1, lava.color());
			assertEquals(1f, lava.glow(), EPS);
			assertEquals(15, lava.lightEmission());
			assertTrue(lava.animated(), "GUI item renders must redraw lava every frame");
			assertEquals(StyleRenderer.FULL_BRIGHT, lava.light(0));
		}
		assertEquals(SOME_LIGHT, StyleRenderer.Look.NONE.light(SOME_LIGHT));
	}

	@Test
	void guiLooksTintAndNeverGlow() {
		StyleRenderer.Look peak = StyleRenderer.look(PULSE, 0, 0f, true);
		assertEquals(new StyleRenderer.Look(-1, 0f, true), peak);
		assertEquals(new StyleRenderer.Look(0xFFBFBFBF, 0f, true), StyleRenderer.look(PULSE, 20, 0f, true)); // 0.75 * 255 = 191
		// Glowing is the same in the GUI (GUI items are already full-bright, so it is invisible there).
		StyleRenderer.Look glowing = StyleRenderer.look(new StyleEffect.Glowing(), 5, 0f, true);
		assertFalse(glowing.animated());
		assertEquals(LightCoordsUtil.FULL_BRIGHT, glowing.light(SOME_LIGHT));
		assertEquals(ItemTrimQuads.Variant.PLAIN, ItemTrimQuads.Variant.of(StyleRenderer.Look.NONE));
		assertEquals(new ItemTrimQuads.Variant(true, 0), ItemTrimQuads.Variant.of(peak));
		assertEquals(new ItemTrimQuads.Variant(false, 15), ItemTrimQuads.Variant.of(glowing));
		assertEquals(new ItemTrimQuads.Variant(false, 15), ItemTrimQuads.Variant.of(StyleRenderer.look(PULSE, 0, 0f, false)));
		assertEquals(ItemTrimQuads.Variant.PLAIN, ItemTrimQuads.Variant.of(StyleRenderer.look(PULSE, 20, 0f, false)));
	}
}
