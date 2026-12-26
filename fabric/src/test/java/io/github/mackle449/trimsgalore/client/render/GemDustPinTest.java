package io.github.mackle449.trimsgalore.client.render;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedColors;
import io.github.mackle449.trimsgalore.client.render.voided.VoidedShaderPatch;
import io.github.mackle449.trimsgalore.trim.StyleEffect;
import io.github.mackle449.trimsgalore.trim.StyleParams;
import io.github.mackle449.trimsgalore.trim.TrimPalette;
import io.github.mackle449.trimsgalore.trim.TrimStyle;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * Each shipped style's {@code gem_dust} data draws what the built-in presets drew before they became data (workbench
 * v96: {@code RAINBOW8}, {@code uncPulse}, {@code texPal}, {@code uncPreset}).
 */
class GemDustPinTest {
	@BeforeAll
	static void bootstrap() {
		net.minecraft.SharedConstants.tryDetectVersion();
		net.minecraft.server.Bootstrap.bootStrap();
	}

	@Test
	void palettesAreTheOldPresets() {
		pin("slime", -1214873, -2781952, -6903255, -16729212, -16730416, -11165191, -5535762, -2263626);
		pin("pulsing", -45248, -1016320, -6903296, -16726986, -16728091, -14580481, -6139649, -372543);
		pin("twinkling", -7204, -992327, -4008525, -6567487, -7293751, -6579523, -5995366, -6523537);
		pin("magmatic", -996773, -1395380, -1727937, -2126287, -2459100, -2922985, -3321330, -3652343);
		pin("echoing", -14032917, -16739691, -16424355, -15120824, -16563888, -16438734, -15656159, -15920617);
		pin("gateway", -5482265, -6075676, -6800160, -7655973, -8642602, -9760306, -11270720, -12648275);
		pin("voided", -4128796, -666113, -788481, -3942657, -4335873, -3866646, -7405571, -8654081);
	}

	private static void pin(String name, int... argb) {
		assertEquals(TrimPalette.of(argb), GemLooks.palette(name), name);
	}

	/** The style as shipped, and what its gem dust draws; the params are exactly what the tuner sends back. */
	private static StyleEffect drawn(String name) {
		JsonObject json = GemLooks.style(name);
		json.remove("gem_dust");
		TrimStyle style = TrimStyle.DIRECT_CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
		StyleParams params = GemLooks.params(name);
		assertEquals(style.params().keySet(), params.values().keySet(), name + " declares every param");
		assertEquals(params, StyleParams.sanitize(Optional.of(params), style.params()).orElseThrow(), name + " already clean");
		return StyleSettings.apply(style.effect(), params);
	}

	@Test
	void settingsAreTheOldPresets() {
		var slime = (StyleEffect.Slime) drawn("slime");
		assertEquals(new StyleEffect.Slime(60, 24f, 0f, StyleEffect.Slime.Shape.SAW, 1f), slime);

		var pulsing = (StyleEffect.Pulsing) drawn("pulsing");
		assertEquals(320, pulsing.periodTicks());
		assertTrue(pulsing.fade() && !pulsing.loop() && pulsing.smooth());
		assertEquals(StyleEffect.Pulsing.Interp.SMOOTH, pulsing.colorFade());
		assertEquals(8, pulsing.stops().size());
		assertEquals(16, pulsing.curve().size());
		for (int k = 0; k < 8; k++) {
			assertEquals(new StyleEffect.Pulsing.Stop((k + 0.5) / 8, k, 6, 0), pulsing.stops().get(k));
			assertEquals(new StyleEffect.Pulsing.Point(k / 8.0, -1), pulsing.curve().get(2 * k));
			assertEquals(new StyleEffect.Pulsing.Point((k + 0.5) / 8, 0), pulsing.curve().get(2 * k + 1));
		}

		assertEquals(StyleEffect.Twinkling.Color.RANDOM, ((StyleEffect.Twinkling) drawn("twinkling")).color());
		var magmatic = (StyleEffect.Magmatic) drawn("magmatic");
		assertEquals(new StyleEffect.Magmatic(StyleEffect.Magmatic.Source.FLOW, 1f, 0, 7), magmatic);
		assertEquals(new StyleEffect.AnimatedTexture(ResourceLocation.withDefaultNamespace("block/nether_portal"), 1f, 11, 0, 7, true), drawn("gateway"));
		var voided = (StyleEffect.EndPortal) drawn("voided");
		assertEquals(1f, voided.brightness());
		assertEquals(StyleEffect.EndPortal.Background.END_SKY, voided.background());
		drawn("echoing");
	}

	@Test
	void gemPulsingFollowsTheWorkbenchTimeline() throws IOException {
		// 26.3's colors: its ramp set includes resin's shape, which is never a listed material here.
		assertFalse(RainbowPulse.MATERIALS.contains("resin"));
		PulseTimelineTest.checkFixture(GemLooks.pulse(), "special_pulsing",
			GemLooks.palette("pulsing"), GemLooks.apply("pulsing", new StyleEffect.Pulsing(40, 7f)));
	}

	@Test
	void generatedRampsNeverUseLapisAsTemplate() throws IOException {
		List<TrimPalette> materials = new ArrayList<>(GemLooks.vanillaMaterials());
		RainbowPulse pulse = new RainbowPulse(RainbowPulse.MATERIALS, materials);
		TrimPalette lapis = materials.get(RainbowPulse.MATERIALS.indexOf("lapis"));
		for (int k = 0; k < 8; k++) { // lapis' own colors and a hue sweep
			assertTrue(!"lapis".equals(pulse.templateFor(lapis.color(k))), "lapis shade " + k);
		}
		for (int h = 0; h < 360; h += 5) {
			double a = Math.toRadians(h);
			for (double l : new double[] {0.4, 0.6, 0.8}) {
				assertTrue(!"lapis".equals(pulse.templateFor(RainbowPulse.fromOklab(l, 0.12 * Math.cos(a), 0.12 * Math.sin(a)))), "hue " + h);
			}
		}
	}

	@Test
	void voidedGemPaletteKeepsVanillasLayerColors() throws IOException {
		float[] vanilla;
		try (InputStream in = getClass().getResourceAsStream("/assets/minecraft/shaders/core/rendertype_end_portal.fsh")) {
			vanilla = VoidedShaderPatch.vanillaColors(new String(in.readAllBytes(), StandardCharsets.UTF_8)).orElseThrow();
		}
		TrimPalette palette = GemLooks.palette("voided");
		// Workbench pin taken at brightness 2 (the standard default); the gem dust itself is 1 (user 2026-11-22).
		float[] layers = VoidedColors.layerColors(palette, vanilla, StyleEffect.EndPortal.DEFAULT_BRIGHTNESS);
		double[][] expected = {{0.0439, 0.1968, 0.2216}, {0.038, 0.1703, 0.1918}, {0.055, 0.2034, 0.1998}, {0.0621, 0.2297, 0.2256}};
		for (int i = 0; i < expected.length; i++) {
			for (int c = 0; c < 3; c++) {
				assertEquals(expected[i][c], layers[i * 3 + c], 0.002, "layer " + i + " channel " + c);
			}
		}
		// At brightness 1 it is still vanilla's colors: each shade's first layer matches (the palette is 8-bit sRGB), and every
		// layer keeps vanilla's peak channel (none is black).
		float[] drawn = VoidedColors.layerColors(palette, vanilla, 1f);
		for (int i = 0; i < VoidedColors.LAYERS; i++) {
			float peak = Math.max(drawn[i * 3], Math.max(drawn[i * 3 + 1], drawn[i * 3 + 2]));
			assertEquals(Math.max(vanilla[i * 3], Math.max(vanilla[i * 3 + 1], vanilla[i * 3 + 2])), peak, 1e-6, "peak of layer " + i);
			if (i == 0 || VoidedColors.shadeIndex(i - 1) != VoidedColors.shadeIndex(i)) {
				for (int c = 0; c < 3; c++) {
					assertEquals(vanilla[i * 3 + c], drawn[i * 3 + c], 0.004, "layer " + i + " channel " + c);
				}
			}
		}
		// Brightness 8 on the brightest vanilla layer still encodes without clipping.
		float[] max = VoidedColors.layerColors(palette, vanilla, StyleEffect.EndPortal.MAX_BRIGHTNESS);
		float[] decoded = VoidedColors.decode(VoidedColors.encode(max));
		for (int i = 0; i < max.length; i++) {
			assertTrue(max[i] < VoidedColors.RANGE, "channel " + i + " under the range");
			assertEquals(max[i], decoded[i], VoidedColors.RANGE / 65535.0, "channel " + i);
		}
	}
}
